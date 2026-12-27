/* The layers, how they mix, what the screen shows, and what can be undone. */
#include "inner.h"
#include <pthread.h>
#include <unistd.h>

int brisa_threads = 0;
static uint32_t inverse[256]; /* 255 / a, to take the alpha out of a colour */

/* ---- Working in more than one place at once ---- */

typedef struct {
  void (*f)(void *, int, int);
  void *c;
  int a, b;
} Job;

static void *work(void *p) {
  Job *j = p;
  j->f(j->c, j->a, j->b);
  return 0;
}

void par(int from, int to, int least, void (*f)(void *, int, int), void *c) {
  if (!brisa_threads) {
    long n = sysconf(_SC_NPROCESSORS_CONF);
    brisa_threads = n < 1 ? 1 : n > 4 ? 4 : (int) n;
  }
  int n = brisa_threads, all = to - from;
  if (all <= 0) return;
  if (n > all / (least < 1 ? 1 : least)) n = all / (least < 1 ? 1 : least);
  if (n < 2) {
    f(c, from, to);
    return;
  }
  Job j[4];
  pthread_t t[4];
  int on[4];
  for (int i = 0; i < n; i++) {
    j[i].f = f;
    j[i].c = c;
    j[i].a = from + (int) ((int64_t) all * i / n);
    j[i].b = from + (int) ((int64_t) all * (i + 1) / n);
    on[i] = i > 0 && pthread_create(&t[i], 0, work, &j[i]) == 0;
  }
  for (int i = 0; i < n; i++) if (!on[i]) work(&j[i]);
  for (int i = 1; i < n; i++) if (on[i]) pthread_join(t[i], 0);
}

/* ---- Boxes ---- */

Box box(int l, int t, int r, int b) {
  Box x = {l, t, r, b};
  return x;
}

int empty(Box b) {
  return b.r <= b.l || b.b <= b.t;
}

Box join(Box a, Box b) {
  if (empty(a)) return b;
  if (empty(b)) return a;
  return box(MIN(a.l, b.l), MIN(a.t, b.t), MAX(a.r, b.r), MAX(a.b, b.b));
}

Box meet(Box a, Box b) {
  return box(MAX(a.l, b.l), MAX(a.t, b.t), MIN(a.r, b.r), MIN(a.b, b.b));
}

Box all_of(const Doc *d) {
  return box(0, 0, d->w, d->h);
}

/* ---- The drawing ---- */

Doc *doc_new(int w, int h) {
  if (!inverse[255]) for (int a = 1; a < 256; a++) inverse[a] = ((255u << 16) + a / 2) / a;
  Doc *d = calloc(1, sizeof(Doc));
  if (!d) return 0;
  d->w = w;
  d->h = h;
  d->paper = 0xffffffff;
  d->unit = 1;
  d->mirror.n = 6;
  d->comp = malloc((size_t) w * h * 4);
  d->half = malloc((size_t) ((w + 1) / 2) * ((h + 1) / 2) * 4);
  d->quarter = malloc((size_t) ((w + 3) / 4 + 1) * ((h + 3) / 4 + 1) * 4);
  if (!d->comp || !d->half || !d->quarter) {
    doc_free(d);
    return 0;
  }
  return d;
}

void doc_free(Doc *d) {
  if (!d) return;
  for (int i = 0; i < MAXL; i++) free(d->layer[i].px);
  while (d->patches) patch_free(d, d->patches->id);
  if (d->patch) {
    d->patches = d->patch;
    patch_free(d, d->patch->id);
  }
  free(d->comp);
  free(d->half);
  free(d->quarter);
  free(d->sel);
  free(d->wet);
  free(d->wetc);
  if (d->fromown) free(d->from);
  free(d->pts);
  free(d->carry);
  free(d->orig);
  free(d->push);
  free(d);
}

int layer_new(Doc *d) {
  for (int i = 1; i < MAXL; i++)
    if (!d->layer[i].px) {
      d->layer[i].px = calloc((size_t) d->w * d->h, 4);
      return d->layer[i].px ? i : 0;
    }
  return 0;
}

int layer_copy(Doc *d, int from) {
  int i = layer_new(d);
  if (i) memcpy(d->layer[i].px, d->layer[from].px, (size_t) d->w * d->h * 4);
  return i;
}

