#include "plate.h"
#include <math.h>
#include <setjmp.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "jpeg/jpeglib.h"
#include "jpeg/jerror.h"
#ifdef __ARM_NEON__
#include <arm_neon.h>
#endif

/* ---- Out of the file ---- */

typedef struct {
  struct jpeg_error_mgr m;
  jmp_buf out;
  int cut;
} Trouble;

static void fail(j_common_ptr c) { longjmp(((Trouble *) c->err)->out, 1); }
static void quiet(j_common_ptr c) { (void) c; }
static void note(j_common_ptr c, int level) {
  /* The file ends before the picture does: what is missing would be grey. */
  if (level < 0 && (c->err->msg_code == JWRN_JPEG_EOF || c->err->msg_code == JWRN_HIT_MARKER)) ((Trouble *) c->err)->cut = 1;
}

/* How many lines come out of it at a time. */
#define LINES 8

typedef struct {
  struct jpeg_progress_mgr m;
  int (*stop)(void *);
  void *what;
} Watch;

static void heed(j_common_ptr c) {
  Watch *w = (Watch *) c->progress;
  if (w->stop(w->what)) longjmp(((Trouble *) c->err)->out, 1);
}

Page *page_new(int w, int h) {
  Page *p = calloc(1, sizeof *p);
  if (!p) return NULL;
  p->w = p->pw = w;
  p->h = p->ph = h;
  p->px = malloc((size_t) w * h * 2);
  if (!p->px) {
    free(p);
    return NULL;
  }
  return p;
}

void page_free(Page *p) {
  if (!p) return;
  free(p->px);
  free(p->half);
  free(p);
}

/* The three colours of a point apart from each other, with room between them: G in the upper half, R and B in the lower. */
#define APART(p) (((uint32_t) (p) | (uint32_t) (p) << 16) & 0x07e0f81fu)

/* Two lines into one of half the size. What does not fit in 5 or 6 bits is not lost: it goes to one or other of the points beside. */
static void halve(const uint16_t *a, const uint16_t *b, uint16_t *o, int w, int y) {
  /* 0 2 / 3 1, in the three colours at once. */
  static const uint32_t more[2][2] = {{0, 0x00401002u}, {0x00601803u, 0x00200801u}};
  const uint32_t *m = more[y & 1];
  for (int x = 0; x < w; x++, a += 2, b += 2) {
    uint32_t v = APART(a[0]) + APART(a[1]) + APART(b[0]) + APART(b[1]) + m[x & 1];
    v = v >> 2 & 0x07e0f81fu;
    o[x] = (uint16_t) (v | v >> 16);
  }
}

void page_halve(Page *p) {
  int w = p->pw / 2, h = p->ph / 2;
  if (w < 1 || h < 1 || p->half || !(p->half = malloc((size_t) w * h * 2))) return;
  for (int y = 0; y < h; y++) halve(p->px + (size_t) (2 * y) * p->pw, p->px + (size_t) (2 * y + 1) * p->pw, p->half + (size_t) y * w, w, y);
}

/* A line of points of 8 bits each, in fours, into one of 5 6 5. What does not fit is told by how many of the points beside it are one step
   lighter: so a sky does not turn into stairs. */
