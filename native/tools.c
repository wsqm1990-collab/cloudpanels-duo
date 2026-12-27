/* Filling, choosing a part, adjusting, pushing and moving. */
#include "inner.h"
#include <stdio.h>

/* ---- Filling ---- */

static int unlike(uint32_t a, uint32_t b) {
  int m = 0;
  for (int i = 0; i < 32; i += 8) {
    int k = (int) (a >> i & 255) - (int) (b >> i & 255);
    k = k < 0 ? -k : k;
    m = MAX(m, k);
  }
  return m;
}

/* The points joined to this one that look like it. NULL: no memory. */
static uint8_t *region(const uint32_t *px, int w, int h, int x, int y, int tolerance, Box *at) {
  uint8_t *m = calloc((size_t) w * h, 1);
  int cap = 4096, n = 0;
  int *line = malloc((size_t) cap * 2 * sizeof(int));
  if (!m || !line) {
    free(m);
    free(line);
    return 0;
  }
  uint32_t seed = px[(size_t) y * w + x];
  Box q = box(x, y, x + 1, y + 1);
  line[0] = x;
  line[1] = y;
  n = 1;
  while (n) {
    n--;
    int u = line[2 * n], v = line[2 * n + 1];
    size_t row = (size_t) v * w;
    if (m[row + u]) continue;
    int l = u, r = u;
    while (l > 0 && !m[row + l - 1] && unlike(px[row + l - 1], seed) <= tolerance) l--;
    while (r < w - 1 && !m[row + r + 1] && unlike(px[row + r + 1], seed) <= tolerance) r++;
    memset(m + row + l, 255, (size_t) (r - l + 1));
    q = join(q, box(l, v, r + 1, v + 1));
    for (int d = -1; d <= 1; d += 2) {
      int z = v + d;
      if (z < 0 || z >= h) continue;
      size_t o = (size_t) z * w;
      for (int i = l; i <= r; i++) {
        if (m[o + i] || unlike(px[o + i], seed) > tolerance) continue;
        if (n == cap) {
          int *g = realloc(line, (size_t) cap * 4 * sizeof(int));
          if (!g) break;
          line = g;
          cap *= 2;
        }
        line[2 * n] = i;
        line[2 * n + 1] = z;
        n++;
        while (i < r && !m[o + i + 1] && unlike(px[o + i + 1], seed) <= tolerance) i++;
      }
    }
  }
  free(line);
  *at = q;
  return m;
}

static const uint32_t *look(Doc *d, int reference) {
  return reference > 0 && d->layer[reference].px ? d->layer[reference].px : d->comp;
}

/* reference: a layer to take the borders from; 0: all that is seen. */
Box fill(Doc *d, int layer, int x, int y, uint32_t color, int tolerance, int reference, int lock) {
  Box q = box(0, 0, 0, 0);
  if (x < 0 || y < 0 || x >= d->w || y >= d->h || !d->layer[layer].px) return q;
  if (d->sel && !d->sel[(size_t) y * d->w + x]) return q;
  const uint32_t *px = look(d, reference);
  uint32_t *o = d->layer[layer].px, seed = px[(size_t) y * d->w + x];
  uint8_t *m = region(px, d->w, d->h, x, y, tolerance, &q);
  if (!m) return box(0, 0, 0, 0);
  int w = d->w;
  q = meet(box(q.l - 2, q.t - 2, q.r + 2, q.b + 2), all_of(d));
  /* It goes a little under the lines around it, so that no light shows between. */
  for (int pass = 0; pass < 2; pass++) {
    uint8_t from = pass ? 254 : 255, put = pass ? 253 : 254;
    for (int j = q.t; j < q.b; j++)
      for (int i = q.l; i < q.r; i++) {
        size_t at = (size_t) j * w + i;
        if (m[at]) continue;
        if (i > 0 && m[at - 1] >= from || i < w - 1 && m[at + 1] >= from || j > 0 && m[at - w] >= from || j < d->h - 1 && m[at + w] >= from) m[at] = put;
      }
  }
  patch_begin(d, layer);
  patch_touch(d, q);
  color |= 0xff000000;
  for (int j = q.t; j < q.b; j++)
    for (int i = q.l; i < q.r; i++) {
      size_t at = (size_t) j * w + i;
      if (!m[at]) continue;
      int a = 255, under = 0;
      if (m[at] < 255) {
        /* On the line itself: as much as it still looks like what was filled. */
        a = 255 - MIN(255, unlike(px[at], seed) * (m[at] == 254 ? 1 : 2));
        under = 1;
      }
      if (d->sel) a = a * d->sel[at] / 255;
      if (a <= 0) continue;
      uint32_t p = o[at], k = p >> 24;
      if (lock) {
        o[at] = (mul(mul(color, k), a) & 0xffffff) + (mul(p, 255 - a) & 0xffffff) | k << 24;
        continue;
      }
      if (under && k < 255) o[at] = p + mul(color, 255 - k); /* behind the soft edge of the line */
      else o[at] = mul(color, a) + mul(p, 255 - a);
    }
  free(m);
  return q;
}

Box fill_all(Doc *d, int layer, uint32_t color, int lock) {
  Box q = d->sel ? sel_bounds(d) : all_of(d);
  if (empty(q)) return q;
  uint32_t *o = d->layer[layer].px;
  patch_begin(d, layer);
  patch_touch(d, q);
  color |= 0xff000000;
  for (int j = q.t; j < q.b; j++)
    for (int i = q.l; i < q.r; i++) {
      size_t at = (size_t) j * d->w + i;
      int a = d->sel ? d->sel[at] : 255;
      uint32_t p = o[at], k = p >> 24;
      if (!a) continue;
      o[at] = lock ? (mul(mul(color, k), a) & 0xffffff) + (mul(p, 255 - a) & 0xffffff) | k << 24 : mul(color, a) + mul(p, 255 - a);
    }
  return q;
}

Box erase_all(Doc *d, int layer) {
  Box q = d->sel ? sel_bounds(d) : all_of(d);
  if (empty(q)) return q;
  uint32_t *o = d->layer[layer].px;
  patch_begin(d, layer);
  patch_touch(d, q);
  for (int j = q.t; j < q.b; j++)
    for (int i = q.l; i < q.r; i++) {
      size_t at = (size_t) j * d->w + i;
      o[at] = d->sel ? mul(o[at], 255 - d->sel[at]) : 0;
    }
  return q;
}