void layer_free(Doc *d, int id) {
  free(d->layer[id].px);
  d->layer[id].px = 0;
}

void layer_clear(Doc *d, int id, uint32_t color) {
  uint32_t *p = d->layer[id].px;
  if (!color) memset(p, 0, (size_t) d->w * d->h * 4);
  else for (size_t i = 0, n = (size_t) d->w * d->h; i < n; i++) p[i] = color;
}

long doc_bytes(Doc *d) {
  long one = (long) d->w * d->h * 4, sum = one + one / 4 + one / 16;
  for (int i = 0; i < MAXL; i++) if (d->layer[i].px) sum += one;
  for (Patch *p = d->patches; p; p = p->next) sum += p->bytes;
  if (d->wet) sum += one / 2;
  if (d->wetc) sum += one;
  if (d->orig) sum += one;
  if (d->from && d->fromown) sum += one;
  if (d->sel) sum += one / 4;
  return sum;
}

void doc_flip(Doc *d, int id, int across) {
  uint32_t *p = d->layer[id].px;
  int w = d->w, h = d->h;
  if (across)
    for (int y = 0; y < h; y++)
      for (int a = y * w, b = a + w - 1; a < b; a++, b--) {
        uint32_t t = p[a];
        p[a] = p[b];
        p[b] = t;
      }
  else
    for (int y = 0; y < h / 2; y++)
      for (int x = 0, a = y * w, b = (h - 1 - y) * w; x < w; x++) {
        uint32_t t = p[a + x];
        p[a + x] = p[b + x];
        p[b + x] = t;
      }
}

/* Where there is something, at least this opaque. */
Box layer_bounds(Doc *d, int id, int alpha) {
  uint32_t *p = d->layer[id].px, least = (uint32_t) alpha << 24;
  int w = d->w, l = w, r = 0, t = -1, b = 0;
  for (int y = 0; y < d->h; y++) {
    uint32_t *q = p + (size_t) y * w;
    int x = 0, z = w;
    while (x < w && q[x] < least) x++;
    if (x == w) continue;
    while (q[z - 1] < least) z--;
    if (t < 0) t = y;
    b = y + 1;
    if (x < l) l = x;
    if (z > r) r = z;
  }
  return t < 0 ? box(0, 0, 0, 0) : box(l, t, r, b);
}

/* ---- Mixing ---- */

static int soft(int b, int s) {
  /* The usual formula, in 0..255. */
  float cb = b / 255.f, cs = s / 255.f, r;
  if (cs <= .5f) r = cb - (1 - 2 * cs) * cb * (1 - cb);
  else {
    float g = cb <= .25f ? ((16 * cb - 12) * cb + 4) * cb : sqrtf(cb);
    r = cb + (2 * cs - 1) * (g - cb);
  }
  return (int) (r * 255 + .5f);
}

static uint8_t *softs; /* 64 KB, made the first time */

static int one(int mode, int b, int s) {
  int v;
  switch (mode) {
    case M_MULTIPLY: return d255(b * s);
    case M_DARKEN: return MIN(b, s);
    case M_BURN: return b == 255 ? 255 : s == 0 ? 0 : 255 - MIN(255, (255 - b) * 255 / s);
    case M_LBURN: return MAX(0, b + s - 255);
    case M_LIGHTEN: return MAX(b, s);
    case M_SCREEN: return b + s - d255(b * s);
    case M_DODGE: return b == 0 ? 0 : s == 255 ? 255 : MIN(255, b * 255 / (255 - s));
    case M_ADD: return MIN(255, b + s);
    case M_OVERLAY: return b < 128 ? d255(2 * b * s) : 255 - d255(2 * (255 - b) * (255 - s));
    case M_HARD: return s < 128 ? d255(2 * b * s) : 255 - d255(2 * (255 - b) * (255 - s));
    case M_SOFT: return softs[b << 8 | s];
    case M_VIVID:
      if (s < 128) return s == 0 ? (b == 255 ? 255 : 0) : 255 - MIN(255, (255 - b) * 255 / (2 * s));
      return s == 255 ? (b == 0 ? 0 : 255) : MIN(255, b * 255 / (2 * (255 - s)));
    case M_LINEAR: v = b + 2 * s - 255; return CLAMP(v, 0, 255);
    case M_PIN: return s < 128 ? MIN(b, 2 * s) : MAX(b, 2 * s - 255);
    case M_MIX: return b + s >= 255 ? 255 : 0;
    case M_DIFFERENCE: return b > s ? b - s : s - b;
    case M_EXCLUSION: return b + s - 2 * d255(b * s);
    case M_SUBTRACT: return MAX(0, b - s);
    case M_DIVIDE: return s == 0 ? (b == 0 ? 0 : 255) : MIN(255, b * 255 / s);
  }
  return s;
}