static void pack(const uint8_t *in, uint16_t *o, int w, int y) {
  static const uint8_t bayer[4][8] = {{0, 4, 1, 5, 0, 4, 1, 5}, {6, 2, 7, 3, 6, 2, 7, 3}, {1, 5, 0, 4, 1, 5, 0, 4}, {7, 3, 6, 2, 7, 3, 6, 2}};
  const uint8_t *d = bayer[y & 3];
  int x = 0;
#ifdef __ARM_NEON__
  uint8x8_t m = vld1_u8(d), n = vshr_n_u8(m, 1);
  for (; x + 8 <= w; x += 8, in += 32, o += 8) {
    uint8x8x4_t c = vld4_u8(in);
    uint8x8_t r = vadd_u8(vsub_u8(c.val[0], vshr_n_u8(c.val[0], 5)), m), g = vadd_u8(vsub_u8(c.val[1], vshr_n_u8(c.val[1], 6)), n), b = vadd_u8(vsub_u8(c.val[2], vshr_n_u8(c.val[2], 5)), m);
    vst1q_u16(o, vsriq_n_u16(vsriq_n_u16(vshll_n_u8(r, 8), vshll_n_u8(g, 8), 5), vshll_n_u8(b, 8), 11));
  }
#endif
  for (; x + 8 <= w; x += 8, in += 32, o += 8)
    for (int i = 0; i < 8; i++) {
      unsigned r = in[i * 4], g = in[i * 4 + 1], b = in[i * 4 + 2];
      r = (r - (r >> 5) + d[i]) >> 3;
      g = (g - (g >> 6) + (d[i] >> 1)) >> 2;
      b = (b - (b >> 5) + d[i]) >> 3;
      o[i] = (uint16_t) (r << 11 | g << 5 | b);
    }
  for (int i = 0; x < w; x++, i++) {
    unsigned r = in[i * 4], g = in[i * 4 + 1], b = in[i * 4 + 2];
    o[i] = (uint16_t) ((r - (r >> 5) + d[i]) >> 3 << 11 | (g - (g >> 6) + (d[i] >> 1)) >> 2 << 5 | (b - (b >> 5) + d[i]) >> 3);
  }
}

void page_line(Page *p, int y, const uint8_t *fours) { pack(fours, p->px + (size_t) y * p->pw, p->pw, y); }

int page_size(const uint8_t *data, size_t n, int *w, int *h) {
  struct jpeg_decompress_struct c;
  Trouble t;
  if (n < 4 || data[0] != 0xff || data[1] != 0xd8) return 0;
  c.err = jpeg_std_error(&t.m);
  t.m.error_exit = fail;
  t.m.output_message = quiet;
  t.m.emit_message = note;
  if (setjmp(t.out)) {
    jpeg_destroy_decompress(&c);
    return 0;
  }
  jpeg_create_decompress(&c);
  jpeg_mem_src(&c, data, (unsigned long) n);
  jpeg_read_header(&c, TRUE);
  *w = (int) c.image_width;
  *h = (int) c.image_height;
  jpeg_destroy_decompress(&c);
  return 1;
}