uint32_t pick(Doc *d, int x, int y, int layer) {
  if (x < 0 || y < 0 || x >= d->w || y >= d->h) return 0;
  uint32_t p = look(d, layer)[(size_t) y * d->w + x], a = p >> 24;
  if (!a) return 0;
  uint32_t o = 0xff000000;
  for (int i = 0; i < 24; i += 8) o |= MIN(255u, ((p >> i & 255) * 255 + a / 2) / a) << i;
  return o;
}

/* ---- Choosing a part ---- */

void sel_none(Doc *d) {
  free(d->sel);
  d->sel = 0;
}

/* op: 0 in place of it, 1 more, 2 less, 3 only where both are */
static int ready(Doc *d, int op) {
  if (op == 0 && d->sel) memset(d->sel, 0, (size_t) d->w * d->h);
  if (d->sel) return 1;
  d->sel = calloc((size_t) d->w * d->h, 1);
  if (!d->sel) return 0;
  if (op >= 2) memset(d->sel, 255, (size_t) d->w * d->h); /* less than everything */
  return 1;
}

static inline uint8_t merge(int was, int now, int op) {
  return (uint8_t) (op == 2 ? MIN(was, 255 - now) : op == 3 ? MIN(was, now) : MAX(was, now));
}

void sel_put(Doc *d, const uint8_t *a, int stride, int step, Box at, int op) {
  if (!ready(d, op)) return;
  for (int y = 0; y < d->h; y++) {
    int in = y >= at.t && y < at.b;
    if (!in && op != 3) continue;
    for (int x = 0; x < d->w; x++) {
      int here = in && x >= at.l && x < at.r;
      if (!here && op != 3) continue;
      uint8_t *s = d->sel + (size_t) y * d->w + x;
      *s = merge(*s, here ? a[(size_t) (y - at.t) * stride + (x - at.l) * step] : 0, op);
    }
  }
}

void sel_auto(Doc *d, int layer, int x, int y, int tolerance, int op) {
  if (x < 0 || y < 0 || x >= d->w || y >= d->h) return;
  Box q;
  uint8_t *m = region(look(d, layer), d->w, d->h, x, y, tolerance, &q);
  if (!m) return;
  sel_put(d, m, d->w, 1, all_of(d), op);
  free(m);
}

void sel_layer(Doc *d, int layer, int op) {
  uint32_t *p = d->layer[layer].px;
  if (p) sel_put(d, (const uint8_t *) p + 3, d->w * 4, 4, all_of(d), op);
}

void sel_invert(Doc *d) {
  if (!d->sel) return;
  for (size_t i = 0, n = (size_t) d->w * d->h; i < n; i++) d->sel[i] = 255 - d->sel[i];
}

/* A running mean along a line. */
static void mean8(uint8_t *p, int n, int step, int r, uint8_t *room) {
  int sum = 0, all = 2 * r + 1;
  for (int i = 0; i < n; i++) room[i] = p[i * step];
  for (int i = -r; i <= r; i++) sum += i >= 0 && i < n ? room[i] : i < 0 ? room[0] : room[n - 1];
  for (int i = 0; i < n; i++) {
    p[i * step] = (uint8_t) ((sum + all / 2) / all);
    int out = i - r, in = i + r + 1;
    sum += (in < n ? room[in] : room[n - 1]) - (out >= 0 ? room[out] : room[0]);
  }
}

void sel_feather(Doc *d, float r) {
  if (!d->sel || r < 1) return;
  uint8_t *room = malloc((size_t) MAX(d->w, d->h));
  if (!room) return;
  int k = MAX(1, (int) (r / 2));
  for (int pass = 0; pass < 2; pass++) {
    for (int y = 0; y < d->h; y++) mean8(d->sel + (size_t) y * d->w, d->w, 1, k, room);
    for (int x = 0; x < d->w; x++) mean8(d->sel + x, d->h, d->w, k, room);
  }
  free(room);
}

void sel_grow(Doc *d, int by) {
  if (!d->sel || !by) return;
  int more = by > 0, n = more ? by : -by, w = d->w, h = d->h;
  uint8_t *t = malloc((size_t) w * h);
  if (!t) return;
  while (n--) {
    memcpy(t, d->sel, (size_t) w * h);
    for (int y = 0; y < h; y++)
      for (int x = 0; x < w; x++) {
        size_t i = (size_t) y * w + x;
        int v = t[i];
        if (x > 0) v = more ? MAX(v, t[i - 1]) : MIN(v, t[i - 1]);
        if (x < w - 1) v = more ? MAX(v, t[i + 1]) : MIN(v, t[i + 1]);
        if (y > 0) v = more ? MAX(v, t[i - w]) : MIN(v, t[i - w]);
        if (y < h - 1) v = more ? MAX(v, t[i + w]) : MIN(v, t[i + w]);
        d->sel[i] = (uint8_t) v;
      }
  }
  free(t);
}

/* Only inside of this box, without the stripes: for mending a part of the sheet. */
void sel_box(Doc *d, Box b) {
  b = meet(b, all_of(d));
  if (!d->sel) d->sel = malloc((size_t) d->w * d->h);
  if (!d->sel) return;
  memset(d->sel, 0, (size_t) d->w * d->h);
  for (int y = b.t; y < b.b; y++) if (b.r > b.l) memset(d->sel + (size_t) y * d->w + b.l, 255, (size_t) (b.r - b.l));
}

Box sel_bounds(Doc *d) {
  if (!d->sel) return all_of(d);
  int l = d->w, r = 0, t = -1, b = 0;
  for (int y = 0; y < d->h; y++) {
    const uint8_t *q = d->sel + (size_t) y * d->w;
    int x = 0, z = d->w;
    while (x < z && !q[x]) x++;
    if (x == z) continue;
    while (!q[z - 1]) z--;
    if (t < 0) t = y;
    b = y + 1;
    l = MIN(l, x);
    r = MAX(r, z);
  }
  return t < 0 ? box(0, 0, 0, 0) : box(l, t, r, b);
}

/* ---- Adjusting ---- */