static int lum(const int *c) {
  return (c[0] * 77 + c[1] * 151 + c[2] * 28) >> 8;
}

static int span(const int *c) {
  return MAX(c[0], MAX(c[1], c[2])) - MIN(c[0], MIN(c[1], c[2]));
}

static void set_lum(int *c, int l) {
  int k = l - lum(c);
  for (int i = 0; i < 3; i++) c[i] += k;
  int n = MIN(c[0], MIN(c[1], c[2])), x = MAX(c[0], MAX(c[1], c[2]));
  l = lum(c);
  if (n < 0) for (int i = 0; i < 3; i++) c[i] = l + (c[i] - l) * l / MAX(1, l - n);
  if (x > 255) for (int i = 0; i < 3; i++) c[i] = l + (c[i] - l) * (255 - l) / MAX(1, x - l);
  for (int i = 0; i < 3; i++) c[i] = CLAMP(c[i], 0, 255);
}

static void set_sat(int *c, int s) {
  int n = MIN(c[0], MIN(c[1], c[2])), x = MAX(c[0], MAX(c[1], c[2]));
  for (int i = 0; i < 3; i++) c[i] = x > n ? (c[i] - n) * s / (x - n) : 0;
}

/* Hue, saturation, colour and luminosity look at the three together. */
static void three(int mode, const int *b, const int *s, int *o) {
  int l;
  switch (mode) {
    case M_DARKER:
    case M_LIGHTER:
      l = (lum(s) < lum(b)) == (mode == M_DARKER);
      for (int i = 0; i < 3; i++) o[i] = l ? s[i] : b[i];
      return;
    case M_HUE:
      memcpy(o, s, 12);
      set_sat(o, span(b));
      set_lum(o, lum(b));
      return;
    case M_SATURATION:
      memcpy(o, b, 12);
      set_sat(o, span(s));
      set_lum(o, lum(b));
      return;
    case M_COLOR:
      memcpy(o, s, 12);
      set_lum(o, lum(b));
      return;
    default:
      memcpy(o, b, 12);
      set_lum(o, lum(s));
  }
}

/* inside: what is below keeps its shape; only its colour changes. */
static void mix(uint32_t *dst, const uint32_t *src, int n, int opacity, int mode, int inside) {
  if (opacity <= 0) return;
  if (mode == M_NORMAL && !inside) {
    if (opacity == 255)
      for (int i = 0; i < n; i++) {
        uint32_t s = src[i];
        dst[i] = s + mul(dst[i], 255 - (s >> 24));
      }
    else
      for (int i = 0; i < n; i++) {
        uint32_t s = mul(src[i], opacity);
        dst[i] = s + mul(dst[i], 255 - (s >> 24));
      }
    return;
  }
  if (mode == M_NORMAL) {
    for (int i = 0; i < n; i++) {
      uint32_t s = mul(src[i], opacity), a = dst[i] >> 24;
      dst[i] = (mul(s, a) & 0xffffff) + (mul(dst[i], 255 - (s >> 24)) & 0xffffff);
      dst[i] |= a << 24;
    }
    return;
  }
  if (mode == M_SOFT && !softs) {
    uint8_t *t = malloc(65536);
    if (!t) return;
    for (int b = 0; b < 256; b++) for (int s = 0; s < 256; s++) t[b << 8 | s] = (uint8_t) soft(b, s);
    softs = t;
  }
  int whole = mode == M_DARKER || mode == M_LIGHTER || mode >= M_HUE;
  for (int i = 0; i < n; i++) {
    uint32_t s = src[i];
    if (!(s >> 24)) continue;
    if (opacity != 255) s = mul(s, opacity);
    uint32_t d = dst[i];
    int sa = s >> 24, da = d >> 24;
    if (!sa) continue;
    if (!da) {
      if (!inside) dst[i] = s;
      continue;
    }
    int cs[3], cb[3], o[3], both = d255(sa * da), alpha = inside ? da : sa + da - both;
    for (int c = 0; c < 3; c++) {
      int v = s >> (8 * c) & 255, u = d >> (8 * c) & 255;
      cs[c] = sa == 255 ? v : MIN(255, (int) ((v * inverse[sa] + 32768) >> 16));
      cb[c] = da == 255 ? u : MIN(255, (int) ((u * inverse[da] + 32768) >> 16));
    }
    if (whole) three(mode, cb, cs, o);
    else for (int c = 0; c < 3; c++) o[c] = one(mode, cb[c], cs[c]);
    uint32_t r = (uint32_t) alpha << 24;
    for (int c = 0; c < 3; c++) {
      int v = s >> (8 * c) & 255, u = d >> (8 * c) & 255;
      int k = d255(u * (255 - sa)) + d255(both * o[c]) + (inside ? 0 : d255(v * (255 - da)));
      r |= (uint32_t) CLAMP(k, 0, alpha) << (8 * c);
    }
    dst[i] = r;
  }
}