Page *page_jpeg(const uint8_t *data, size_t n, int most, int wide, int half, int (*stop)(void *), void *what) {
  struct jpeg_decompress_struct c;
  Trouble t;
  Page *volatile p = NULL;
  uint8_t *volatile lines = NULL;
  if (n < 4 || data[0] != 0xff || data[1] != 0xd8) return NULL;
  memset(&c, 0, sizeof c);
  t.cut = 0;
  c.err = jpeg_std_error(&t.m);
  t.m.error_exit = fail;
  t.m.output_message = quiet;
  t.m.emit_message = note;
  if (setjmp(t.out)) {
    jpeg_destroy_decompress(&c);
    free(lines);
    page_free(p);
    return NULL;
  }
  jpeg_create_decompress(&c);
  jpeg_mem_src(&c, data, (unsigned long) n);
  jpeg_read_header(&c, TRUE);
  if ((int64_t) c.image_width * c.image_height > 200000000) longjmp(t.out, 1);
  /* The colours of print come as they are, and are put on the screen by hand. */
  int ink = c.jpeg_color_space == JCS_CMYK || c.jpeg_color_space == JCS_YCCK;
  c.out_color_space = ink ? JCS_CMYK : JCS_EXT_RGBX;
  c.dct_method = JDCT_ISLOW;
  c.scale_denom = c.scale_num = 8;
  /* A half, a fourth and an eighth of it are quick. What is in between is slow, and only for one that would not fit whole. */
  if (wide > 0) while (c.scale_num > 1 && ((int64_t) c.image_width * (c.scale_num / 2) + 7) / 8 >= wide) c.scale_num /= 2;
  for (; ; c.scale_num--) {
    jpeg_calc_output_dimensions(&c);
    if ((int64_t) c.output_width * c.output_height <= most || c.scale_num == 1) break;
  }
  int w = (int) c.output_width, h = (int) c.output_height;
  p = page_new(w, h);
  if (!p) longjmp(t.out, 1);
  p->w = (int) c.image_width;
  p->h = (int) c.image_height;
  int hw = w / 2, hh = h / 2;
  if (half && hw > 0 && hh > 0) p->half = malloc((size_t) hw * hh * 2);
  size_t row = (size_t) w * 4 + 64;
  if (!(lines = malloc(row * LINES))) longjmp(t.out, 1);
  JSAMPROW rows[LINES];
  for (int i = 0; i < LINES; i++) rows[i] = lines + row * (size_t) i;
  /* One with many passes is read whole before the first line comes out: it is there that it may be told to stop. */
  c.progress = NULL;
  Watch watch = {.stop = stop, .what = what};
  watch.m.progress_monitor = heed;
  if (stop) c.progress = &watch.m;
  jpeg_start_decompress(&c);
  int done = 0;
  while (c.output_scanline < c.output_height) {
    int y = (int) c.output_scanline, got = (int) jpeg_read_scanlines(&c, rows, LINES);
    if (!got) longjmp(t.out, 1);
    for (int i = 0; i < got; i++) {
      if (ink) {
        /* Most of the programs write these upside down, and say so with a mark of theirs. */
        uint8_t *q = rows[i];
        int turned = c.saw_Adobe_marker ? 0 : 255;
        for (int x = 0; x < w; x++, q += 4) {
          int k = q[3] ^ turned;
          for (int j = 0; j < 3; j++) q[j] = (uint8_t) ((q[j] ^ turned) * k / 255);
        }
      }
      pack(rows[i], p->px + (size_t) (y + i) * w, w, y + i);
    }
    /* While it is still at hand for the processor. */
    if (p->half) for (; done < hh && 2 * done + 1 < (int) c.output_scanline; done++) halve(p->px + (size_t) (2 * done) * w, p->px + (size_t) (2 * done + 1) * w, p->half + (size_t) done * hw, hw, done);
  }
  jpeg_finish_decompress(&c);
  jpeg_destroy_decompress(&c);
  free(lines);
  return p;
}

/* ---- Onto the screen ---- */

#define TAPS 10

/* For each point of out, from which one of the page it begins, and how much of each one goes into it: 32 in all. */
typedef struct {
  int from, n;
  uint8_t k[TAPS];
} Reach;

static void reach(Reach *r, int many, double at, double step, int top) {
  for (int i = 0; i < many; i++, r++) {
    double w[TAPS], sum = 0;
    int a, b;
    if (step <= 1.0) {
      /* From near: between the two nearest. */
      double u = at + (i + .5) * step - .5, f = floor(u);
      a = (int) f;
      b = a + 1;
      w[0] = 1 - (u - f);
      w[1] = u - f;
    } else {
      double u0 = at + i * step, u1 = u0 + step;
      a = (int) floor(u0);
      b = (int) ceil(u1) - 1;
      if (b - a >= TAPS) b = a + TAPS - 1;
      for (int j = a; j <= b; j++) {
        double l = j > u0 ? j : u0, m = j + 1 < u1 ? j + 1 : u1;
        w[j - a] = m > l ? m - l : 0;
      }
    }
    /* What would come from outside of the page comes from its edge. */
    int lo = a < 0 ? 0 : a > top ? top : a, hi = b < 0 ? 0 : b > top ? top : b;
    double v[TAPS] = {0};
    for (int j = a; j <= b; j++) {
      int q = j < lo ? lo : j > hi ? hi : j;
      v[q - lo] += w[j - a];
      sum += w[j - a];
    }
    r->from = lo;
    r->n = hi - lo + 1;
    int left = 32, big = 0;
    for (int j = 0; j < r->n; j++) {
      int k = (int) (v[j] / sum * 32 + .5);
      r->k[j] = (uint8_t) k;
      left -= k;
      if (v[j] > v[big]) big = j;
    }
    r->k[big] = (uint8_t) (r->k[big] + left);
    while (r->n > 1 && !r->k[r->n - 1]) r->n--;
    while (r->n > 1 && !r->k[0]) {
      r->from++;
      r->n--;
      memmove(r->k, r->k + 1, (size_t) r->n);
    }
  }
}

