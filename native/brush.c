/* The brushes: their shapes, the paper they rub on, and the strokes they make. */
#include "inner.h"
#include <pthread.h>
#include <stdio.h>

const uint8_t bayer[8][8] = {
  {0, 128, 32, 160, 8, 136, 40, 168}, {192, 64, 224, 96, 200, 72, 232, 104},
  {48, 176, 16, 144, 56, 184, 24, 152}, {240, 112, 208, 80, 248, 120, 216, 88},
  {12, 140, 44, 172, 4, 132, 36, 164}, {204, 76, 236, 108, 196, 68, 228, 100},
  {60, 188, 28, 156, 52, 180, 20, 148}, {252, 124, 220, 92, 244, 116, 212, 84}};

#define PI 3.14159265f
#define SIDE 128
#define GRAIN 256

const int brisa_shapes = 14, brisa_grains = 11;
Tex brisa_shape[14 + OWN], brisa_grain[11 + OWN];

/* ---- Noise that repeats without a seam ---- */

static float cell(int x, int y, int n, uint32_t seed) {
  uint32_t h = (uint32_t) ((x % n + n) % n) * 374761393u + (uint32_t) ((y % n + n) % n) * 668265263u + seed * 2246822519u;
  h = (h ^ h >> 13) * 1274126177u;
  return ((h ^ h >> 16) & 0xffff) / 65535.f;
}

/* The same, long one way: it repeats every nx across and ny down. */
static float grainy(float x, float y, int nx, int ny, uint32_t seed) {
  int ix = (int) floorf(x), iy = (int) floorf(y);
  float fx = x - ix, fy = y - iy, v[4];
  fx = fx * fx * (3 - 2 * fx);
  fy = fy * fy * (3 - 2 * fy);
  for (int i = 0; i < 4; i++) v[i] = cell((ix + (i & 1)) % nx, (iy + (i >> 1)) % ny, 65521, seed);
  return v[0] + (v[1] - v[0]) * fx + (v[2] - v[0]) * fy + (v[0] - v[1] - v[2] + v[3]) * fx * fy;
}

static float noise(float x, float y, int n, uint32_t seed) {
  int ix = (int) floorf(x), iy = (int) floorf(y);
  float fx = x - ix, fy = y - iy;
  fx = fx * fx * (3 - 2 * fx);
  fy = fy * fy * (3 - 2 * fy);
  float a = cell(ix, iy, n, seed), b = cell(ix + 1, iy, n, seed), c = cell(ix, iy + 1, n, seed), d = cell(ix + 1, iy + 1, n, seed);
  return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
}

/* Several sizes of it together; u, v from 0 to 1. */
static float cloud(float u, float v, int n, int octaves, uint32_t seed) {
  float sum = 0, all = 0, a = 1;
  for (int i = 0; i < octaves; i++, n *= 2, a *= .55f) {
    sum += a * noise(u * n, v * n, n, seed + i * 7u);
    all += a;
  }
  return sum / all;
}

static float step(float a, float b, float x) {
  x = (x - a) / (b - a);
  x = CLAMP(x, 0, 1);
  return x * x * (3 - 2 * x);
}

static uint8_t byte(float x) {
  return (uint8_t) (CLAMP(x, 0, 1) * 255 + .5f);
}

static void mips(Tex *t) {
  t->mip[0] = t->px;
  t->levels = 1;
  for (int s = t->side / 2; s >= 4 && t->levels < 8; s /= 2) {
    uint8_t *o = t->mip[t->levels] ? t->mip[t->levels] : malloc((size_t) s * s), *i = t->mip[t->levels - 1];
    if (!o) return;
    for (int y = 0; y < s; y++)
      for (int x = 0; x < s; x++) o[y * s + x] = (uint8_t) ((i[(2 * y) * 2 * s + 2 * x] + i[(2 * y) * 2 * s + 2 * x + 1] + i[(2 * y + 1) * 2 * s + 2 * x] + i[(2 * y + 1) * 2 * s + 2 * x + 1] + 2) / 4);
    t->mip[t->levels++] = o;
  }
}

/* Many dots, the later ones over the earlier. each: x, y, radius, strength. */
static void dots(float *f, int n, const float *each) {
  for (int i = 0; i < n; i++, each += 4) {
    float r = each[2] * SIDE / 2, cx = (each[0] * .5f + .5f) * SIDE, cy = (each[1] * .5f + .5f) * SIDE;
    for (int y = MAX(0, (int) (cy - r - 1)); y < MIN(SIDE, (int) (cy + r + 2)); y++)
      for (int x = MAX(0, (int) (cx - r - 1)); x < MIN(SIDE, (int) (cx + r + 2)); x++) {
        float d = sqrtf((x + .5f - cx) * (x + .5f - cx) + (y + .5f - cy) * (y + .5f - cy)), a = CLAMP(r - d + .5f, 0, 1) * each[3];
        float *q = f + y * SIDE + x;
        *q += (1 - *q) * a;
      }
  }
}