void blend_row(uint32_t *dst, const uint32_t *src, int n, int opacity, int mode) {
  mix(dst, src, n, opacity, mode, 0);
}

void blend_inside(uint32_t *dst, const uint32_t *src, int n, int opacity, int mode) {
  mix(dst, src, n, opacity, mode, 1);
}

/* ---- All the layers together ---- */

static void row_of(Doc *d, int id, int y, int x0, int x1, uint32_t *out) {
  memcpy(out, d->layer[id].px + (size_t) y * d->w + x0, (size_t) (x1 - x0) * 4);
  if (d->live && d->target == id && d->tool != SMUDGE) stroke_row(d, y, x0, x1, out);
}

/* White shows, black hides; where nobody painted, it shows. */
static void masked(Doc *d, int mask, int y, int x0, int x1, uint32_t *row, uint32_t *room) {
  if (mask <= 0 || !d->layer[mask].px) return;
  row_of(d, mask, y, x0, x1, room);
  for (int i = 0; i < x1 - x0; i++) {
    uint32_t m = room[i], g = ((m & 255) * 77 + (m >> 8 & 255) * 151 + (m >> 16 & 255) * 28) >> 8;
    g += 255 - (m >> 24);
    if (g < 255) row[i] = mul(row[i], g);
  }
}

typedef struct {
  Doc *d;
  Box r;
  uint32_t *out, paper;
  int stride, from, to;
} Compose;

static void rows(void *c, int y0, int y1) {
  Compose *k = c;
  Doc *d = k->d;
  int x0 = k->r.l, x1 = k->r.r, n = x1 - x0;
  uint32_t *room = malloc((size_t) n * 12);
  if (!room) return;
  uint32_t *row = room, *base = room + n, *m = base + n;
  for (int y = y0; y < y1; y++) {
    uint32_t *acc = k->out + (size_t) (y - k->r.t) * k->stride;
    if (k->paper) for (int i = 0; i < n; i++) acc[i] = k->paper;
    else memset(acc, 0, (size_t) n * 4);
    for (int i = k->from; i < k->to; i++) {
      Show *s = &d->show[i];
      int last = i;
      /* The ones clipped to this one come along with it. */
      while (last + 1 < k->to && d->show[last + 1].flags & CLIP) last++;
      if (!(s->flags & ON) || s->flags & CLIP && i == k->from && k->from > 0) {
        i = last;
        continue;
      }
      if (last == i) {
        if (!s->mask && s->opacity && !(d->live && d->target == s->id)) {
          mix(acc, d->layer[s->id].px + (size_t) y * d->w + x0, n, s->opacity, s->mode, 0);
          continue;
        }
        row_of(d, s->id, y, x0, x1, row);
        masked(d, s->mask, y, x0, x1, row, m);
        mix(acc, row, n, s->opacity, s->mode, 0);
        continue;
      }
      row_of(d, s->id, y, x0, x1, base);
      masked(d, s->mask, y, x0, x1, base, m);
      for (int j = i + 1; j <= last; j++) {
        Show *q = &d->show[j];
        if (!(q->flags & ON)) continue;
        row_of(d, q->id, y, x0, x1, row);
        masked(d, q->mask, y, x0, x1, row, m);
        mix(base, row, n, q->opacity, q->mode, 1);
      }
      mix(acc, base, n, s->opacity, s->mode, 0);
      i = last;
    }
  }
  free(room);
}