static void nofrom(Doc *d) {
  if (d->fromown) free(d->from);
  d->from = 0;
  d->fromown = d->fromx = d->fromy = 0;
}

void adj_begin(Doc *d, int layer) {
  size_t n = (size_t) d->w * d->h * 4;
  if (d->adj) adj_end(d, 0);
  nofrom(d);
  if (!d->orig) d->orig = malloc(n);
  if (!d->orig) return;
  memcpy(d->orig, d->layer[layer].px, n);
  d->adj = layer;
  d->adjbox = box(0, 0, 0, 0);
  free(d->push);
  d->push = 0;
}

typedef struct {
  Doc *d;
  int kind;
  const float *p;
  const uint8_t *lut;
  const uint32_t *in;
  uint32_t *out;
  Box r;
} Adjust;

static inline void apart(uint32_t p, int *c) { /* without its alpha */
  int a = p >> 24;
  if (a == 255) {
    c[0] = p & 255;
    c[1] = p >> 8 & 255;
    c[2] = p >> 16 & 255;
  } else for (int i = 0; i < 3; i++) c[i] = MIN(255, ((int) (p >> (8 * i) & 255) * 255 + a / 2) / a);
}

static inline uint32_t whole(const int *c, int a) {
  uint32_t o = (uint32_t) a << 24;
  for (int i = 0; i < 3; i++) o |= (uint32_t) d255(CLAMP(c[i], 0, 255) * a) << (8 * i);
  return o;
}

static inline uint32_t at(const uint32_t *px, const Doc *d, int x, int y) {
  x = CLAMP(x, 0, d->w - 1);
  y = CLAMP(y, 0, d->h - 1);
  return px[(size_t) y * d->w + x];
}

static inline uint32_t mid(uint32_t a, uint32_t b, uint32_t f) {
  uint32_t rb = (a & 0xff00ff) * (256 - f) + (b & 0xff00ff) * f, ga = (a >> 8 & 0xff00ff) * (256 - f) + (b >> 8 & 0xff00ff) * f;
  return (rb >> 8 & 0xff00ff) | (ga & 0xff00ff00);
}

static uint32_t sample(const uint32_t *px, const Doc *d, float x, float y) {
  int fx = (int) floorf(x * 256), fy = (int) floorf(y * 256), ix = fx >> 8, iy = fy >> 8;
  return mid(mid(at(px, d, ix, iy), at(px, d, ix + 1, iy), fx & 255), mid(at(px, d, ix, iy + 1), at(px, d, ix + 1, iy + 1), fx & 255), fy & 255);
}

static inline uint32_t hash(int x, int y, uint32_t s) {
  uint32_t h = (uint32_t) x * 374761393u + (uint32_t) y * 668265263u + s * 2246822519u;
  h = (h ^ h >> 13) * 1274126177u;
  return h ^ h >> 16;
}

static float smoothnoise(float x, float y, uint32_t s) {
  int ix = (int) floorf(x), iy = (int) floorf(y);
  float fx = x - ix, fy = y - iy;
  fx = fx * fx * (3 - 2 * fx);
  fy = fy * fy * (3 - 2 * fy);
  float a = (hash(ix, iy, s) & 0xffff) / 65535.f, b = (hash(ix + 1, iy, s) & 0xffff) / 65535.f, c = (hash(ix, iy + 1, s) & 0xffff) / 65535.f, d = (hash(ix + 1, iy + 1, s) & 0xffff) / 65535.f;
  return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
}

static void hsb(int *c, float dh, float ks, float kb) {
  float r = c[0], g = c[1], b = c[2], x = MAX(r, MAX(g, b)), n = MIN(r, MIN(g, b)), l = (x + n) / 2, k = x - n;
  if (k > 0 && (dh != 0 || ks != 0)) {
    float h = x == r ? fmodf((g - b) / k + 6, 6) : x == g ? (b - r) / k + 2 : (r - g) / k + 4;
    float s = l < 127.5f ? k / (x + n) : k / (510 - x - n);
    h = fmodf(h + dh * 6 + 12, 6);
    s = ks < 0 ? s * (1 + ks) : s + (1 - s) * ks * MIN(1, s * 3);
    float q = (l < 127.5f ? l * (1 + s) : l + s * (255 - l)), p = 2 * l - q, v[3];
    for (int i = 0; i < 3; i++) {
      float t = fmodf(h + (i == 0 ? 2 : i == 1 ? 0 : 4) + 6, 6);
      v[i] = t < 1 ? p + (q - p) * t : t < 3 ? q : t < 4 ? p + (q - p) * (4 - t) : p;
    }
    for (int i = 0; i < 3; i++) c[i] = (int) (v[i] + .5f);
  } else if (ks < -.999f) c[0] = c[1] = c[2] = (int) l;
  if (kb != 0) for (int i = 0; i < 3; i++) c[i] = (int) (kb < 0 ? c[i] * (1 + kb) : c[i] + (255 - c[i]) * kb);
}