static void shape(int k) {
  Tex *t = &brisa_shape[k];
  float *f = calloc(SIDE * SIDE, sizeof(float));
  uint8_t *o = malloc(SIDE * SIDE);
  if (!f || !o) {
    free(f);
    free(o);
    return;
  }
  uint32_t s = 7919u * (k + 3);
  float list[900 * 4];
  int n = 0;
  if (k == 3 || k == 5 || k == 13 || k == 2) {
    int many = k == 3 ? 64 : k == 5 ? 520 : k == 13 ? 11 : 210;
    for (; n < many; n++) {
      float *e = list + n * 4, a = (rnd(&s) & 0xffff) / 65535.f * 2 * PI, q = (rnd(&s) & 0xffff) / 65535.f, z = (rnd(&s) & 0xffff) / 65535.f;
      if (k == 3) { /* drops */
        float r = powf(q, .65f) * .92f;
        e[0] = r * cosf(a);
        e[1] = r * sinf(a);
        e[2] = (.02f + .11f * z * z * z) * (1.15f - r * .7f);
        e[3] = 1;
      } else if (k == 5) { /* spray */
        float r = sqrtf(-logf(1 - q * .97f)) * .5f;
        e[0] = r * cosf(a);
        e[1] = r * sinf(a);
        e[2] = .012f + .014f * z;
        e[3] = .55f + .45f * z;
      } else if (k == 13) { /* a fan of few hairs */
        e[0] = .1f * wild(&s);
        e[1] = -.86f + 1.72f * n / (many - 1) + .03f * wild(&s);
        e[2] = .035f + .05f * z;
        e[3] = .7f + .3f * q;
      } else { /* bristles */
        e[0] = .32f * wild(&s);
        e[1] = .93f * wild(&s);
        e[2] = .015f + .034f * z;
        e[3] = .45f + .55f * q;
      }
      if (e[0] * e[0] + e[1] * e[1] > .92f) e[3] = 0;
    }
    dots(f, n, list);
  } else
    for (int y = 0; y < SIDE; y++)
      for (int x = 0; x < SIDE; x++) {
        float u = (x + .5f) / SIDE * 2 - 1, v = (y + .5f) / SIDE * 2 - 1, r = sqrtf(u * u + v * v), a = atan2f(v, u), p = 0;
        float un = u * .5f + .5f, vn = v * .5f + .5f;
        switch (k) {
          case 0: p = step(1, .97f, r); break;
          case 1: /* charcoal */
            p = step(.98f, .72f, r + .22f * (cloud(un, vn, 6, 4, 11) - .5f)) * step(.24f, .62f, cloud(un, vn, 24, 3, 5) + .12f * (1 - r));
            break;
          case 4: p = step(1, .95f, fabsf(u)) * step(1, .95f, fabsf(v)); break;
          case 6: { /* a leaf */
            float w = .46f * (1 - u * u) * (1 + .25f * u);
            p = step(w, w - .035f, fabsf(v)) * (fabsf(v) < .014f && u > -.95f ? .45f : 1);
            float vein = fabsf(fmodf(fabsf(u * 3.4f - fabsf(v) * 2.2f + 10), .6f) - .3f);
            if (vein < .035f && fabsf(v) > .03f) p *= .72f;
            break;
          }
          case 7: { /* a spark */
            float q = powf(fabsf(u), .5f) + powf(fabsf(v), .5f);
            p = step(1.0f, .82f, q) + .35f * step(.55f, 0, r);
            break;
          }
          case 8: { /* a blade of grass */
            float bend = .35f * (u + 1) * (u + 1) * .25f, w = .10f * (1 - (u + 1) * .5f) + .008f;
            p = step(w + .03f, w, fabsf(v - .15f + bend)) * step(1, .96f, fabsf(u));
            break;
          }
          case 9: /* a puff */
            p = step(1, .05f, r + .55f * (cloud(un, vn, 4, 5, 23) - .5f)) * (.55f + .45f * cloud(un, vn, 8, 4, 9));
            break;
          case 10: /* a bubble */
            p = step(.98f, .93f, r) * (step(.74f, .92f, r) * .85f + .12f) + .8f * step(.17f, .09f, sqrtf((u + .42f) * (u + .42f) + (v + .42f) * (v + .42f)));
            break;
          case 11: /* ink on dry paper */
            p = step(.98f, .90f, r + .10f * (cloud(un, vn, 10, 3, 31) - .35f) + .03f * sinf(a * 9));
            break;
          case 12: /* thick paint */
            p = step(1, .9f, r) * (.30f + .70f * step(.30f, .68f, .62f * grainy(un * 1.5f, vn * 24, 97, 97, 41) + .38f * grainy(un * 3, vn * 55, 97, 97, 43)));
            break;
        }
        f[y * SIDE + x] = p;
      }
  for (int i = 0; i < SIDE * SIDE; i++) o[i] = byte(f[i]);
  free(f);
  t->px = o;
  t->side = SIDE;
  mips(t);
}

static void grain(int k) {
  Tex *t = &brisa_grain[k];
  uint8_t *o = malloc(GRAIN * GRAIN);
  if (!o) return;
  uint32_t s = 104729u * (k + 1);
  for (int y = 0; y < GRAIN; y++)
    for (int x = 0; x < GRAIN; x++) {
      float u = (float) x / GRAIN, v = (float) y / GRAIN, p = 1;
      switch (k) {
        case 1: p = .25f + .9f * (.6f * cloud(u, v, 64, 2, 3) + .4f * (rnd(&s) & 255) / 255.f) - .05f; break;
        case 2: p = step(.22f, .78f, cloud(u, v, 26, 4, 17)); break;
        case 3: {
          float a = sinf(u * 2 * PI * 32), b = sinf(v * 2 * PI * 32);
          int odd = ((x >> 3) + (y >> 3)) & 1;
          p = .52f + .34f * (odd ? fabsf(a) - .3f * fabsf(b) : fabsf(b) - .3f * fabsf(a)) + .28f * (cloud(u, v, 32, 2, 8) - .5f);
          break;
        }
        case 4: p = (rnd(&s) & 255) / 255.f; break;
        case 5: {
          float a = fmodf(x + (y / 8 & 1) * 4.f, 8) - 3.5f, b = y % 8 - 3.5f;
          p = step(3.6f, 2.5f, sqrtf(a * a + b * b));
          break;
        }
        case 6: p = step(.38f, .62f, .5f + .5f * sinf((u + v) * 2 * PI * 32) + .1f * (cloud(u, v, 40, 2, 5) - .5f)); break;
        case 7: p = step(.24f, .7f, .55f * grainy(u * 6, v * 90, 6, 90, 12) + .3f * grainy(u * 14, v * 128, 14, 128, 4) + .2f * grainy(u * 3, v * 24, 3, 24, 9)); break;
        case 8: p = .35f + .75f * step(.2f, .8f, cloud(u, v, 5, 5, 51)); break;
        case 9: p = step(.1f, .62f, cloud(u, v, 12, 5, 77)) * (1 - .75f * step(.72f, .8f, cloud(u, v, 40, 2, 78))); break;
        case 10: p = MAX(step(.62f, .8f, .5f + .5f * sinf((u + v) * 2 * PI * 24)), step(.62f, .8f, .5f + .5f * sinf((u - v) * 2 * PI * 24))); break;
      }
      o[y * GRAIN + x] = byte(p);
    }
  t->px = o;
  t->side = GRAIN;
  t->levels = 1;
  t->mip[0] = o;
}