/* One line of the page, already as wide as out: the three colours apart, each point of it counted 32 times. */
static void across(const uint16_t *in, const Reach *r, int w, uint16_t *o, int room) {
  uint16_t *red = o, *green = o + room, *blue = green + room;
  for (int x = 0; x < w; x++, r++) {
    const uint16_t *q = in + r->from;
    const uint8_t *k = r->k;
    uint32_t v;
    switch (r->n) {
      case 1: v = APART(q[0]) * 32; break;
      case 2: v = APART(q[0]) * k[0] + APART(q[1]) * k[1]; break;
      case 3: v = APART(q[0]) * k[0] + APART(q[1]) * k[1] + APART(q[2]) * k[2]; break;
      default:
        v = 0;
        for (int i = 0; i < r->n; i++) v += APART(q[i]) * k[i];
    }
    blue[x] = v & 0x7ff;
    red[x] = v >> 11 & 0x3ff;
    green[x] = (uint16_t) (v >> 21);
  }
}

/* More of a line into the sum of the ones that go together. */
static void onto(uint16_t *restrict sum, const uint16_t *restrict in, int n, unsigned k, int first) {
  if (first) for (int i = 0; i < n; i++) sum[i] = (uint16_t) (in[i] * k);
  else for (int i = 0; i < n; i++) sum[i] = (uint16_t) (sum[i] + in[i] * k);
}

static const uint8_t STEP[4][8] = {{8, 136, 40, 168, 8, 136, 40, 168}, {200, 72, 232, 104, 200, 72, 232, 104}, {56, 184, 24, 152, 56, 184, 24, 152}, {248, 120, 216, 88, 248, 120, 216, 88}};

/* The three sums into one line of points. */
static void plain(const uint16_t *restrict r, const uint16_t *restrict g, const uint16_t *restrict b, uint16_t *restrict o, int w, const uint8_t *restrict d) {
  int16_t m[8];
  for (int i = 0; i < 8; i++) m[i] = d[i];
  int x = 0;
  for (; x + 8 <= w; x += 8)
    for (int i = 0; i < 8; i++) {
      unsigned p = (unsigned) ((r[x + i] >> 2) + m[i]) >> 8, q = (unsigned) ((g[x + i] >> 3) + (m[i] >> 1)) >> 7, t = (unsigned) ((b[x + i] >> 2) + m[i]) >> 8;
      o[x + i] = (uint16_t) (p << 11 | q << 5 | t);
    }
  for (; x < w; x++) o[x] = (uint16_t) (((r[x] >> 2) + d[x & 7]) >> 8 << 11 | ((g[x] >> 3) + (d[x & 7] >> 1)) >> 7 << 5 | ((b[x] >> 2) + d[x & 7]) >> 8);
}

/* One colour of a line, a little further away from what is around it: what is seen from far loses its edges, and letters are made of them.
   up, in, down: the sums of three lines, with one more point at each end. */
static void edges(const uint16_t *restrict up, const uint16_t *restrict in, const uint16_t *restrict down, int16_t *restrict o, int w, int shift, int most) {
  for (int x = 0; x < w; x++) {
    int16_t c = (int16_t) (in[x + 1] >> shift);
    int16_t around = (int16_t) (4 * c - (int16_t) (up[x + 1] >> shift) - (int16_t) (down[x + 1] >> shift) - (int16_t) (in[x] >> shift) - (int16_t) (in[x + 2] >> shift));
    int16_t v = (int16_t) (c + (around >> 4) + (around >> 5));
    v = v < 0 ? 0 : v;
    o[x] = v > most ? (int16_t) most : v;
  }
}