void compose_to(Doc *d, Box r, uint32_t *out, int stride, uint32_t paper, int from, int to) {
  r = meet(r, all_of(d));
  if (empty(r)) return;
  Compose k = {d, r, out, paper, stride, from, to};
  par(r.t, r.b, 40, rows, &k);
}

static void halve(const uint32_t *in, int w, int h, uint32_t *out, int ow, Box r) {
  /* r: in the small one. */
  for (int y = r.t; y < r.b; y++) {
    const uint32_t *a = in + (size_t) (2 * y) * w, *b = 2 * y + 1 < h ? a + w : a;
    uint32_t *o = out + (size_t) y * ow;
    for (int x = r.l; x < r.r; x++) {
      int k = 2 * x, q = k + 1 < w ? k + 1 : k;
      uint32_t p0 = a[k], p1 = a[q], p2 = b[k], p3 = b[q];
      uint32_t rb = (p0 & 0xff00ff) + (p1 & 0xff00ff) + (p2 & 0xff00ff) + (p3 & 0xff00ff) + 0x20002;
      uint32_t ga = (p0 >> 8 & 0xff00ff) + (p1 >> 8 & 0xff00ff) + (p2 >> 8 & 0xff00ff) + (p3 >> 8 & 0xff00ff) + 0x20002;
      o[x] = (rb >> 2 & 0xff00ff) | (ga >> 2 & 0xff00ff) << 8;
    }
  }
}

void compose(Doc *d, Box r) {
  r = meet(r, all_of(d));
  if (empty(r)) return;
  compose_to(d, r, d->comp + (size_t) r.t * d->w + r.l, d->w, d->paper, 0, d->shows);
  int hw = (d->w + 1) / 2, hh = (d->h + 1) / 2, qw = (hw + 1) / 2;
  Box a = box(r.l / 2, r.t / 2, (r.r + 1) / 2, (r.b + 1) / 2);
  halve(d->comp, d->w, d->h, d->half, hw, a);
  halve(d->half, hw, hh, d->quarter, qw, box(a.l / 2, a.t / 2, (a.r + 1) / 2, (a.b + 1) / 2));
}

typedef struct {
  Doc *d;
  int hw;
} Quick;

static void quickly(void *c, int y0, int y1) {
  Quick *k = c;
  Doc *d = k->d;
  int n = k->hw, w = d->w;
  uint32_t *room = malloc((size_t) n * 12);
  if (!room) return;
  uint32_t *row = room, *base = room + n, *m = base + n;
  for (int y = y0; y < y1; y++) {
    uint32_t *acc = d->half + (size_t) y * n;
    size_t from = (size_t) (2 * y) * w;
    for (int i = 0; i < n; i++) acc[i] = d->paper;
    for (int i = 0; i < d->shows; i++) {
      Show *s = &d->show[i];
      int last = i;
      while (last + 1 < d->shows && d->show[last + 1].flags & CLIP) last++;
      if (!(s->flags & ON)) {
        i = last;
        continue;
      }
      for (int j = i; j <= last; j++) {
        Show *q = &d->show[j];
        if (j > i && !(q->flags & ON)) continue;
        uint32_t *o = j == i ? base : row;
        const uint32_t *p = d->layer[q->id].px + from, *g = q->mask > 0 && d->layer[q->mask].px ? d->layer[q->mask].px + from : 0;
        for (int x = 0; x < n; x++) o[x] = p[2 * x];
        if (g) for (int x = 0; x < n; x++) {
          uint32_t z = g[2 * x], a = ((z & 255) * 77 + (z >> 8 & 255) * 151 + (z >> 16 & 255) * 28) >> 8;
          a += 255 - (z >> 24);
          if (a < 255) o[x] = mul(o[x], a);
        }
        if (j > i) mix(base, row, n, q->opacity, q->mode, 1);
      }
      mix(acc, base, n, s->opacity, s->mode, 0);
      i = last;
    }
  }
  (void) m;
  free(room);
}