/* Shapes first, then papers from 20 on. In this order each half takes the same time: the tablet has two processors. */
static const uint8_t todo[] = {29, 28, 9, 1, 25, 0, 2, 3, 4, 5, 6, 7, 22, 23, 26, 27, 21, 11, 30, 12, 24, 8, 10, 13, 20};

static void some(void *c, int a, int b) {
  for (int i = a; i < b; i++) {
    if (todo[i] < 20) shape(todo[i]);
    else grain(todo[i] - 20);
  }
}

static void textures(void) { par(0, sizeof todo, 1, some, 0); }

/* A shape or a paper from a picture. The memory of a place is never given back: a stroke that is still using
 * it only sees it change. */
int tip_put(int grain, int place, const uint8_t *px) {
  if (place < 0 || place >= OWN) return 0;
  Tex *t = grain ? &brisa_grain[brisa_grains + place] : &brisa_shape[brisa_shapes + place];
  uint8_t *o = t->px ? t->px : malloc(TIP * TIP);
  if (!o) return 0;
  memcpy(o, px, TIP * TIP);
  Tex n = *t;
  n.px = n.mip[0] = o;
  n.side = TIP;
  n.levels = 1;
  if (!grain) mips(&n);
  *t = n;
  return 1;
}

/* Once, whoever asks first; the others wait. */
void brisa_start(void) {
  static pthread_once_t once = PTHREAD_ONCE_INIT;
  pthread_once(&once, textures);
}

/* ---- The stroke, over what was there ---- */

/* How much of the stroke is on each point of a row: 0 to 255. */
static inline int amount(Doc *d, uint32_t v, int x, int y, int op, const uint8_t *sel) {
  v = v * op >> 8;
  if (sel) v = v * (sel[x] + (sel[x] >> 7)) >> 8;
  v = (v + bayer[y & 7][x & 7]) >> 8;
  return v > 255 ? 255 : (int) v;
}

void stroke_row(Doc *d, int y, int x0, int x1, uint32_t *row) {
  Box q = d->dirty;
  if (y < q.t || y >= q.b) return;
  int l = MAX(x0, q.l), r = MIN(x1, q.r), op = (int) (d->b[B_OPACITY] * 256 + .5f), blend = (int) d->b[B_BLEND];
  const uint8_t *sel = d->sel ? d->sel + (size_t) y * d->w : 0;
  if (d->tool == PAINT && (d->colourful || blend)) {
    uint32_t room[256];
    for (int x = l; x < r;) {
      int n = MIN(256, r - x);
      for (int i = 0; i < n; i++) {
        size_t at = (size_t) y * d->w + x + i;
        if (d->colourful) {
          uint32_t c = d->wetc[at];
          int a = op;
          if (sel) a = a * sel[x + i] / 255;
          room[i] = c ? mul(c, MIN(255, a)) : 0;
        } else room[i] = d->wet[at] ? mul(d->color, amount(d, d->wet[at], x + i, y, op, sel)) : 0;
      }
      if (d->lock) blend_inside(row + x - x0, room, n, 255, blend);
      else blend_row(row + x - x0, room, n, 255, blend);
      x += n;
    }
    return;
  }
  const uint16_t *wet = d->wet + (size_t) y * d->w;
  for (int x = l; x < r; x++) {
    if (!wet[x]) continue;
    int a = amount(d, wet[x], x, y, op, sel);
    if (!a) continue;
    uint32_t *o = row + x - x0;
    if (d->tool == ERASE) *o = mul(*o, 255 - a);
    else if (d->tool == REVEAL) {
      int fx = x + d->fromx, fy = y + d->fromy;
      uint32_t s = d->from && fx >= 0 && fy >= 0 && fx < d->w && fy < d->h ? d->from[(size_t) fy * d->w + fx] : d->fromown == 1 ? *o : 0;
      if (d->fromown == 2) *o = mul(s, a) + mul(*o, 255 - (mul(s, a) >> 24)); /* cloned: over */
      else {
        uint32_t m = mul(s, a), k = mul(*o, 255 - a);
        *o = m + k;
      }
    } else if (d->lock) {
      uint32_t k = *o >> 24;
      *o = (mul(mul(d->color, k), a) & 0xffffff) + (mul(*o, 255 - a) & 0xffffff) | k << 24;
    } else *o = mul(d->color, a) + mul(*o, 255 - a);
  }
}

/* ---- One touch of the brush ---- */

typedef struct {
  float x, y, size, angle, alpha;
  uint32_t color;
  int flip;
} Dab;