/* The ones that look at one point at a time, or a few around it. */
static void points(void *v, int y0, int y1) {
  Adjust *k = v;
  Doc *d = k->d;
  const float *p = k->p;
  for (int y = y0; y < y1; y++) {
    const uint32_t *in = k->in + (size_t) y * d->w;
    uint32_t *o = k->out + (size_t) y * d->w;
    for (int x = k->r.l; x < k->r.r; x++) {
      uint32_t q = in[x];
      int a = q >> 24, c[3];
      switch (k->kind) {
        case A_OPACITY: o[x] = mul(q, (uint32_t) (p[0] * 255)); break;
        case A_HSB:
          if (!a) break;
          apart(q, c);
          hsb(c, p[0], p[1], p[2]);
          o[x] = whole(c, a);
          break;
        case A_BALANCE: { /* p: shadows, middles and lights, for each of r g b */
          if (!a) break;
          apart(q, c);
          float l = (c[0] * 77 + c[1] * 151 + c[2] * 28) / 65280.f, s = MAX(0, 1 - 2.2f * l), h = MAX(0, 2.2f * l - 1.2f), m = MAX(0, 1 - s - h);
          for (int i = 0; i < 3; i++) c[i] += (int) ((p[i] * s + p[3 + i] * m + p[6 + i] * h) * 110);
          o[x] = whole(c, a);
          break;
        }
        case A_CURVES: /* lut: all, r, g, b */
          if (!a) break;
          apart(q, c);
          for (int i = 0; i < 3; i++) c[i] = k->lut[256 * (i + 1) + k->lut[c[i]]];
          o[x] = whole(c, a);
          break;
        case A_GRADIENT: { /* lut: 256 colours */
          if (!a) break;
          apart(q, c);
          int l = (c[0] * 77 + c[1] * 151 + c[2] * 28) >> 8;
          for (int i = 0; i < 3; i++) c[i] += (int) ((k->lut[l * 3 + i] - c[i]) * p[0]);
          o[x] = whole(c, a);
          break;
        }
        case A_POSTER: {
          if (!a) break;
          apart(q, c);
          int n = MAX(2, (int) p[0]) - 1;
          for (int i = 0; i < 3; i++) c[i] = (c[i] * n + 127) / 255 * 255 / n;
          o[x] = whole(c, a);
          break;
        }
        case A_INVERT:
          if (!a) break;
          apart(q, c);
          for (int i = 0; i < 3; i++) c[i] = 255 - c[i];
          o[x] = whole(c, a);
          break;
        case A_NOISE: { /* how much, size, turbulence, one colour or three */
          if (!a) break;
          apart(q, c);
          for (int i = 0; i < 3; i++) {
            uint32_t s = p[3] > 0 ? 1 : i + 1;
            float n, z = MAX(1, p[1]);
            n = z <= 1.05f ? (hash(x, y, s) & 0xffff) / 32767.5f - 1 : smoothnoise(x / z, y / z, s) * 2 - 1;
            if (p[2] > 0) n = n * (1 - p[2] * .5f) + p[2] * (smoothnoise(x / z * 2.7f, y / z * 2.7f, s + 9) * 2 - 1);
            c[i] += (int) (n * p[0] * 150);
          }
          o[x] = whole(c, a);
          break;
        }
        case A_FRINGE: { /* the colours come apart: around a point, or to one side */
          float ux = p[3] > 0 ? p[1] : (x - p[1]) * p[0] * .06f, uy = p[3] > 0 ? p[2] : (y - p[2]) * p[0] * .06f;
          uint32_t r = sample(k->in, d, x + ux, y + uy), b = sample(k->in, d, x - ux, y - uy);
          int al = MAX(a, MAX((int) (r >> 24), (int) (b >> 24)));
          o[x] = (r & 255) | (q & 0xff00) | (b & 0xff0000) | (uint32_t) al << 24;
          break;
        }
        case A_MOTION: { /* angle, how far */
          float cs = cosf(p[1]), sn = sinf(p[1]);
          int n = CLAMP((int) p[0], 1, 48);
          uint32_t s[4] = {0, 0, 0, 0};
          for (int i = 0; i <= n; i++) {
            float t = (i / (float) n - .5f) * p[0];
            uint32_t g = at(k->in, d, (int) (x + t * cs + .5f), (int) (y + t * sn + .5f));
            for (int j = 0; j < 4; j++) s[j] += g >> (8 * j) & 255;
          }
          n++;
          o[x] = s[0] / n | s[1] / n << 8 | s[2] / n << 16 | s[3] / n << 24;
          break;
        }
        case A_ZOOM: { /* from a point: how much, x, y */
          int n = 20;
          uint32_t s[4] = {0, 0, 0, 0};
          for (int i = 0; i < n; i++) {
            float t = 1 - p[0] * .5f * i / n;
            uint32_t g = at(k->in, d, (int) (p[1] + (x - p[1]) * t + .5f), (int) (p[2] + (y - p[2]) * t + .5f));
            for (int j = 0; j < 4; j++) s[j] += g >> (8 * j) & 255;
          }
          o[x] = s[0] / n | s[1] / n << 8 | s[2] / n << 16 | s[3] / n << 24;
          break;
        }
        case A_GLITCH: { /* how much, block, kind */
          int z = MAX(4, (int) p[1]);
          uint32_t row = hash(0, y / z, 5);
          float on = (row & 255) / 255.f < .25f + p[0] * .6f ? 1 : 0, dx = ((row >> 8 & 0xffff) / 32767.5f - 1) * p[0] * 90 * on;
          if (p[2] < .5f) o[x] = at(k->in, d, (int) (x + dx), y);
          else if (p[2] < 1.5f) dx = sinf(y / (float) z * 1.7f) * p[0] * 40, o[x] = at(k->in, d, (int) (x + dx), y);
          else {
            uint32_t r = at(k->in, d, (int) (x + dx), y), b = at(k->in, d, (int) (x - dx - p[0] * 14), y);
            int al = MAX(a, MAX((int) (r >> 24), (int) (b >> 24)));
            o[x] = (r & 255) | (q & 0xff00) | (b & 0xff0000) | (uint32_t) al << 24;
          }
          if ((y & 3) == 0 && p[2] >= 1.5f) o[x] = (mul(o[x], 215) & 0xffffff) | (o[x] & 0xff000000);
          break;
        }
        case A_HALFTONE: { /* size, 0: colour 1: one ink, how much */
          float z = MAX(3, p[0]);
          uint32_t r = 0;
          int al = 0;
          for (int i = 0; i < 3; i++) {
            float an = p[1] > 0 ? .785f : i == 0 ? .26f : i == 1 ? 1.31f : .02f, cs = cosf(an), sn = sinf(an);
            float u = (x * cs + y * sn) / z, w = (-x * sn + y * cs) / z, cu = floorf(u) + .5f, cw = floorf(w) + .5f;
            float px = (cu * cs - cw * sn) * z, py = (cu * sn + cw * cs) * z;
            uint32_t g = at(k->in, d, (int) px, (int) py);
            int e[3] = {255, 255, 255}, ga = g >> 24;
            if (ga) apart(g, e);
            float ink = 1 - (p[1] > 0 ? (e[0] * 77 + e[1] * 151 + e[2] * 28) / 65280.f : e[i] / 255.f);
            float rad = sqrtf(ink * 1.27f) * .5f * z, far = hypotf(u - cu, w - cw) * z, cov = CLAMP(rad - far + .5f, 0, 1);
            int v = (int) (255 * (1 - cov));
            r |= (uint32_t) v << (8 * i);
            al = MAX(al, ga);
            if (p[1] > 0) {
              r = (uint32_t) v * 0x010101u;
              break;
            }
          }
          r = (mul(r | 0xff000000, al) & 0xffffff) | (uint32_t) al << 24;
          o[x] = p[2] >= .999f ? r : mid(q, r, (uint32_t) (p[2] * 256));
          break;
        }
        case A_RECOLOR: { /* tolerance; seed colour and the new one are in p */
          if (!a) break;
          apart(q, c);
          int m = 0;
          for (int i = 0; i < 3; i++) m = MAX(m, abs(c[i] - (int) p[1 + i]));
          float t = CLAMP((p[0] * 255 - m) / 24 + 1, 0, 1);
          if (t <= 0) break;
          for (int i = 0; i < 3; i++) c[i] += (int) ((CLAMP(c[i] + p[4 + i] - p[1 + i], 0, 255) - c[i]) * t);
          o[x] = whole(c, a);
          break;
        }
      }
    }
  }
}