static void sharp(const int16_t *restrict r, const int16_t *restrict g, const int16_t *restrict b, uint16_t *restrict o, int w, const uint8_t *restrict d) {
  int16_t m[8];
  for (int i = 0; i < 8; i++) m[i] = d[i];
  int x = 0;
  for (; x + 8 <= w; x += 8)
    for (int i = 0; i < 8; i++) {
      unsigned p = (unsigned) (r[x + i] + m[i]) >> 8, q = (unsigned) (g[x + i] + (m[i] >> 1)) >> 7, t = (unsigned) (b[x + i] + m[i]) >> 8;
      o[x + i] = (uint16_t) (p << 11 | q << 5 | t);
    }
  for (; x < w; x++) o[x] = (uint16_t) ((r[x] + d[x & 7]) >> 8 << 11 | (g[x] + (d[x & 7] >> 1)) >> 7 << 5 | (b[x] + d[x & 7]) >> 8);
}

int page_part(const Page *p, uint16_t *out, int stride, int w, int h, double x, double y, double sx, double sy, int keen) {
  const uint16_t *px = p->px;
  int pw = p->pw, ph = p->ph, edge = keen && sx > 1.15 && sy > 1.15;
  if (w <= 0 || h <= 0) return 0;
  if (p->half && sx > 1.85 && sy > 1.85) {
    px = p->half;
    pw /= 2;
    ph /= 2;
    double fx = pw / (double) p->pw, fy = ph / (double) p->ph;
    x *= fx;
    y *= fy;
    sx *= fx;
    sy *= fy;
  }
  /* With one more around it, for the edges. The lines that were made are kept, as long as they may serve the next one. */
  enum { KEEP = TAPS + 1 };
  int cw = w + 2 * edge, ch = h + 2 * edge, room = (cw + 15) & ~7;
  size_t three = (size_t) room * 3;
  uint8_t *all = malloc((size_t) (cw + ch) * sizeof(Reach) + three * 2 * (KEEP + 4) + 16);
  if (!all) return 0;
  Reach *cols = (Reach *) all, *rows = cols + cw;
  uint16_t *lines = (uint16_t *) (((uintptr_t) (rows + ch) + 15) & ~(uintptr_t) 15), *sums = lines + three * KEEP;
  int16_t *done = (int16_t *) (sums + three * 3);
  int have[KEEP];
  for (int i = 0; i < KEEP; i++) have[i] = -1;
  reach(cols, cw, x - edge * sx, sx, pw - 1);
  reach(rows, ch, y - edge * sy, sy, ph - 1);
  for (int j = 0; j < ch; j++) {
    const Reach *r = rows + j;
    uint16_t *sum = sums + three * (size_t) (j % 3);
    for (int i = 0; i < r->n; i++) {
      int line = r->from + i, s = line % KEEP;
      if (have[s] != line) {
        across(px + (size_t) line * pw, cols, cw, lines + three * (size_t) s, room);
        have[s] = line;
      }
      onto(sum, lines + three * (size_t) s, (int) three, r->k[i], i == 0);
    }
    if (!edge) plain(sum, sum + room, sum + 2 * room, out + (size_t) j * stride, w, STEP[j & 3]);
    else if (j >= 2) {
      const uint16_t *up = sums + three * (size_t) ((j - 2) % 3), *in = sums + three * (size_t) ((j - 1) % 3);
      for (int c = 0; c < 3; c++) edges(up + c * room, in + c * room, sum + c * room, done + c * room, w, c == 1 ? 3 : 2, c == 1 ? 63 << 7 : 31 << 8);
      sharp(done, done + room, done + 2 * room, out + (size_t) (j - 2) * stride, w, STEP[(j - 2) & 3]);
    }
  }
  free(all);
  return 1;
}