/* How dark it is along a row, 0 to 65535. */
static void shade(Doc *d, const Dab *k, int y, int x0, int n, uint16_t *line) {
  float *b = d->b, r = k->size / 2, hard = b[B_HARD], round = MAX(.05f, b[B_ROUND]);
  float cs = cosf(k->angle), sn = sinf(k->angle), top = k->alpha * 65535;
  float dy = y + .5f - k->y, dx = x0 + .5f - k->x;
  float u = dx * cs + dy * sn, v = (-dx * sn + dy * cs) / round, du = cs, dv = -sn / round;
  int s = (int) b[B_SHAPE];
  if (k->flip) {
    v = -v;
    dv = -dv;
  }
  if (s <= 0 || s >= brisa_shapes + OWN || !brisa_shape[s].px) {
    if (r < .5f) {
      top *= 2 * r;
      r = .5f;
    }
    if (hard > .96f) {
      float in = MAX(0, r - .5f), out = r + .5f, in2 = in * in, out2 = out * out;
      for (int i = 0; i < n; i++, u += du, v += dv) {
        float q = u * u + v * v;
        line[i] = q <= in2 ? (uint16_t) top : q >= out2 ? 0 : (uint16_t) (top * (out - sqrtf(q)));
      }
    } else {
      float k2 = 1 / (r * r), soft = 1 / (1 - hard);
      for (int i = 0; i < n; i++, u += du, v += dv) {
        float q = (u * u + v * v) * k2;
        if (q >= 1) {
          line[i] = 0;
          continue;
        }
        float t = (sqrtf(q) - hard) * soft;
        line[i] = (uint16_t) (t <= 0 ? top : top * (1 - t) * (1 - t) * (1 + 2 * t));
      }
    }
    return;
  }
  Tex *t = &brisa_shape[s];
  int m = 0;
  float f = t->side / k->size;
  while (f > 1.5f && m + 1 < t->levels) {
    f *= .5f;
    m++;
  }
  int side = t->side >> m, lim = (side - 1) << 8;
  const uint8_t *px = t->mip[m];
  float h = side / 2.f - .5f;
  int64_t fu = wide((u * f + h) * 65536), fv = wide((v * f + h) * 65536);
  int64_t su = wide(du * f * 65536), sv = wide(dv * f * 65536);
  int dark = (int) (k->alpha * 65535 / 255 * 256);
  for (int i = 0; i < n; i++, fu += su, fv += sv) {
    int a = (int) (fu >> 8), c = (int) (fv >> 8);
    if (a < 0 || c < 0 || a >= lim || c >= lim) {
      line[i] = 0;
      continue;
    }
    const uint8_t *q = px + (c >> 8) * side + (a >> 8);
    int x = a & 255, z = c & 255;
    int e = (q[0] * (256 - x) + q[1] * x) * (256 - z) + (q[side] * (256 - x) + q[side + 1] * x) * z;
    line[i] = (uint16_t) MIN(65535, ((int64_t) (e >> 8) * dark) >> 16);
  }
}

/* The paper shows through. */
static void rub(Doc *d, const Dab *k, int y, int x0, int n, uint16_t *line) {
  int g = (int) d->b[B_GRAIN];
  if (g <= 0 || g >= brisa_grains + OWN || !brisa_grain[g].px || d->b[B_GDEPTH] <= 0) return;
  const uint8_t *px = brisa_grain[g].px;
  float s = 1 / MAX(.05f, d->b[B_GSCALE]);
  float ox = d->b[B_GMOVE] > 0 ? -k->x : 0, oy = d->b[B_GMOVE] > 0 ? -k->y : 0;
  if (d->b[B_GMOVE] > 0) {
    ox += (d->seed & 255) + d->len * (1 - d->b[B_GMOVE]);
    oy += d->seed >> 8 & 255;
  }
  uint32_t gx = (uint32_t) wide((x0 + ox + 4096) * s * 256), gy = (uint32_t) wide((y + oy + 4096) * s * 256), st = (uint32_t) (s * 256);
  const uint8_t *r0 = px + (gy >> 8 & 255) * GRAIN, *r1 = px + ((gy >> 8) + 1 & 255) * GRAIN;
  int fy = gy & 255, depth = (int) (MIN(1, d->b[B_GDEPTH]) * 256), high = d->b[B_GHEIGHT] > 0;
  float c = d->b[B_GCONTRAST];
  int con = (int) ((1 + c * 3) * 256);
  for (int i = 0; i < n; i++, gx += st) {
    if (!line[i]) continue;
    int a = gx >> 8 & 255, z = a + 1 & 255, fx = gx & 255;
    int t = ((r0[a] * (256 - fx) + r0[z] * fx) * (256 - fy) + (r1[a] * (256 - fx) + r1[z] * fx) * fy) >> 16;
    t = ((t - 128) * con >> 8) + 128;
    t = CLAMP(t, 0, 255);
    int v = line[i];
    if (high) {
      /* The harder it presses, the deeper into the paper it gets. */
      int q = (v >> 8) * 340 / 256 - (255 - t), w = q <= 0 ? 0 : q >= 64 ? v : v * q / 64;
      line[i] = (uint16_t) (v + (((w - v) * depth) >> 8));
    } else line[i] = (uint16_t) (v - (int) (((int64_t) v * (255 - t) / 255 * depth) >> 8));
  }
}

static void press(Doc *d, const Dab *k) {
  float r = k->size / 2 + 1.5f, e = d->b[B_SHAPE] >= 1 ? r * 1.4143f : r;
  Box q = meet(box((int) floorf(k->x - e), (int) floorf(k->y - e), (int) ceilf(k->x + e) + 1, (int) ceilf(k->y + e) + 1), all_of(d));
  if (empty(q) || k->alpha <= 0) return;
  uint16_t line[512];
  int glaze = d->b[B_GLAZE] > 0;
  for (int y = q.t; y < q.b; y++)
    for (int x = q.l; x < q.r; x += 512) {
      int n = MIN(512, q.r - x);
      shade(d, k, y, x, n, line);
      rub(d, k, y, x, n, line);
      size_t at = (size_t) y * d->w + x;
      if (d->colourful) {
        uint32_t *o = d->wetc + at;
        for (int i = 0; i < n; i++) {
          int a = (line[i] + bayer[y & 7][x + i & 7]) >> 8;
          if (a <= 0) continue;
          a = MIN(a, 255);
          if (glaze && a <= (int) (o[i] >> 24)) a = a >> 2;
          o[i] = mul(k->color, a) + mul(o[i], 255 - a);
        }
      } else {
        uint16_t *o = d->wet + at;
        if (glaze) for (int i = 0; i < n; i++) o[i] = MAX(o[i], line[i]);
        else for (int i = 0; i < n; i++) if (line[i]) o[i] = (uint16_t) (o[i] + ((uint32_t) (65535 - o[i]) * line[i] >> 16) + (o[i] < 65535 && line[i] == 65535));
      }
    }
  d->fresh = join(d->fresh, q);
}