/* Everything at half size: enough to follow a finger on a slider. compose() has to come after. */
void compose_quick(Doc *d) {
  int hw = (d->w + 1) / 2, hh = (d->h + 1) / 2;
  Quick k = {d, hw};
  par(0, d->h / 2, 40, quickly, &k);
  halve(d->half, hw, hh, d->quarter, (hw + 1) / 2, box(0, 0, (hw + 1) / 2, (hh + 1) / 2));
}

/* ---- On the screen ---- */

#define TABLE 0xff231a12u /* around the sheet: #121a23 */

static inline uint32_t lerp(uint32_t a, uint32_t b, uint32_t f) { /* f: 0..256 */
  uint32_t rb = (a & 0xff00ff) * (256 - f) + (b & 0xff00ff) * f, ga = (a >> 8 & 0xff00ff) * (256 - f) + (b >> 8 & 0xff00ff) * f;
  return (rb >> 8 & 0xff00ff) | (ga & 0xff00ff00);
}

typedef struct {
  Doc *d;
  uint32_t *out;
  int stride;
  Box s;
  const float *inv;
  const uint32_t *px;
  int w, h, shift, near;
} View;

/* From which step to which a value that goes from v by k stays within 0 and top. */
static void reach(int64_t v, int64_t k, int64_t top, int *from, int *to) {
  if (k == 0) {
    if (v < 0 || v >= top) *to = *from;
    return;
  }
  int64_t a, b;
  if (k > 0) {
    a = v >= 0 ? 0 : (-v + k - 1) / k;
    b = v >= top ? 0 : (top - v + k - 1) / k;
  } else {
    a = v < top ? 0 : (v - top) / -k + 1;
    b = v < 0 ? 0 : v / -k + 1;
  }
  if (a > *from) *from = (int) MIN(a, *to);
  if (b < *to) *to = (int) MAX(b, *from);
}

static void seen(void *c, int y0, int y1) {
  View *v = c;
  Doc *d = v->d;
  const uint32_t *px = v->px;
  const float *inv = v->inv;
  int w = v->w, h = v->h, shift = v->shift, n = v->s.r - v->s.l, clear = d->paper >> 24 != 255;
  float k = 65536.f / (1 << shift);
  int stepx = (int) lrintf(inv[0] * k), stepy = (int) lrintf(inv[3] * k);
  for (int y = y0; y < y1; y++) {
    uint32_t *o = v->out + (size_t) (y - v->s.t) * v->stride;
    int64_t sx = (int64_t) ((inv[0] * (v->s.l + .5f) + inv[1] * (y + .5f) + inv[2]) * k), sy = (int64_t) ((inv[3] * (v->s.l + .5f) + inv[4] * (y + .5f) + inv[5]) * k);
    int from = 0, to = n;
    reach(sx, stepx, ((int64_t) d->w << 16) >> shift, &from, &to);
    reach(sy, stepy, ((int64_t) d->h << 16) >> shift, &from, &to);
    for (int x = 0; x < from; x++) o[x] = TABLE;
    for (int x = to; x < n; x++) o[x] = TABLE;
    if (from >= to) continue;
    int fx = (int) (sx + (int64_t) from * stepx), fy = (int) (sy + (int64_t) from * stepy);
    if (v->near) for (int x = from; x < to; x++, fx += stepx, fy += stepy) o[x] = px[(size_t) MIN(fy >> 16, h - 1) * w + MIN(fx >> 16, w - 1)];
    else
      for (int x = from; x < to; x++, fx += stepx, fy += stepy) {
        int ux = fx - 32768, uy = fy - 32768;
        if (ux < 0) ux = 0;
        if (uy < 0) uy = 0;
        int ix = ux >> 16, iy = uy >> 16, right = ix < w - 1, down = iy < h - 1 ? w : 0;
        if (ix > w - 1) ix = w - 1;
        if (iy > h - 1) iy = h - 1;
        const uint32_t *a = px + (size_t) iy * w + ix, *b = a + down;
        uint32_t p = a[0], q = a[right], r = b[0], s = b[right];
        if (p != q || p != r || p != s) {
          uint32_t gx = ux >> 8 & 255;
          p = lerp(lerp(p, q, gx), lerp(r, s, gx), uy >> 8 & 255);
        }
        o[x] = p;
      }
    if (clear)
      for (int x = from; x < to; x++) {
        uint32_t p = o[x];
        if (p >> 24 == 255) continue;
        uint32_t under = ((x + v->s.l) >> 3 ^ y >> 3) & 1 ? 0xffd6cdc6 : 0xfffaf6f4;
        o[x] = p + mul(under, 255 - (p >> 24));
      }
    if (d->sel) {
      fx = (int) (sx + (int64_t) from * stepx);
      fy = (int) (sy + (int64_t) from * stepy);
      for (int x = from; x < to; x++, fx += stepx, fy += stepy) {
        int m = d->sel[(size_t) MIN(fy >> 16 << shift, d->h - 1) * d->w + MIN(fx >> 16 << shift, d->w - 1)];
        if (m >= 128) continue;
        int line = ((x + v->s.l + y + d->stripes) & 15) < 4;
        o[x] = lerp(o[x], line ? 0xff5a4a3c : 0xff6e6258, line ? 150 : 60);
      }
    }
  }
}