/* Three running means are nearly the bell curve. */
typedef struct {
  uint32_t *in, *out;
  int w, h, r;
} Blur;

static void along(void *v, int y0, int y1) { /* rows in, columns out: twice puts it back */
  Blur *b = v;
  int r = b->r, n = 2 * r + 1, w = b->w, h = b->h;
  uint32_t half = (uint32_t) n / 2, inv = (uint32_t) ((1u << 24) / (uint32_t) n) + 1;
  for (int y = y0; y < y1; y++) {
    const uint32_t *p = b->in + (size_t) y * w;
    uint32_t s[4] = {half, half, half, half};
    for (int i = -r; i <= r; i++) {
      uint32_t q = p[CLAMP(i, 0, w - 1)];
      for (int j = 0; j < 4; j++) s[j] += q >> (8 * j) & 255;
    }
    uint32_t *o = b->out + y;
    for (int x = 0; x < w; x++, o += h) {
      *o = (uint32_t) ((uint64_t) s[0] * inv >> 24) | (uint32_t) ((uint64_t) s[1] * inv >> 24) << 8 | (uint32_t) ((uint64_t) s[2] * inv >> 24) << 16 | (uint32_t) ((uint64_t) s[3] * inv >> 24) << 24;
      uint32_t in = p[MIN(w - 1, x + r + 1)], out = p[MAX(0, x - r)];
      for (int j = 0; j < 4; j++) s[j] += (in >> (8 * j) & 255) - (out >> (8 * j) & 255);
    }
  }
}

static int blur(uint32_t *px, int w, int h, float sigma) {
  if (sigma < .3f) return 1;
  uint32_t *t = malloc((size_t) w * h * 4);
  if (!t) return 0;
  int want = MAX(1, (int) lrintf(sqrtf(sigma * sigma * 4 + 1) / 2));
  for (int i = 0; i < 3; i++) {
    Blur a = {px, t, w, h, want}, b = {t, px, h, w, want};
    par(0, h, 32, along, &a);
    par(0, w, 32, along, &b);
  }
  free(t);
  return 1;
}

/* Copies a box out, with some room around it. */
static uint32_t *cut(const uint32_t *px, const Doc *d, Box r) {
  int w = r.r - r.l, h = r.b - r.t;
  uint32_t *o = malloc((size_t) w * h * 4);
  if (o) for (int y = 0; y < h; y++) memcpy(o + (size_t) y * w, px + (size_t) (y + r.t) * d->w + r.l, (size_t) w * 4);
  return o;
}

static void warp(void *v, int y0, int y1) {
  Adjust *k = v;
  Doc *d = k->d;
  for (int y = y0; y < y1; y++)
    for (int x = k->r.l; x < k->r.r; x++) {
      int gx = MIN(x >> 2, d->pw - 2), gy = MIN(y >> 2, d->ph - 2);
      float fx = (x - (gx << 2)) / 4.f, fy = (y - (gy << 2)) / 4.f;
      const float *a = d->push + ((size_t) gy * d->pw + gx) * 2, *b = a + d->pw * 2;
      float ux = (a[0] * (1 - fx) + a[2] * fx) * (1 - fy) + (b[0] * (1 - fx) + b[2] * fx) * fy;
      float uy = (a[1] * (1 - fx) + a[3] * fx) * (1 - fy) + (b[1] * (1 - fx) + b[3] * fx) * fy;
      size_t i = (size_t) y * d->w + x;
      k->out[i] = ux == 0 && uy == 0 ? k->in[i] : sample(k->in, d, x + ux, y + uy);
    }
}

/* Only where it is chosen. */
static void within(Doc *d, Box r) {
  if (!d->sel) return;
  uint32_t *px = d->layer[d->adj].px;
  for (int y = r.t; y < r.b; y++)
    for (int x = r.l; x < r.r; x++) {
      size_t i = (size_t) y * d->w + x;
      int s = d->sel[i];
      if (s < 255) px[i] = mul(px[i], s) + mul(d->orig[i], 255 - s);
    }
}