/* ---- Smudging: the brush carries what it touched ---- */

static void smudge(Doc *d, const Dab *k) {
  int n = (int) ceilf(k->size) + 3, x0 = (int) floorf(k->x) - n / 2, y0 = (int) floorf(k->y) - n / 2;
  uint32_t *px = d->layer[d->target].px;
  if (!d->carry || d->carryn != n) {
    free(d->carry);
    d->carry = malloc((size_t) n * n * 8);
    d->carryn = n;
    d->loaded = 0;
    if (!d->carry) return;
  }
  Box q = meet(box(x0, y0, x0 + n, y0 + n), all_of(d));
  if (empty(q)) return;
  int first = !d->loaded, keep = (int) (d->b[B_OPACITY] * 252);
  if (!first) patch_touch(d, q);
  uint16_t *line = malloc((size_t) n * 2);
  if (!line) return;
  for (int j = 0; j < n; j++) {
    int y = y0 + j, in = y >= 0 && y < d->h;
    uint16_t *c = d->carry + (size_t) j * n * 4;
    if (!first && in) {
      shade(d, k, y, x0, n, line);
      rub(d, k, y, x0, n, line);
    }
    for (int i = 0; i < n; i++, c += 4) {
      int x = x0 + i, here = in && x >= 0 && x < d->w;
      if (!here) {
        if (first) c[0] = c[1] = c[2] = c[3] = 0;
        continue;
      }
      uint32_t *o = px + (size_t) y * d->w + x, v = *o;
      int now[4] = {(int) (v & 255) * 257, (int) (v >> 8 & 255) * 257, (int) (v >> 16 & 255) * 257, (int) (v >> 24) * 257};
      if (first) {
        for (int h = 0; h < 4; h++) c[h] = (uint16_t) now[h];
        continue;
      }
      int m = line[i] >> 8;
      if (!m) continue;
      if (d->sel) m = m * d->sel[(size_t) y * d->w + x] / 255;
      m = m * keep >> 8;
      int put[4];
      for (int h = 0; h < 4; h++) {
        put[h] = now[h] + (int) (((int64_t) (c[h] - now[h]) * m) / 255);
        c[h] = (uint16_t) (c[h] + (int) (((int64_t) (now[h] - c[h]) * (262 - keep)) >> 8));
      }
      int dit = bayer[y & 7][x & 7], a = MIN(255, (put[3] + dit) >> 8);
      if (d->lock) a = v >> 24;
      uint32_t z = (uint32_t) a << 24;
      for (int h = 0; h < 3; h++) z |= (uint32_t) MIN(a, (put[h] + dit) >> 8) << (8 * h);
      *o = z;
    }
  }
  free(line);
  d->loaded = 1;
  if (!first) d->fresh = join(d->fresh, q);
}

/* ---- Along the way ---- */

static void to_hsv(uint32_t c, float *h, float *s, float *v) {
  float r = (c & 255) / 255.f, g = (c >> 8 & 255) / 255.f, b = (c >> 16 & 255) / 255.f, x = MAX(r, MAX(g, b)), n = MIN(r, MIN(g, b)), k = x - n;
  *v = x;
  *s = x > 0 ? k / x : 0;
  *h = k <= 0 ? 0 : x == r ? fmodf((g - b) / k + 6, 6) : x == g ? (b - r) / k + 2 : (r - g) / k + 4;
}

static uint32_t from_hsv(float h, float s, float v) {
  h = fmodf(h + 12, 6);
  s = CLAMP(s, 0, 1);
  v = CLAMP(v, 0, 1);
  int i = (int) h;
  float f = h - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f)), r, g, b;
  if (i == 0) r = v, g = t, b = p;
  else if (i == 1) r = q, g = v, b = p;
  else if (i == 2) r = p, g = v, b = t;
  else if (i == 3) r = p, g = q, b = v;
  else if (i == 4) r = t, g = p, b = v;
  else r = v, g = p, b = q;
  return 0xff000000 | (uint32_t) (r * 255 + .5f) | (uint32_t) (g * 255 + .5f) << 8 | (uint32_t) (b * 255 + .5f) << 16;
}

/* The colour under the brush, by a few points of it. */
static int under(Doc *d, float x, float y, float r, float *c) {
  float sum[4] = {0, 0, 0, 0};
  int n = 0;
  const uint32_t *px = d->layer[d->target].px;
  for (int j = -2; j <= 2; j++)
    for (int i = -2; i <= 2; i++) {
      int u = (int) (x + i * r * .4f), v = (int) (y + j * r * .4f);
      if (u < 0 || v < 0 || u >= d->w || v >= d->h) continue;
      size_t at = (size_t) v * d->w + u;
      uint32_t p = px[at], w = d->wetc ? d->wetc[at] : 0;
      if (w) p = w + mul(p, 255 - (w >> 24));
      for (int h = 0; h < 4; h++) sum[h] += p >> (8 * h) & 255;
      n++;
    }
  if (!n || sum[3] < n * 4) return 0;
  for (int h = 0; h < 3; h++) c[h] = sum[h] / sum[3] * 255;
  c[3] = sum[3] / n;
  return 1;
}