/* The part of the screen s, seen by inv: from the screen to the drawing. */
void view(Doc *d, uint32_t *out, int stride, Box s, const float *inv, float zoom) {
  View v = {d, out, stride, s, inv, d->comp, d->w, d->h, 0, zoom >= 3.5f};
  if (zoom < .6f) {
    v.px = d->half;
    v.w = (d->w + 1) / 2;
    v.h = (d->h + 1) / 2;
    v.shift = 1;
  }
  if (zoom < .3f) {
    v.px = d->quarter;
    v.w = (v.w + 1) / 2;
    v.h = (v.h + 1) / 2;
    v.shift = 2;
  }
  par(s.t, s.b, 48, seen, &v);
}

void shrink_px(const uint32_t *px, int sw, int sh, uint32_t *out, int w, int h, int stride) {
  for (int y = 0; y < h; y++) {
    int y0 = (int) ((int64_t) y * sh / h), y1 = MAX(y0 + 1, (int) ((int64_t) (y + 1) * sh / h));
    int sy = MAX(1, (y1 - y0) / 4);
    for (int x = 0; x < w; x++) {
      int x0 = (int) ((int64_t) x * sw / w), x1 = MAX(x0 + 1, (int) ((int64_t) (x + 1) * sw / w)), sx = MAX(1, (x1 - x0) / 4);
      uint32_t r = 0, g = 0, b = 0, a = 0, n = 0;
      for (int j = y0; j < y1 && j < sh; j += sy)
        for (int i = x0; i < x1 && i < sw; i += sx) {
          uint32_t p = px[(size_t) j * sw + i];
          r += p & 255;
          g += p >> 8 & 255;
          b += p >> 16 & 255;
          a += p >> 24;
          n++;
        }
      if (!n) n = 1;
      out[(size_t) y * stride + x] = r / n | g / n << 8 | b / n << 16 | a / n << 24;
    }
  }
}

void shrink(Doc *d, uint32_t *out, int w, int h, int stride) {
  if (w * 2 <= d->w) shrink_px(d->half, (d->w + 1) / 2, (d->h + 1) / 2, out, w, h, stride);
  else shrink_px(d->comp, d->w, d->h, out, w, h, stride);
}

/* ---- What can be undone: only the squares that were touched, and the plain ones cost nothing ---- */

static int across(Doc *d) {
  return (d->w + TILE - 1) / TILE;
}

static int downs(Doc *d) {
  return (d->h + TILE - 1) / TILE;
}