Box adj_apply(Doc *d, int kind, const float *p, const uint8_t *lut) {
  if (!d->adj || !d->orig) return box(0, 0, 0, 0);
  uint32_t *px = d->layer[d->adj].px;
  size_t row = (size_t) d->w * 4;
  /* What the last try touched goes back first. */
  Box was = d->adjbox, r = d->sel ? sel_bounds(d) : all_of(d);
  if (!empty(was)) for (int y = was.t; y < was.b; y++) memcpy(px + (size_t) y * d->w + was.l, d->orig + (size_t) y * d->w + was.l, (size_t) (was.r - was.l) * 4);
  d->adjbox = r;
  if (empty(r)) return was;
  Adjust k = {d, kind, p, lut, d->orig, px, r};
  if (kind == A_GAUSS || kind == A_SHARPEN || kind == A_BLOOM) {
    float sigma = kind == A_SHARPEN ? 1.2f : kind == A_BLOOM ? MAX(1, p[1]) : p[0];
    int pad = (int) (sigma * 3) + 2;
    Box g = meet(box(r.l - pad, r.t - pad, r.r + pad, r.b + pad), all_of(d));
    int w = g.r - g.l, h = g.b - g.t;
    uint32_t *t = cut(d->orig, d, g);
    if (!t) return was;
    if (kind == A_BLOOM)
      /* Only the lights shine. */
      for (size_t i = 0, n = (size_t) w * h; i < n; i++) {
        uint32_t q = t[i];
        int l = MAX((int) (q & 255), MAX((int) (q >> 8 & 255), (int) (q >> 16 & 255))), from = (int) (p[2] * 255), m = l <= from ? 0 : (l - from) * 255 / MAX(1, 255 - from);
        t[i] = mul(q, m);
      }
    blur(t, w, h, sigma);
    for (int y = r.t; y < r.b; y++)
      for (int x = r.l; x < r.r; x++) {
        size_t i = (size_t) y * d->w + x;
        uint32_t q = d->orig[i], b = t[(size_t) (y - g.t) * w + x - g.l], o = 0;
        if (kind == A_GAUSS) o = b;
        else if (kind == A_SHARPEN) {
          int a = q >> 24;
          o = (uint32_t) a << 24;
          for (int j = 0; j < 24; j += 8) {
            int s = q >> j & 255, m = b >> j & 255, v = s + (int) ((s - m) * p[0] * 4);
            o |= (uint32_t) CLAMP(v, 0, a) << j;
          }
        } else {
          b = mul(b, (uint32_t) (p[0] * 255));
          for (int j = 0; j < 32; j += 8) {
            int s = q >> j & 255, m = b >> j & 255;
            o |= (uint32_t) (s + m - d255(s * m)) << j;
          }
        }
        px[i] = o;
      }
    free(t);
  } else if (kind == A_LIQUIFY) {
    if (d->push) par(r.t, r.b, 32, warp, &k);
  } else par(r.t, r.b, 24, points, &k);
  within(d, r);
  (void) row;
  return join(was, r);
}

Box adj_end(Doc *d, int commit) {
  int id = d->adj;
  Box r = d->adjbox;
  if (!id || !d->orig) return box(0, 0, 0, 0);
  d->adj = 0;
  uint32_t *px = d->layer[id].px;
  if (commit && !empty(r)) {
    /* The patch wants to see it as it was. */
    size_t n = (size_t) d->w * d->h;
    d->layer[id].px = d->orig;
    patch_begin(d, id);
    for (int y = r.t / TILE * TILE; y < r.b; y += TILE)
      for (int x = r.l / TILE * TILE; x < r.r; x += TILE) {
        int same = 1;
        for (int j = y; j < MIN(y + TILE, d->h) && same; j++) same = !memcmp(px + (size_t) j * d->w + x, d->orig + (size_t) j * d->w + x, (size_t) (MIN(x + TILE, d->w) - x) * 4);
        if (!same) patch_touch(d, box(x, y, x + TILE, y + TILE));
      }
    d->layer[id].px = px;
    (void) n;
  } else if (!empty(r)) for (int y = r.t; y < r.b; y++) memcpy(px + (size_t) y * d->w + r.l, d->orig + (size_t) y * d->w + r.l, (size_t) (r.r - r.l) * 4);
  free(d->orig);
  d->orig = 0;
  free(d->push);
  d->push = 0;
  d->adjbox = box(0, 0, 0, 0);
  return r;
}

/* The layer goes back to what it was, and the adjusted one is what the brush brings. */
int adj_pencil(Doc *d) {
  if (!d->adj || !d->orig) return 0;
  uint32_t *t = d->layer[d->adj].px;
  nofrom(d);
  d->layer[d->adj].px = d->orig;
  d->from = t;
  d->fromown = 1;
  d->orig = 0;
  d->adj = 0;
  d->adjbox = box(0, 0, 0, 0);
  return 1;
}

/* A copy of the layer, seen from elsewhere. */
void clone_from(Doc *d, int layer, int dx, int dy) {
  if (layer <= 0) {
    nofrom(d);
    return;
  }
  if (d->fromown != 2 || !d->from) {
    nofrom(d);
    d->from = malloc((size_t) d->w * d->h * 4);
  }
  if (!d->from) return;
  memcpy(d->from, d->layer[layer].px, (size_t) d->w * d->h * 4);
  d->fromown = 2;
  d->fromx = dx;
  d->fromy = dy;
}

/* mode: 0 push, 1 and 2 twirl, 3 pinch, 4 expand, 5 crystals, 6 put back */
Box liquify(Doc *d, int mode, float x, float y, float dx, float dy, float r, float power) {
  if (!d->adj || !d->orig) return box(0, 0, 0, 0);
  if (!d->push) {
    d->pw = d->w / 4 + 2;
    d->ph = d->h / 4 + 2;
    d->push = calloc((size_t) d->pw * d->ph * 2, sizeof(float));
    if (!d->push) return box(0, 0, 0, 0);
  }
  Box g = meet(box((int) ((x - r) / 4) - 1, (int) ((y - r) / 4) - 1, (int) ((x + r) / 4) + 2, (int) ((y + r) / 4) + 2), box(0, 0, d->pw, d->ph));
  if (empty(g)) return g;
  int w = g.r - g.l;
  float *old = malloc((size_t) w * (g.b - g.t) * 2 * sizeof(float));
  if (!old) return box(0, 0, 0, 0);
  for (int j = g.t; j < g.b; j++) memcpy(old + (size_t) (j - g.t) * w * 2, d->push + ((size_t) j * d->pw + g.l) * 2, (size_t) w * 2 * sizeof(float));
  for (int j = g.t; j < g.b; j++)
    for (int i = g.l; i < g.r; i++) {
      float px = i * 4 - x, py = j * 4 - y, q = sqrtf(px * px + py * py) / r;
      if (q >= 1) continue;
      float f = (1 - q * q), mx = 0, my = 0;
      f = f * f * power;
      float *o = d->push + ((size_t) j * d->pw + i) * 2;
      switch (mode) {
        case 0: mx = -dx * f; my = -dy * f; break;
        case 1: mx = -py * f * .12f; my = px * f * .12f; break;
        case 2: mx = py * f * .12f; my = -px * f * .12f; break;
        case 3: mx = px * f * .10f; my = py * f * .10f; break;
        case 4: mx = -px * f * .10f; my = -py * f * .10f; break;
        case 5: {
          float n = (hash(i / 2, j / 2, 3) & 255) / 255.f - .35f;
          mx = -px * f * .22f * n;
          my = -py * f * .22f * n;
          break;
        }
        case 6: o[0] *= 1 - f * .5f; o[1] *= 1 - f * .5f; continue;
      }
      /* Where it comes from, seen through what was already pushed. */
      float u = CLAMP(i + mx / 4 - g.l, 0, w - 1.001f), v = CLAMP(j + my / 4 - g.t, 0, g.b - g.t - 1.001f);
      int iu = (int) u, iv = (int) v;
      float fu = u - iu, fv = v - iv;
      const float *a = old + ((size_t) iv * w + iu) * 2, *b = iv + 1 < g.b - g.t ? a + w * 2 : a;
      int s = iu + 1 < w ? 2 : 0;
      for (int c = 0; c < 2; c++) o[c] = (c ? my : mx) + (a[c] * (1 - fu) + a[s + c] * fu) * (1 - fv) + (b[c] * (1 - fu) + b[s + c] * fu) * fv;
    }
  free(old);
  Box z = meet(box((int) (x - r) - 5, (int) (y - r) - 5, (int) (x + r) + 6, (int) (y + r) + 6), all_of(d));
  if (d->sel) z = meet(z, sel_bounds(d));
  if (empty(z)) return z;
  Adjust k = {d, A_LIQUIFY, 0, 0, d->orig, d->layer[d->adj].px, z};
  par(z.t, z.b, 48, warp, &k);
  within(d, z);
  d->adjbox = join(d->adjbox, z);
  return z;
}