static uint32_t tint(Doc *d, float x, float y, float r) {
  uint32_t c = d->color;
  float *b = d->b;
  if (b[B_WET] > 0) {
    float u[4];
    if (under(d, x, y, r, u)) {
      if (!d->loaded) for (int i = 0; i < 3; i++) d->load[i] = d->color >> (8 * i) & 255;
      d->loaded = 1;
      float take = b[B_PULL] * u[3] / 255;
      for (int i = 0; i < 3; i++) d->load[i] += (u[i] - d->load[i]) * take;
    }
    if (d->loaded) {
      uint32_t o = 0xff000000;
      for (int i = 0; i < 3; i++) {
        float k = (c >> (8 * i) & 255), m = k + (d->load[i] - k) * b[B_WET];
        o |= (uint32_t) CLAMP(m + .5f, 0, 255) << (8 * i);
      }
      c = o;
    }
  }
  if (b[B_HUE] > 0 || b[B_SAT] > 0 || b[B_VAL] > 0) {
    float h, s, v;
    to_hsv(c, &h, &s, &v);
    h += wild(&d->rnd) * 3 * b[B_HUE];
    s += wild(&d->rnd) * b[B_SAT];
    v += wild(&d->rnd) * b[B_VAL];
    c = from_hsv(h, s, v);
  }
  return c;
}

/* The same touch on the other sides of the mirrors. */
static void mirrored(Doc *d, Dab k) {
  Mirror *m = &d->mirror;
  int kind = (int) m->mode;
  if (!kind) {
    press(d, &k);
    return;
  }
  float dx = k.x - m->cx, dy = k.y - m->cy;
  int n = kind == 4 ? MAX(2, m->n) : kind == 3 ? 4 : 2;
  for (int i = 0; i < n; i++) {
    Dab q = k;
    if (kind == 4) {
      float a = 2 * PI * i / n, px = dx, py = dy;
      if (!m->turn && i & 1) { /* every other slice is a reflection */
        float ax = m->angle, c2 = cosf(2 * ax), s2 = sinf(2 * ax);
        px = dx * c2 + dy * s2;
        py = dx * s2 - dy * c2;
        q.angle = 2 * ax - q.angle;
        q.flip ^= 1;
        a = 2 * PI * (i + 1) / n;
      }
      float c = cosf(a), s = sinf(a);
      q.x = m->cx + px * c - py * s;
      q.y = m->cy + px * s + py * c;
      q.angle += a;
    } else if (i) {
      /* 1: a line standing, 2: a line lying, 3: both */
      float ax = m->angle + (kind == 1 ? PI / 2 : 0);
      if (kind == 3 && i == 3) {
        q.x = m->cx - dx;
        q.y = m->cy - dy;
        q.angle += PI;
      } else {
        if (kind == 3 && i == 1) ax += PI / 2;
        float c2 = cosf(2 * ax), s2 = sinf(2 * ax);
        if (m->turn && kind != 3) {
          q.x = m->cx - dx;
          q.y = m->cy - dy;
          q.angle += PI;
        } else {
          q.x = m->cx + dx * c2 + dy * s2;
          q.y = m->cy + dx * s2 - dy * c2;
          q.angle = 2 * ax - q.angle;
          q.flip ^= 1;
        }
      }
    }
    press(d, &q);
  }
}

static float size_at(Doc *d, float p, float *alpha) {
  float *b = d->b, s = b[B_SIZE], a = b[B_FLOW];
  float v = CLAMP(d->speed / 2.4f, 0, 1);
  float k = 1 + b[B_VSIZE] * (v - .3f) * 1.35f;
  s *= CLAMP(k, .12f, 2.2f);
  k = 1 + b[B_VALPHA] * (v - .3f) * 1.35f;
  a *= CLAMP(k, .05f, 1.5f);
  if (b[B_PSIZE] > 0) s *= 1 - b[B_PSIZE] * (1 - p);
  if (b[B_PALPHA] > 0) a *= 1 - b[B_PALPHA] * (1 - p);
  float t = 1;
  if (b[B_TIN] > 0) t = MIN(t, d->len / MAX(1, b[B_TIN] * b[B_SIZE]));
  if (b[B_TOUT] > 0 && d->total > 0) t = MIN(t, (d->total - d->len) / MAX(1, b[B_TOUT] * b[B_SIZE]));
  if (t < 1) {
    t = MAX(t, 0);
    t = t * (2 - t);
    s *= b[B_TSIZE] + (1 - b[B_TSIZE]) * t;
    a *= b[B_TALPHA] + (1 - b[B_TALPHA]) * t;
  }
  *alpha = MIN(1, a);
  return MAX(.3f, s);
}

static float touch(Doc *d, float x, float y, float p) {
  float *b = d->b, alpha, size = size_at(d, p, &alpha);
  int n = d->tool == SMUDGE ? 1 : MAX(1, (int) b[B_COUNT]);
  for (int i = 0; i < n; i++) {
    Dab k = {x, y, size, b[B_ANGLE] + b[B_FOLLOW] * d->dir, alpha, d->color, 0};
    if (b[B_JSIZE] > 0) k.size *= 1 - b[B_JSIZE] * (rnd(&d->rnd) & 0xffff) / 65535.f;
    if (b[B_JALPHA] > 0) k.alpha *= 1 - b[B_JALPHA] * (rnd(&d->rnd) & 0xffff) / 65535.f;
    if (b[B_JANGLE] > 0) k.angle += b[B_JANGLE] * wild(&d->rnd) * PI;
    if (b[B_SCATTER] > 0) {
      float w = wild(&d->rnd) * b[B_SCATTER] * size, z = wild(&d->rnd) * b[B_SCATTER] * size;
      k.x += w;
      k.y += z;
    }
    if (d->tool == SMUDGE) {
      k.size = b[B_SIZE];
      k.alpha = 1;
      smudge(d, &k);
      continue;
    }
    if (d->colourful) k.color = tint(d, k.x, k.y, k.size / 2);
    mirrored(d, k);
  }
  return size;
}