void patch_begin(Doc *d, int layer) {
  if (d->patch) patch_end(d);
  Patch *p = calloc(1, sizeof(Patch));
  if (!p) return;
  int n = across(d) * downs(d);
  p->layer = layer;
  p->tile = calloc((size_t) n, sizeof(uint32_t *));
  p->flat = calloc((size_t) n, 4);
  p->kind = calloc((size_t) n, 1);
  p->id = ++d->patchid;
  p->bytes = n * 9 + 96;
  if (!p->tile || !p->flat || !p->kind) {
    free(p->tile);
    free(p->flat);
    free(p->kind);
    free(p);
    return;
  }
  d->patch = p;
}

/* Keeps square i as it is now. */
static void save(Doc *d, Patch *p, int i) {
  int c = across(d), x = i % c * TILE, y = i / c * TILE, w = MIN(TILE, d->w - x), h = MIN(TILE, d->h - y), same = 1;
  const uint32_t *px = d->layer[p->layer].px + (size_t) y * d->w + x;
  uint32_t v = px[0];
  for (int j = 0; j < h && same; j++) for (int k = 0; k < w; k++) if (px[(size_t) j * d->w + k] != v) {
    same = 0;
    break;
  }
  if (p->tile[i] && same) {
    free(p->tile[i]);
    p->tile[i] = 0;
    p->bytes -= TILE * TILE * 4;
  }
  if (same) {
    p->flat[i] = v;
    p->kind[i] = 2;
    return;
  }
  if (!p->tile[i]) {
    p->tile[i] = malloc(TILE * TILE * 4);
    if (!p->tile[i]) return;
    p->bytes += TILE * TILE * 4;
  }
  for (int j = 0; j < h; j++) memcpy(p->tile[i] + j * TILE, px + (size_t) j * d->w, (size_t) w * 4);
  p->kind[i] = 1;
}

void patch_touch(Doc *d, Box r) {
  Patch *p = d->patch;
  r = meet(r, all_of(d));
  if (!p || empty(r)) return;
  int c = across(d);
  for (int y = r.t / TILE; y <= (r.b - 1) / TILE; y++)
    for (int x = r.l / TILE; x <= (r.r - 1) / TILE; x++) if (!p->kind[y * c + x]) save(d, p, y * c + x);
  p->all = join(p->all, r);
}

int patch_end(Doc *d) {
  Patch *p = d->patch;
  d->patch = 0;
  if (!p) return 0;
  p->next = d->patches;
  d->patches = p;
  if (empty(p->all)) {
    patch_free(d, p->id);
    return 0;
  }
  return p->id;
}

static Patch *find(Doc *d, int id) {
  for (Patch *p = d->patches; p; p = p->next) if (p->id == id) return p;
  return 0;
}

int patch_bytes(Doc *d, int id) {
  Patch *p = find(d, id);
  return p ? p->bytes : 0;
}

Box patch_swap(Doc *d, int id) {
  Patch *p = find(d, id);
  Box none = {0, 0, 0, 0};
  if (!p || !d->layer[p->layer].px) return none;
  int c = across(d), n = c * downs(d);
  uint32_t *old = malloc(TILE * TILE * 4);
  if (!old) return none;
  for (int i = 0; i < n; i++) {
    if (!p->kind[i]) continue;
    int x = i % c * TILE, y = i / c * TILE, w = MIN(TILE, d->w - x), h = MIN(TILE, d->h - y), full = p->kind[i] == 1;
    uint32_t flat = p->flat[i], *px = d->layer[p->layer].px + (size_t) y * d->w + x;
    if (full) memcpy(old, p->tile[i], TILE * TILE * 4);
    save(d, p, i);
    for (int j = 0; j < h; j++) {
      uint32_t *q = px + (size_t) j * d->w;
      if (full) memcpy(q, old + j * TILE, (size_t) w * 4);
      else for (int k = 0; k < w; k++) q[k] = flat;
    }
  }
  free(old);
  return p->all;
}

void patch_free(Doc *d, int id) {
  int n = across(d) * downs(d);
  for (Patch **q = &d->patches; *q; q = &(*q)->next) {
    Patch *p = *q;
    if (p->id != id) continue;
    *q = p->next;
    if (d->patch == p) d->patch = 0;
    for (int i = 0; i < n; i++) free(p->tile[i]);
    free(p->tile);
    free(p->flat);
    free(p->kind);
    free(p);
    return;
  }
}