/* ---- Moving ---- */

/* What is chosen of a layer, by itself. cut: it leaves the layer; the patch stays open. */
uint32_t *lift(Doc *d, int layer, Box *at, int take) {
  Box r = layer_bounds(d, layer, 1);
  if (d->sel) r = meet(r, sel_bounds(d));
  *at = r;
  if (empty(r)) return 0;
  uint32_t *o = cut(d->layer[layer].px, d, r);
  if (!o) return 0;
  int w = r.r - r.l;
  if (take) {
    patch_begin(d, layer);
    patch_touch(d, r);
  }
  for (int y = r.t; y < r.b; y++) {
    uint32_t *p = d->layer[layer].px + (size_t) y * d->w, *q = o + (size_t) (y - r.t) * w;
    const uint8_t *s = d->sel ? d->sel + (size_t) y * d->w : 0;
    for (int x = r.l; x < r.r; x++) {
      if (s) q[x - r.l] = mul(q[x - r.l], s[x]);
      if (take) p[x] = s ? mul(p[x], 255 - s[x]) : 0;
    }
  }
  return o;
}

static inline uint32_t spot(const uint32_t *px, int w, int h, int x, int y) {
  return x < 0 || y < 0 || x >= w || y >= h ? 0 : px[(size_t) y * w + x];
}

/* Between the points; beyond the border there is nothing, which keeps the edges soft. */
static uint32_t between(const uint32_t *px, int w, int h, float x, float y) {
  int fx = (int) floorf(x * 256), fy = (int) floorf(y * 256), ix = fx >> 8, iy = fy >> 8;
  if (ix < -1 || iy < -1 || ix >= w || iy >= h) return 0;
  return mid(mid(spot(px, w, h, ix, iy), spot(px, w, h, ix + 1, iy), fx & 255), mid(spot(px, w, h, ix, iy + 1), spot(px, w, h, ix + 1, iy + 1), fx & 255), fy & 255);
}

/* Made much smaller, it is halved first, so that nothing is skipped. */
static uint32_t *halved(const uint32_t *px, int *w, int *h) {
  int nw = MAX(1, *w / 2), nh = MAX(1, *h / 2);
  uint32_t *o = malloc((size_t) nw * nh * 4);
  if (!o) return 0;
  shrink_px(px, *w, *h, o, nw, nh, nw);
  *w = nw;
  *h = nh;
  return o;
}

/* inv: from the drawing to the piece, 3 x 3, so that it may lean away. */
Box land(Doc *d, int layer, const uint32_t *px, int w, int h, const float *inv, int nearest) {
  /* Where its corners go, by turning the matrix back. */
  float a = inv[0], b = inv[1], c = inv[2], e = inv[3], f = inv[4], g = inv[5], i = inv[6], j = inv[7], k = inv[8];
  float m[9] = {f * k - g * j, c * j - b * k, b * g - c * f, g * i - e * k, a * k - c * i, c * e - a * g, e * j - f * i, b * i - a * j, a * f - b * e};
  float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
  for (int q = 0; q < 4; q++) {
    float u = q & 1 ? w : 0, v = q & 2 ? h : 0, z = m[6] * u + m[7] * v + m[8];
    if (fabsf(z) < 1e-9f) continue;
    float x = (m[0] * u + m[1] * v + m[2]) / z, y = (m[3] * u + m[4] * v + m[5]) / z;
    x0 = MIN(x0, x);
    y0 = MIN(y0, y);
    x1 = MAX(x1, x);
    y1 = MAX(y1, y);
  }
  Box r = meet(box((int) floorf(MAX(x0, -1e6f)) - 1, (int) floorf(MAX(y0, -1e6f)) - 1, (int) ceilf(MIN(x1, 1e6f)) + 1, (int) ceilf(MIN(y1, 1e6f)) + 1), all_of(d));
  if (empty(r)) return r;
  patch_touch(d, r);
  uint32_t *own = 0;
  float step = hypotf(a, e), more = hypotf(b, f), scale = 1;
  while (!nearest && k > .5f && MIN(step, more) * scale > 1.7f && w > 2 && h > 2) {
    uint32_t *t = halved(own ? own : px, &w, &h);
    if (!t) break;
    free(own);
    own = t;
    scale *= .5f;
  }
  const uint32_t *src = own ? own : px;
  for (int y = r.t; y < r.b; y++) {
    uint32_t *o = d->layer[layer].px + (size_t) y * d->w;
    for (int x = r.l; x < r.r; x++) {
      float dx = x + .5f, dy = y + .5f, z = i * dx + j * dy + k;
      if (z <= 1e-6f) continue;
      float u = (a * dx + b * dy + c) / z * scale, v = (e * dx + f * dy + g) / z * scale;
      uint32_t s = nearest ? spot(src, w, h, (int) floorf(u), (int) floorf(v)) : between(src, w, h, u - .5f, v - .5f);
      if (s >> 24) o[x] = s + mul(o[x], 255 - (s >> 24));
    }
  }
  free(own);
  return r;
}