static float gap(Doc *d, float size) {
  float s = d->b[B_SPACING] * size;
  if (d->tool == SMUDGE) s = MAX(s, size * .05f);
  return MAX(s, size < 3 ? .3f : .5f);
}

/* In a straight line from the last place to here, leaving a mark at every step. */
static void walk(Doc *d, float x, float y, float p) {
  float dx = x - d->wx, dy = y - d->wy, far = sqrtf(dx * dx + dy * dy);
  if (far < .0001f) return;
  float ax = dx / far, ay = dy / far, done = 0, dir = atan2f(ay, ax);
  if (far > .4f || d->len < 1) {
    /* Turning softly, by the shorter way. */
    float turn = dir - d->dir;
    while (turn > PI) turn -= 2 * PI;
    while (turn < -PI) turn += 2 * PI;
    d->dir += d->len < 2 ? turn : turn * MIN(1, .35f + far / MAX(4, d->b[B_SIZE]));
  }
  int guard = 6000;
  while (d->left <= far - done && guard--) {
    done += d->left;
    d->len += d->left;
    float t = done / far, q = d->wp + (p - d->wp) * t;
    d->left = gap(d, touch(d, d->wx + dx * t, d->wy + dy * t, q));
  }
  d->len += far - done;
  d->left -= far - done;
  if (d->left < 0) d->left = 0;
  d->wx = x;
  d->wy = y;
  d->wp = p;
}

/* A soft curve by the point in the middle. */
static void curve(Doc *d, float cx, float cy, float x, float y, float p) {
  float x0 = d->wx, y0 = d->wy, p0 = d->wp;
  float far = hypotf(cx - x0, cy - y0) + hypotf(x - cx, y - cy);
  int n = CLAMP((int) (far / 3) + 1, 1, 64);
  for (int i = 1; i <= n; i++) {
    float t = (float) i / n, u = 1 - t;
    walk(d, u * u * x0 + 2 * u * t * cx + t * t * x, u * u * y0 + 2 * u * t * cy + t * t * y, p0 + (p - p0) * t);
  }
}

static void point(Doc *d, Pt q, int last) {
  if (!d->started) {
    d->started = 1;
    d->sx = d->lx = d->mx = d->wx = q.x;
    d->sy = d->ly = d->my = d->wy = q.y;
    d->sp = d->wp = d->lp = q.p;
    d->lt = q.t;
    d->left = d->len = d->speed = 0;
    d->dir = 0;
    return;
  }
  if (d->exact) {
    walk(d, q.x, q.y, q.p);
    return;
  }
  float dt = MAX(1, q.t - d->lt), far = hypotf(q.x - d->lx, q.y - d->ly) / MAX(.01f, d->unit);
  d->speed += (MIN(6, far / dt) - d->speed) * (1 - expf(-dt / 45));
  d->lx = q.x;
  d->ly = q.y;
  d->lt = q.t;
  float k = last ? 1 : 1 - .94f * MIN(1, d->b[B_SMOOTH]);
  if (!last && d->b[B_SMOOTH] > 0) k = 1 - powf(1 - k, dt / 12); /* the same however often the screen tells */
  float px = d->sx, py = d->sy, pp = d->sp;
  d->sx += (q.x - d->sx) * k;
  d->sy += (q.y - d->sy) * k;
  d->sp += (q.p - d->sp) * MAX(k, .35f);
  float ex = last ? d->sx : (px + d->sx) / 2, ey = last ? d->sy : (py + d->sy) / 2;
  curve(d, px, py, ex, ey, last ? d->sp : (pp + d->sp) / 2);
  d->mx = ex;
  d->my = ey;
}

static void dry(Doc *d) {
  Box q = d->dirty;
  if (!empty(q))
    for (int y = q.t; y < q.b; y++) {
      if (d->wet && !d->colourful) memset(d->wet + (size_t) y * d->w + q.l, 0, (size_t) (q.r - q.l) * 2);
      if (d->wetc && d->colourful) memset(d->wetc + (size_t) y * d->w + q.l, 0, (size_t) (q.r - q.l) * 4);
    }
  d->dirty = box(0, 0, 0, 0);
}

static void again(Doc *d) {
  d->started = 0;
  d->loaded = 0;
  d->rnd = d->seed;
  d->fresh = box(0, 0, 0, 0);
}

void stroke_begin(Doc *d, int layer, int tool, const float *b, uint32_t color, int lock, uint32_t seed) {
  if (d->live) stroke_end(d, 0);
  brisa_start();
  memcpy(d->b, b, sizeof(d->b));
  d->target = layer;
  d->tool = tool;
  d->lock = lock;
  d->color = color | 0xff000000;
  d->seed = seed ? seed : 1;
  d->colourful = tool == PAINT && (b[B_HUE] > 0 || b[B_SAT] > 0 || b[B_VAL] > 0 || b[B_WET] > 0);
  size_t n = (size_t) d->w * d->h;
  if (tool == SMUDGE) patch_begin(d, layer);
  else if (d->colourful) {
    if (!d->wetc) d->wetc = calloc(n, 4);
    if (!d->wetc) d->colourful = 0;
  }
  if (tool != SMUDGE && !d->colourful && !d->wet) d->wet = calloc(n, 2);
  d->live = tool == SMUDGE || d->colourful || d->wet;
  d->dirty = box(0, 0, 0, 0);
  d->npts = 0;
  d->total = 0;
  d->exact = 0;
  again(d);
}

Box stroke_to(Doc *d, const Pt *p, int n) {
  if (!d->live) return box(0, 0, 0, 0);
  if (d->exact) { /* It was a shape until now. */
    dry(d);
    d->exact = 0;
    d->npts = 0;
    again(d);
  }
  if (d->npts + n > d->cap) {
    int cap = MAX(1024, (d->npts + n) * 2);
    Pt *q = realloc(d->pts, (size_t) cap * sizeof(Pt));
    if (q) {
      d->pts = q;
      d->cap = cap;
    }
  }
  if (d->npts + n <= d->cap) {
    memcpy(d->pts + d->npts, p, (size_t) n * sizeof(Pt));
    d->npts += n;
  }
  d->fresh = box(0, 0, 0, 0);
  for (int i = 0; i < n; i++) point(d, p[i], 0);
  /* A mere touch leaves a mark at once; unless it may be the thin start of a stroke. */
  if (d->npts == n && d->len == 0 && d->tool != SMUDGE && d->b[B_TIN] <= 0) d->left = gap(d, touch(d, d->wx, d->wy, d->wp));
  d->dirty = join(d->dirty, d->fresh);
  return d->fresh;
}

/* Everything again, along exactly these points. */
Box stroke_path(Doc *d, const Pt *p, int n) {
  if (!d->live || d->tool == SMUDGE) return box(0, 0, 0, 0);
  Box was = d->dirty;
  dry(d);
  again(d);
  d->exact = 1;
  d->npts = 0;
  d->total = 0;
  if (n > 2 && hypotf(p[0].x - p[n - 1].x, p[0].y - p[n - 1].y) < .5f) d->b[B_TIN] = d->b[B_TOUT] = 0; /* closed: it has no ends */
  for (int i = 1; i < n; i++) d->total += hypotf(p[i].x - p[i - 1].x, p[i].y - p[i - 1].y);
  for (int i = 0; i < n; i++) point(d, p[i], 0);
  d->dirty = d->fresh;
  return join(was, d->dirty);
}

typedef struct {
  Doc *d;
} Bake;

static void bake(void *c, int y0, int y1) {
  Doc *d = ((Bake *) c)->d;
  uint32_t *px = d->layer[d->target].px;
  for (int y = y0; y < y1; y++) stroke_row(d, y, d->dirty.l, d->dirty.r, px + (size_t) y * d->w + d->dirty.l);
}

/* The stroke dries into the layer. The patch it leaves is still open: patch_end closes it. */
Box stroke_end(Doc *d, int commit) {
  if (!d->live) return box(0, 0, 0, 0);
  Box was = d->dirty;
  if (d->tool == SMUDGE) {
    d->live = 0;
    if (!commit) {
      int id = patch_end(d);
      if (id) {
        patch_swap(d, id);
        patch_free(d, id);
      }
    }
    d->loaded = 0;
    return was;
  }
  if (commit && !d->exact && d->npts) {
    d->fresh = box(0, 0, 0, 0);
    Pt z = d->pts[d->npts - 1];
    z.t += 8;
    if (d->len > 0 || d->npts > 1) point(d, z, 1);
    d->dirty = join(d->dirty, d->fresh);
    if (d->b[B_TIN] > 0 && d->len < d->b[B_SIZE] * .5f) {
      /* It was a dot after all. */
      dry(d);
      float x = d->wx, y = d->wy;
      again(d);
      d->b[B_TIN] = d->b[B_TOUT] = 0;
      touch(d, x, y, z.p);
      d->dirty = d->fresh;
    } else if (d->b[B_TOUT] > 0 && d->len > d->b[B_SIZE] * .5f && d->b[B_WET] <= 0) {
      /* Now that it is known where it ends, it can end thin. */
      float total = d->len;
      dry(d);
      again(d);
      d->total = total;
      for (int i = 0; i < d->npts; i++) point(d, d->pts[i], 0);
      point(d, z, 1);
      d->dirty = d->fresh;
    }
  }
  was = join(was, d->dirty);
  if (commit && !empty(d->dirty)) {
    patch_begin(d, d->target);
    patch_touch(d, d->dirty);
    Bake b = {d};
    par(d->dirty.t, d->dirty.b, 48, bake, &b);
  }
  d->live = 0;
  dry(d);
  return was;
}

/* ---- For the library ---- */

void preview(const float *b, uint32_t color, uint32_t *out, int w, int h, int stride, int wave) {
  Doc *d = doc_new(w, h);
  if (!d) return;
  int id = layer_new(d);
  float q[B_N];
  memcpy(q, b, sizeof(q));
  q[B_SIZE] = CLAMP(q[B_SIZE], h * .10f, h * (q[B_SHAPE] >= 1 || q[B_HARD] < .6f ? .42f : .26f));
  q[B_SMOOTH] = 0;
  if (id) {
    d->unit = 1;
    if (q[B_WET] > 0) { /* something to mix with */
      for (int y = 0; y < h; y++) for (int x = w / 2; x < w * 5 / 8; x++) d->layer[id].px[y * w + x] = 0xff5078f0;
    }
    stroke_begin(d, id, PAINT, q, color, 0, 77);
    Pt p[60];
    float m = q[B_SIZE] * .6f + 4;
    for (int i = 0; i < 60; i++) {
      float t = i / 59.f;
      p[i].x = m + (w - 2 * m) * t;
      p[i].y = h / 2.f - (wave ? sinf(t * 2 * PI) * (h * .5f - q[B_SIZE] * .5f - 3) * .8f : 0);
      p[i].p = .35f + .65f * sinf(t * PI);
      p[i].t = i * (w / 60.f) / (.5f + 1.6f * sinf(t * PI));
    }
    stroke_to(d, p, 60);
    stroke_end(d, 1);
    patch_end(d);
    for (int y = 0; y < h; y++) memcpy(out + (size_t) y * stride, d->layer[id].px + (size_t) y * w, (size_t) w * 4);
  }
  doc_free(d);
}