static float side(float ax, float ay, float bx, float by, float x, float y) {
  return (bx - ax) * (y - ay) - (by - ay) * (x - ax);
}

/* A net of (gw + 1) x (gh + 1) points, each at xy in the drawing. */
Box land_mesh(Doc *d, int layer, const uint32_t *px, int w, int h, int gw, int gh, const float *xy, int nearest) {
  float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
  int n = (gw + 1) * (gh + 1);
  for (int i = 0; i < n; i++) {
    x0 = MIN(x0, xy[2 * i]);
    y0 = MIN(y0, xy[2 * i + 1]);
    x1 = MAX(x1, xy[2 * i]);
    y1 = MAX(y1, xy[2 * i + 1]);
  }
  Box r = meet(box((int) floorf(x0) - 1, (int) floorf(y0) - 1, (int) ceilf(x1) + 1, (int) ceilf(y1) + 1), all_of(d));
  if (empty(r)) return r;
  patch_touch(d, r);
  int rw = r.r - r.l;
  uint8_t *done = calloc((size_t) rw * (r.b - r.t), 1); /* no point is painted twice where two triangles meet */
  if (!done) return box(0, 0, 0, 0);
  uint32_t *o = d->layer[layer].px;
  for (int j = 0; j < gh; j++)
    for (int i = 0; i < gw; i++)
      for (int t = 0; t < 2; t++) {
        int v[3] = {t ? (j + 1) * (gw + 1) + i + 1 : j * (gw + 1) + i, j * (gw + 1) + i + 1, (j + 1) * (gw + 1) + i};
        float tx[3], ty[3], tu[3], tv[3];
        for (int q = 0; q < 3; q++) {
          tx[q] = xy[2 * v[q]];
          ty[q] = xy[2 * v[q] + 1];
          tu[q] = v[q] % (gw + 1) * (float) w / gw;
          tv[q] = v[q] / (gw + 1) * (float) h / gh;
        }
        float area = side(tx[0], ty[0], tx[1], ty[1], tx[2], ty[2]);
        if (fabsf(area) < 1e-4f) continue;
        Box z = meet(box((int) floorf(MIN(tx[0], MIN(tx[1], tx[2]))), (int) floorf(MIN(ty[0], MIN(ty[1], ty[2]))), (int) ceilf(MAX(tx[0], MAX(tx[1], tx[2]))) + 1, (int) ceilf(MAX(ty[0], MAX(ty[1], ty[2]))) + 1), r);
        for (int y = z.t; y < z.b; y++)
          for (int x = z.l; x < z.r; x++) {
            float cx = x + .5f, cy = y + .5f;
            float a = side(tx[1], ty[1], tx[2], ty[2], cx, cy) / area, b = side(tx[2], ty[2], tx[0], ty[0], cx, cy) / area, c = 1 - a - b;
            if (a < -.0005f || b < -.0005f || c < -.0005f) continue;
            uint8_t *m = done + (size_t) (y - r.t) * rw + x - r.l;
            if (*m) continue;
            *m = 1;
            float u = tu[0] * a + tu[1] * b + tu[2] * c, w2 = tv[0] * a + tv[1] * b + tv[2] * c;
            uint32_t s = nearest ? spot(px, w, h, (int) floorf(u), (int) floorf(w2)) : between(px, w, h, u - .5f, w2 - .5f), *q = o + (size_t) y * d->w + x;
            if (s >> 24) *q = s + mul(*q, 255 - (s >> 24));
          }
      }
  free(done);
  return r;
}

/* ---- The size of the sheet ---- */

static int resheet(Doc *d, int w, int h) {
  size_t n = (size_t) w * h * 4;
  uint32_t *c = malloc(n), *a = malloc((size_t) ((w + 1) / 2) * ((h + 1) / 2) * 4), *b = malloc((size_t) ((w + 3) / 4 + 1) * ((h + 3) / 4 + 1) * 4);
  if (!c || !a || !b) {
    free(c);
    free(a);
    free(b);
    return 0;
  }
  free(d->comp);
  free(d->half);
  free(d->quarter);
  d->comp = c;
  d->half = a;
  d->quarter = b;
  free(d->wet);
  free(d->wetc);
  d->wet = 0;
  d->wetc = 0;
  sel_none(d);
  nofrom(d);
  while (d->patches) patch_free(d, d->patches->id);
  d->w = w;
  d->h = h;
  return 1;
}

/* One layer at a time, so that the old ones and the new ones never have to fit together. 0: there was no
   room, and the drawing has to be read again from its file. */
int doc_crop(Doc *d, int x, int y, int w, int h) {
  int ow = d->w, oh = d->h, l = MAX(0, -x), r = MIN(w, ow - x);
  for (int i = 1; i < MAXL; i++) {
    if (!d->layer[i].px) continue;
    uint32_t *put = calloc((size_t) w * h, 4);
    if (!put) return 0;
    for (int j = MAX(0, -y); j < MIN(h, oh - y); j++) if (r > l) memcpy(put + (size_t) j * w + l, d->layer[i].px + (size_t) (j + y) * ow + x + l, (size_t) (r - l) * 4);
    free(d->layer[i].px);
    d->layer[i].px = put;
  }
  return resheet(d, w, h);
}

int doc_scale(Doc *d, int w, int h) {
  int ow = d->w, oh = d->h;
  for (int i = 1; i < MAXL; i++) {
    if (!d->layer[i].px) continue;
    uint32_t *put = malloc((size_t) w * h * 4);
    if (!put) return 0;
    if (w <= ow && h <= oh) shrink_px(d->layer[i].px, ow, oh, put, w, h, w);
    else for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) put[(size_t) y * w + x] = sample(d->layer[i].px, d, (x + .5f) * ow / w - .5f, (y + .5f) * oh / h - .5f);
    free(d->layer[i].px);
    d->layer[i].px = put;
  }
  return resheet(d, w, h);
}
