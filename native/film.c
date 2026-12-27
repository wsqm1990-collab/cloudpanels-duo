/* Moving pictures, written by hand: H.264 in an MP4 and GIF. The video is made of blocks that stay as they
   were and of blocks drawn again whole, which is just what a drawing in the making needs; so it comes out
   the same in every tablet, whatever its video chip is like. */
#include "inner.h"
#include <stdio.h>

/* ---- Bits ---- */

typedef struct {
  uint8_t *p;
  size_t n, room;
  uint32_t acc;
  int have, bad;
} Bits;

static void byte_(Bits *b, int v) {
  if (b->n == b->room) {
    size_t r = b->room ? b->room * 2 : 65536;
    uint8_t *q = realloc(b->p, r);
    if (!q) {
      b->bad = 1;
      return;
    }
    b->p = q;
    b->room = r;
  }
  b->p[b->n++] = (uint8_t) v;
}

static void put(Bits *b, int n, uint32_t v) {
  while (n > 0) {
    int k = MIN(n, 8 - b->have);
    b->acc = b->acc << k | (v >> (n - k) & ((1u << k) - 1));
    b->have += k;
    n -= k;
    if (b->have == 8) {
      byte_(b, (int) b->acc);
      b->acc = 0;
      b->have = 0;
    }
  }
}

static void ue(Bits *b, uint32_t v) {
  int n = 0;
  v++;
  while (v >> (n + 1)) n++;
  put(b, n, 0);
  put(b, n + 1, v);
}

static void se(Bits *b, int v) { ue(b, v > 0 ? 2 * v - 1 : -2 * v); }

static void tail(Bits *b) {
  put(b, 1, 1);
  if (b->have) put(b, 8 - b->have, 0);
}

/* ---- The tables of the standard ---- */

static const uint8_t token_len[4][68] = {
  {1, 0, 0, 0, 6, 2, 0, 0, 8, 6, 3, 0, 9, 8, 7, 5, 10, 9, 8, 6, 11, 10, 9, 7, 13, 11, 10, 8, 13, 13, 11, 9, 13, 13, 13, 10,
   14, 14, 13, 11, 14, 14, 14, 13, 15, 15, 14, 14, 15, 15, 15, 14, 16, 15, 15, 15, 16, 16, 16, 15, 16, 16, 16, 16, 16, 16, 16, 16},
  {2, 0, 0, 0, 6, 2, 0, 0, 6, 5, 3, 0, 7, 6, 6, 4, 8, 6, 6, 4, 8, 7, 7, 5, 9, 8, 8, 6, 11, 9, 9, 6, 11, 11, 11, 7,
   12, 11, 11, 9, 12, 12, 12, 11, 12, 12, 12, 11, 13, 13, 13, 12, 13, 13, 13, 13, 13, 14, 13, 13, 14, 14, 14, 13, 14, 14, 14, 14},
  {4, 0, 0, 0, 6, 4, 0, 0, 6, 5, 4, 0, 6, 5, 5, 4, 7, 5, 5, 4, 7, 5, 5, 4, 7, 6, 6, 4, 7, 6, 6, 4, 8, 7, 7, 5,
   8, 8, 7, 6, 9, 8, 8, 7, 9, 9, 8, 8, 9, 9, 9, 8, 10, 9, 9, 9, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10},
  {6, 0, 0, 0, 6, 6, 0, 0, 6, 6, 6, 0, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6,
   6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6}
};
static const uint8_t token_bits[4][68] = {
  {1, 0, 0, 0, 5, 1, 0, 0, 7, 4, 1, 0, 7, 6, 5, 3, 7, 6, 5, 3, 7, 6, 5, 4, 15, 6, 5, 4, 11, 14, 5, 4, 8, 10, 13, 4,
   15, 14, 9, 4, 11, 10, 13, 12, 15, 14, 9, 12, 11, 10, 13, 8, 15, 1, 9, 12, 11, 14, 13, 8, 7, 10, 9, 12, 4, 6, 5, 8},
  {3, 0, 0, 0, 11, 2, 0, 0, 7, 7, 3, 0, 7, 10, 9, 5, 7, 6, 5, 4, 4, 6, 5, 6, 7, 6, 5, 8, 15, 6, 5, 4, 11, 14, 13, 4,
   15, 10, 9, 4, 11, 14, 13, 12, 8, 10, 9, 8, 15, 14, 13, 12, 11, 10, 9, 12, 7, 11, 6, 8, 9, 8, 10, 1, 7, 6, 5, 4},
  {15, 0, 0, 0, 15, 14, 0, 0, 11, 15, 13, 0, 8, 12, 14, 12, 15, 10, 11, 11, 11, 8, 9, 10, 9, 14, 13, 9, 8, 10, 9, 8, 15, 14, 13, 13,
   11, 14, 10, 12, 15, 10, 13, 12, 11, 14, 9, 12, 8, 10, 13, 8, 13, 7, 9, 12, 9, 12, 11, 10, 5, 8, 7, 6, 1, 4, 3, 2},
  {3, 0, 0, 0, 0, 1, 0, 0, 4, 5, 6, 0, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31,
   32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62, 63}
};
static const uint8_t cdc_len[20] = {2, 0, 0, 0, 6, 1, 0, 0, 6, 6, 3, 0, 6, 7, 7, 6, 6, 8, 8, 7}, cdc_bits[20] = {1, 0, 0, 0, 7, 1, 0, 0, 4, 6, 1, 0, 3, 3, 2, 5, 2, 3, 2, 0};
static const uint8_t zeros_len[15][16] = {
  {1, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 9}, {3, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 6, 6, 6, 6}, {4, 3, 3, 3, 4, 4, 3, 3, 4, 5, 5, 6, 5, 6},
  {5, 3, 4, 4, 3, 3, 3, 4, 3, 4, 5, 5, 5}, {4, 4, 4, 3, 3, 3, 3, 3, 4, 5, 4, 5}, {6, 5, 3, 3, 3, 3, 3, 3, 4, 3, 6}, {6, 5, 3, 3, 3, 2, 3, 4, 3, 6},
  {6, 4, 5, 3, 2, 2, 3, 3, 6}, {6, 6, 4, 2, 2, 3, 2, 5}, {5, 5, 3, 2, 2, 2, 4}, {4, 4, 3, 3, 1, 3}, {4, 4, 2, 1, 3}, {3, 3, 1, 2}, {2, 2, 1}, {1, 1}
};
static const uint8_t zeros_bits[15][16] = {
  {1, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 1}, {7, 6, 5, 4, 3, 5, 4, 3, 2, 3, 2, 3, 2, 1, 0}, {5, 7, 6, 5, 4, 3, 4, 3, 2, 3, 2, 1, 1, 0},
  {3, 7, 5, 4, 6, 5, 4, 3, 3, 2, 2, 1, 0}, {5, 4, 3, 7, 6, 5, 4, 3, 2, 1, 1, 0}, {1, 1, 7, 6, 5, 4, 3, 2, 1, 1, 0}, {1, 1, 5, 4, 3, 3, 2, 1, 1, 0},
  {1, 1, 1, 3, 3, 2, 2, 1, 0}, {1, 0, 1, 3, 2, 1, 1, 1}, {1, 0, 1, 3, 2, 1, 1}, {0, 1, 1, 2, 1, 3}, {0, 1, 1, 1, 1}, {0, 1, 1, 1}, {0, 1, 1}, {0, 1}
};
static const uint8_t czeros_len[3][4] = {{1, 2, 3, 3}, {1, 2, 2, 0}, {1, 1, 0, 0}}, czeros_bits[3][4] = {{1, 1, 1, 0}, {1, 1, 0, 0}, {1, 0, 0, 0}};
static const uint8_t run_len[7][15] = {{1, 1}, {1, 2, 2}, {2, 2, 2, 2}, {2, 2, 2, 3, 3}, {2, 2, 3, 3, 3, 3}, {2, 3, 3, 3, 3, 3, 3}, {3, 3, 3, 3, 3, 3, 3, 4, 5, 6, 7, 8, 9, 10, 11}};
static const uint8_t run_bits[7][15] = {{1, 0}, {1, 1, 0}, {3, 2, 1, 0}, {3, 2, 1, 1, 0}, {3, 2, 3, 2, 1, 0}, {3, 0, 1, 3, 2, 5, 4}, {7, 6, 5, 4, 3, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1}};
static const uint8_t zigzag[16] = {0, 1, 4, 8, 5, 2, 3, 6, 9, 12, 13, 10, 7, 11, 14, 15};
static const int down[6][3] = {{13107, 5243, 8066}, {11916, 4660, 7490}, {10082, 4194, 6554}, {9362, 3647, 5825}, {8192, 3355, 5243}, {7282, 2893, 4559}};
static const int up[6][3] = {{10, 16, 13}, {11, 18, 14}, {13, 20, 16}, {14, 23, 18}, {16, 25, 20}, {18, 29, 23}};

/* A block of up to 16 numbers, in the order of the zigzag. nc: how busy its neighbours are; -1: colour. Gives how many there were. */
static int block(Bits *b, const int *v, int n, int nc) {
  int level[16], run[16], total = 0, ones = 0, zeros = 0, last = n - 1;
  while (last >= 0 && !v[last]) last--;
  for (int i = last, gap = 0; i >= 0; i--) {
    if (!v[i]) {
      gap++;
      zeros++;
      if (total) run[total - 1] = gap;
      continue;
    }
    level[total] = v[i];
    run[total++] = 0;
    gap = 0;
  }
  while (ones < total && ones < 3 && (level[ones] == 1 || level[ones] == -1)) ones++;
  int at = total * 4 + ones, k = nc < 2 ? 0 : nc < 4 ? 1 : nc < 8 ? 2 : 3;
  if (nc < 0) put(b, cdc_len[at], cdc_bits[at]);
  else put(b, token_len[k][at], token_bits[k][at]);
  if (!total) return 0;
  for (int i = 0; i < ones; i++) put(b, 1, level[i] < 0);
  int more = total > 10 && ones < 3 ? 1 : 0;
  for (int i = ones; i < total; i++) {
    int l = level[i], c = l > 0 ? 2 * l - 2 : -2 * l - 1;
    if (i == ones && ones < 3) c -= 2;
    if (more == 0) {
      if (c < 14) put(b, c + 1, 1);
      else if (c < 30) {
        put(b, 15, 1);
        put(b, 4, (uint32_t) (c - 14));
      } else {
        put(b, 16, 1);
        put(b, 12, (uint32_t) MIN(4095, c - 30));
      }
      more = 1;
    } else if (c < 15 << more) {
      put(b, (c >> more) + 1, 1);
      put(b, more, (uint32_t) c & ((1u << more) - 1));
    } else {
      put(b, 16, 1);
      put(b, 12, (uint32_t) MIN(4095, c - (15 << more)));
    }
    if (abs(l) > 3 << (more - 1) && more < 6) more++;
  }
  if (total < n) {
    if (nc < 0) put(b, czeros_len[total - 1][zeros], czeros_bits[total - 1][zeros]);
    else put(b, zeros_len[total - 1][zeros], zeros_bits[total - 1][zeros]);
  }
  for (int i = 0; i < total - 1 && zeros > 0; i++) {
    int z = MIN(zeros, 7) - 1;
    put(b, run_len[z][run[i]], run_bits[z][run[i]]);
    zeros -= run[i];
  }
  return total;
}

/* ---- The film ---- */

struct Film {
  FILE *f;
  int gif, w, h, fps, bad;
  /* Video */
  int mw, mh, qp, frames, since, idr;
  uint8_t *src[3], *was[3], *rec[3], *busy[3];
  uint32_t *size, *at, *time;
  uint8_t *key;
  int n, room;
  uint8_t set[64], pic[32];
  int nset, npic;
  /* GIF */
  uint32_t *last;
  uint8_t *index;
  int ticks;
};

static void be(FILE *f, uint32_t v, int n) {
  while (n--) fputc((int) (v >> (8 * n) & 255), f);
}

/* Out of the bits, with the marks the standard wants where three quiet bytes would come together. */
static size_t nal(FILE *f, int head, const Bits *b) {
  uint8_t out[4096];
  size_t n = 0, all = 1;
  int z = 0;
  out[n++] = (uint8_t) head;
  for (size_t i = 0; i < b->n; i++) {
    if (z >= 2 && b->p[i] <= 3) {
      out[n++] = 3;
      all++;
      z = 0;
    }
    out[n++] = b->p[i];
    all++;
    z = b->p[i] ? 0 : z + 1;
    if (n > sizeof out - 4) {
      if (f) fwrite(out, 1, n, f);
      n = 0;
    }
  }
  if (f) fwrite(out, 1, n, f);
  return all;
}

static int nal_to(uint8_t *to, int head, const Bits *b) {
  int n = 0, z = 0;
  to[n++] = (uint8_t) head;
  for (size_t i = 0; i < b->n && n < 60; i++) {
    if (z >= 2 && b->p[i] <= 3) {
      to[n++] = 3;
      z = 0;
    }
    to[n++] = b->p[i];
    z = b->p[i] ? 0 : z + 1;
  }
  return n;
}

static void heads(Film *v) {
  Bits b = {0};
  put(&b, 8, 66);
  put(&b, 8, 0xc0);
  int mbs = v->mw * v->mh;
  put(&b, 8, mbs <= 1620 ? 30 : mbs <= 3600 ? 31 : mbs <= 8192 ? 40 : 51);
  ue(&b, 0);
  ue(&b, 4); /* frame numbers of 8 bits */
  ue(&b, 2);
  ue(&b, 1);
  put(&b, 1, 0);
  ue(&b, (uint32_t) v->mw - 1);
  ue(&b, (uint32_t) v->mh - 1);
  put(&b, 1, 1);
  put(&b, 1, 1);
  int cx = (v->mw * 16 - v->w) / 2, cy = (v->mh * 16 - v->h) / 2;
  put(&b, 1, cx || cy);
  if (cx || cy) {
    ue(&b, 0);
    ue(&b, (uint32_t) cx);
    ue(&b, 0);
    ue(&b, (uint32_t) cy);
  }
  put(&b, 1, 1); /* what the colours mean */
  put(&b, 1, 0);
  put(&b, 1, 0);
  put(&b, 1, 1);
  put(&b, 3, 5);
  put(&b, 1, 0);
  put(&b, 1, 1);
  put(&b, 8, 1);
  put(&b, 8, 1);
  put(&b, 8, 6);
  put(&b, 6, 0); /* nothing else: place of the colour, timing, two for the buffer, structure, limits */
  tail(&b);
  v->nset = nal_to(v->set, 0x67, &b);
  b.n = 0;
  ue(&b, 0);
  ue(&b, 0);
  put(&b, 2, 0);
  ue(&b, 0);
  ue(&b, 0);
  ue(&b, 0);
  put(&b, 3, 0);
  se(&b, v->qp - 26);
  se(&b, 0);
  se(&b, 0);
  put(&b, 3, 4); /* the smoothing of the edges can be turned off */
  tail(&b);
  v->npic = nal_to(v->pic, 0x68, &b);
  v->bad |= b.bad;
  free(b.p);
}

static void forward(int *d) {
  for (int i = 0; i < 4; i++) {
    int *p = d + 4 * i, a = p[0] + p[3], b = p[1] + p[2], c = p[1] - p[2], e = p[0] - p[3];
    p[0] = a + b;
    p[1] = 2 * e + c;
    p[2] = a - b;
    p[3] = e - 2 * c;
  }
  for (int i = 0; i < 4; i++) {
    int *p = d + i, a = p[0] + p[12], b = p[4] + p[8], c = p[4] - p[8], e = p[0] - p[12];
    p[0] = a + b;
    p[4] = 2 * e + c;
    p[8] = a - b;
    p[12] = e - 2 * c;
  }
}

static void backward(const int *d, uint8_t *o, int stride) {
  int t[16];
  for (int i = 0; i < 4; i++) {
    const int *p = d + 4 * i;
    int a = p[0] + p[2], b = p[0] - p[2], c = (p[1] >> 1) - p[3], e = p[1] + (p[3] >> 1);
    t[4 * i] = a + e;
    t[4 * i + 1] = b + c;
    t[4 * i + 2] = b - c;
    t[4 * i + 3] = a - e;
  }
  for (int i = 0; i < 4; i++) {
    int a = t[i] + t[8 + i], b = t[i] - t[8 + i], c = (t[4 + i] >> 1) - t[12 + i], e = t[4 + i] + (t[12 + i] >> 1);
    int q[4] = {a + e, b + c, b - c, a - e};
    for (int j = 0; j < 4; j++) o[j * stride + i] = (uint8_t) CLAMP(o[j * stride + i] + ((q[j] + 32) >> 6), 0, 255);
  }
}

static int kind(int i) { return (i & 5) == 0 ? 0 : (i & 5) == 5 ? 1 : 2; }

static int less(int v, int f, int m, int bits) {
  int q = (int) (((int64_t) abs(v) * m + f) >> bits);
  return v < 0 ? -MIN(q, 2000) : MIN(q, 2000);
}

/* What the block is guessed to be from what is around it: 0 from above, 1 from the left, 2 the mean. */
static void guess(uint8_t *o, const uint8_t *p, int stride, int n, int how, int above, int left) {
  if (how == 0) for (int y = 0; y < n; y++) memcpy(o + y * n, p - stride, (size_t) n);
  else if (how == 1) for (int y = 0; y < n; y++) memset(o + y * n, p[y * stride - 1], (size_t) n);
  else {
    int s = 0, c = 0;
    if (above) for (int i = 0; i < n; i++, c++) s += p[i - stride];
    if (left) for (int i = 0; i < n; i++, c++) s += p[i * stride - 1];
    memset(o, c ? (s + c / 2) / c : 128, (size_t) n * n);
  }
}

static int apart(const uint8_t *a, int stride, const uint8_t *b, int n) {
  int s = 0;
  for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) s += abs(a[y * stride + x] - b[y * n + x]);
  return s;
}

/* How busy the blocks around are. */
static int around(const uint8_t *busy, int stride, int x, int y) {
  int a = x > 0 ? busy[y * stride + x - 1] : -1, b = y > 0 ? busy[(y - 1) * stride + x] : -1;
  return a >= 0 && b >= 0 ? (a + b + 1) >> 1 : a >= 0 ? a : b >= 0 ? b : 0;
}

static void whole(Film *v, Bits *b, int mx, int my, int first) {
  static const uint8_t bx[16] = {0, 1, 0, 1, 2, 3, 2, 3, 0, 1, 0, 1, 2, 3, 2, 3}, by[16] = {0, 0, 1, 1, 0, 0, 1, 1, 2, 2, 3, 3, 2, 2, 3, 3};
  int ys = v->mw * 16, cs = v->mw * 8, qp = v->qp, bits = 15 + qp / 6, f = (1 << bits) / 3, *m = (int *) down[qp % 6];
  const int *u = up[qp % 6];
  uint8_t *src = v->src[0] + (size_t) my * 16 * ys + mx * 16, *rec = v->rec[0] + (size_t) my * 16 * ys + mx * 16, best[256], g[256];
  int how = 2, least = 1 << 30;
  for (int k = 2; k >= 0; k--) {
    if (k == 0 && !my || k == 1 && !mx) continue;
    guess(g, rec, ys, 16, k, my > 0, mx > 0);
    int s = apart(src, ys, g, 16);
    if (s < least) {
      least = s;
      how = k;
      memcpy(best, g, 256);
    }
  }
  int c[16][16], dc[16], ac = 0;
  for (int i = 0; i < 16; i++) {
    int x = i % 4 * 4, y = i / 4 * 4, *d = c[i];
    for (int q = 0; q < 16; q++) d[q] = src[(y + q / 4) * ys + x + q % 4] - best[(y + q / 4) * 16 + x + q % 4];
    forward(d);
    dc[i] = d[0];
    d[0] = 0;
    for (int q = 1; q < 16; q++) {
      d[q] = less(d[q], f, m[kind(q)], bits);
      ac |= d[q];
    }
  }
  /* The means go apart, once more by the same way. */
  int t[16];
  for (int i = 0; i < 4; i++) {
    int *p = dc + 4 * i, a = p[0] + p[3], e = p[0] - p[3], h = p[1] + p[2], l = p[1] - p[2];
    t[4 * i] = a + h;
    t[4 * i + 1] = e + l;
    t[4 * i + 2] = a - h;
    t[4 * i + 3] = e - l;
  }
  for (int i = 0; i < 4; i++) {
    int a = t[i] + t[12 + i], e = t[i] - t[12 + i], h = t[4 + i] + t[8 + i], l = t[4 + i] - t[8 + i];
    int q[4] = {a + h, e + l, a - h, e - l};
    for (int j = 0; j < 4; j++) dc[4 * j + i] = less((q[j] + (q[j] > 0)) >> 1, 2 * f, m[0], bits + 1);
  }
  /* Colour. */
  int cc[2][4][16], cd[2][4], chroma = 0, cway = 0, cleast = 1 << 30;
  uint8_t cbest[2][64], cg[2][64];
  uint8_t *cr[2] = {v->rec[1] + (size_t) my * 8 * cs + mx * 8, v->rec[2] + (size_t) my * 8 * cs + mx * 8}, *co[2] = {v->src[1] + (size_t) my * 8 * cs + mx * 8, v->src[2] + (size_t) my * 8 * cs + mx * 8};
  for (int k = 0; k < 3; k++) { /* here 0 is the mean, 1 the left, 2 above */
    if (k == 1 && !mx || k == 2 && !my) continue;
    int s = 0;
    for (int p = 0; p < 2; p++) {
      if (k == 1) guess(cg[p], cr[p], cs, 8, 1, 1, 1);
      else if (k == 2) guess(cg[p], cr[p], cs, 8, 0, 1, 1);
      else
        for (int q = 0; q < 4; q++) { /* each quarter has a mean of its own */
          int x = q % 2 * 4, y = q / 2 * 4, sa = 0, sl = 0, e;
          const uint8_t *r = cr[p];
          if (my) for (int i = 0; i < 4; i++) sa += r[x + i - cs];
          if (mx) for (int i = 0; i < 4; i++) sl += r[(y + i) * cs - 1];
          if (q == 1) e = my ? (sa + 2) >> 2 : mx ? (sl + 2) >> 2 : 128;
          else if (q == 2) e = mx ? (sl + 2) >> 2 : my ? (sa + 2) >> 2 : 128;
          else e = my && mx ? (sa + sl + 4) >> 3 : my ? (sa + 2) >> 2 : mx ? (sl + 2) >> 2 : 128;
          for (int i = 0; i < 4; i++) memset(cg[p] + (y + i) * 8 + x, e, 4);
        }
      s += apart(co[p], cs, cg[p], 8);
    }
    if (s < cleast) {
      cleast = s;
      cway = k;
      memcpy(cbest, cg, sizeof cg);
    }
  }
  for (int p = 0; p < 2; p++) {
    for (int i = 0; i < 4; i++) {
      int x = i % 2 * 4, y = i / 2 * 4, *d = cc[p][i];
      for (int q = 0; q < 16; q++) d[q] = co[p][(y + q / 4) * cs + x + q % 4] - cbest[p][(y + q / 4) * 8 + x + q % 4];
      forward(d);
      cd[p][i] = d[0];
      d[0] = 0;
      for (int q = 1; q < 16; q++) {
        d[q] = less(d[q], f, m[kind(q)], bits);
        if (d[q]) chroma = 2;
      }
    }
    int *q = cd[p], a = q[0], h = q[1], e = q[2], l = q[3];
    int r[4] = {a + h + e + l, a - h + e - l, a + h - e - l, a - h - e + l};
    for (int i = 0; i < 4; i++) {
      q[i] = less(r[i], 2 * f, m[0], bits + 1);
      if (q[i] && !chroma) chroma = 1;
    }
  }
  /* Written down. */
  ue(b, (uint32_t) (first + 1 + how + 4 * chroma + (ac ? 12 : 0)));
  ue(b, (uint32_t) cway);
  se(b, 0);
  int z[16];
  uint8_t *busy = v->busy[0] + my * 4 * v->mw * 4 + mx * 4;
  int bs = v->mw * 4;
  for (int i = 0; i < 16; i++) z[i] = dc[zigzag[i]];
  block(b, z, 16, around(v->busy[0], bs, mx * 4, my * 4));
  for (int i = 0; i < 16; i++) {
    int x = bx[i], y = by[i], *d = c[y * 4 + x], n = 0;
    if (ac) {
      for (int q = 1; q < 16; q++) z[q - 1] = d[zigzag[q]];
      n = block(b, z, 15, around(v->busy[0], bs, mx * 4 + x, my * 4 + y));
    }
    busy[y * bs + x] = (uint8_t) n;
  }
  if (chroma) for (int p = 0; p < 2; p++) block(b, cd[p], 4, -1);
  for (int p = 0; p < 2; p++)
    for (int i = 0; i < 4; i++) {
      int x = mx * 2 + i % 2, y = my * 2 + i / 2, n = 0;
      if (chroma == 2) {
        for (int q = 1; q < 16; q++) z[q - 1] = cc[p][i][zigzag[q]];
        n = block(b, z, 15, around(v->busy[1 + p], v->mw * 2, x, y));
      }
      v->busy[1 + p][y * v->mw * 2 + x] = (uint8_t) n;
    }
  /* And what the other side will see, since the next ones start from there. */
  for (int i = 0; i < 4; i++) {
    int *p = dc + 4 * i, a = p[0] + p[3], e = p[0] - p[3], h = p[1] + p[2], l = p[1] - p[2];
    t[4 * i] = a + h;
    t[4 * i + 1] = e + l;
    t[4 * i + 2] = a - h;
    t[4 * i + 3] = e - l;
  }
  for (int i = 0; i < 4; i++) {
    int a = t[i] + t[12 + i], e = t[i] - t[12 + i], h = t[4 + i] + t[8 + i], l = t[4 + i] - t[8 + i];
    int q[4] = {a + h, e + l, a - h, e - l};
    for (int j = 0; j < 4; j++) {
      int s = q[j] * u[0];
      dc[4 * j + i] = qp >= 12 ? s * (1 << (qp / 6 - 2)) : (s + (1 << (1 - qp / 6))) >> (2 - qp / 6);
    }
  }
  for (int y = 0; y < 16; y++) memcpy(rec + y * ys, best + y * 16, 16);
  for (int i = 0; i < 16; i++) {
    int *d = c[i];
    for (int q = 1; q < 16; q++) d[q] = d[q] * u[kind(q)] * (1 << (qp / 6));
    d[0] = dc[i];
    backward(d, rec + i / 4 * 4 * ys + i % 4 * 4, ys);
  }
  for (int p = 0; p < 2; p++) {
    int *q = cd[p], a = q[0], h = q[1], e = q[2], l = q[3];
    int r[4] = {a + h + e + l, a - h + e - l, a + h - e - l, a - h - e + l};
    for (int y = 0; y < 8; y++) memcpy(cr[p] + y * cs, cbest[p] + y * 8, 8);
    for (int i = 0; i < 4; i++) {
      int *d = cc[p][i];
      for (int k = 1; k < 16; k++) d[k] = d[k] * u[kind(k)] * (1 << (qp / 6));
      d[0] = r[i] * 16 * u[0] * (1 << (qp / 6)) >> 5;
      backward(d, cr[p] + i / 2 * 4 * cs + i % 2 * 4, cs);
    }
  }
}

static void colours(Film *v, const uint32_t *px, int stride) {
  int ys = v->mw * 16, cs = v->mw * 8;
  for (int y = 0; y < v->mh * 16; y++) {
    const uint32_t *p = px + (size_t) MIN(y, v->h - 1) * stride;
    uint8_t *o = v->src[0] + (size_t) y * ys;
    for (int x = 0; x < ys; x++) {
      uint32_t c = p[MIN(x, v->w - 1)];
      int r = c & 255, g = c >> 8 & 255, b = c >> 16 & 255;
      o[x] = (uint8_t) ((66 * r + 129 * g + 25 * b + 4224) >> 8);
    }
  }
  for (int y = 0; y < v->mh * 8; y++) {
    const uint32_t *p = px + (size_t) MIN(2 * y, v->h - 1) * stride, *q = px + (size_t) MIN(2 * y + 1, v->h - 1) * stride;
    for (int x = 0; x < cs; x++) {
      int a = MIN(2 * x, v->w - 1), e = MIN(2 * x + 1, v->w - 1);
      uint32_t c[4] = {p[a], p[e], q[a], q[e]};
      int r = 0, g = 0, b = 0;
      for (int i = 0; i < 4; i++) {
        r += c[i] & 255;
        g += c[i] >> 8 & 255;
        b += c[i] >> 16 & 255;
      }
      v->src[1][y * cs + x] = (uint8_t) CLAMP((-38 * r - 74 * g + 112 * b + 131584) >> 10, 16, 240);
      v->src[2][y * cs + x] = (uint8_t) CLAMP((112 * r - 94 * g - 18 * b + 131584) >> 10, 16, 240);
    }
  }
}

/* The block is still as it was when it was last written. */
static int same(Film *v, int mx, int my) {
  for (int p = 0; p < 3; p++) {
    int n = p ? 8 : 16, s = v->mw * n;
    size_t at = (size_t) my * n * s + mx * n;
    const uint8_t *a = v->src[p] + at, *b = v->was[p] + at;
    for (int y = 0; y < n; y++)
      for (int x = 0; x < n; x++) if (abs(a[y * s + x] - b[y * s + x]) > 3) return 0;
  }
  return 1;
}

static void shot(Film *v, int ticks) {
  Bits b = {0};
  int idr = v->n == 0 || v->since >= 90;
  if (idr) v->since = 0;
  v->since++;
  ue(&b, 0);
  ue(&b, idr ? 7 : 5);
  ue(&b, 0);
  put(&b, 8, idr ? 0 : (uint32_t) v->since - 1);
  if (idr) ue(&b, (uint32_t) (v->idr++ & 1));
  if (!idr) put(&b, 2, 0);
  if (idr) put(&b, 2, 0);
  else put(&b, 1, 0);
  se(&b, 0);
  ue(&b, 1);
  memset(v->busy[0], 0, (size_t) v->mw * v->mh * 16);
  memset(v->busy[1], 0, (size_t) v->mw * v->mh * 4);
  memset(v->busy[2], 0, (size_t) v->mw * v->mh * 4);
  uint32_t skip = 0;
  for (int my = 0; my < v->mh; my++)
    for (int mx = 0; mx < v->mw; mx++) {
      if (!idr && same(v, mx, my)) {
        skip++;
        continue;
      }
      if (!idr) ue(&b, skip);
      skip = 0;
      whole(v, &b, mx, my, idr ? 0 : 5);
      for (int p = 0; p < 3; p++) {
        int n = p ? 8 : 16, s = v->mw * n;
        for (int y = 0; y < n; y++) memcpy(v->was[p] + (size_t) (my * n + y) * s + mx * n, v->src[p] + (size_t) (my * n + y) * s + mx * n, (size_t) n);
      }
    }
  if (skip) ue(&b, skip);
  tail(&b);
  if (v->n == v->room) {
    int r = v->room ? v->room * 2 : 512;
    uint32_t *a = realloc(v->size, (size_t) r * 4), *c = a ? realloc(v->at, (size_t) r * 4) : 0, *t = c ? realloc(v->time, (size_t) r * 4) : 0;
    uint8_t *k = t ? realloc(v->key, (size_t) r) : 0;
    if (a) v->size = a;
    if (c) v->at = c;
    if (t) v->time = t;
    if (k) v->key = k;
    if (!k) {
      v->bad = 1;
      free(b.p);
      return;
    }
    v->room = r;
  }
  v->at[v->n] = (uint32_t) ftell(v->f);
  size_t len = nal(0, 0, &b);
  be(v->f, (uint32_t) len, 4);
  nal(v->f, idr ? 0x65 : 0x61, &b);
  v->size[v->n] = (uint32_t) len + 4;
  v->time[v->n] = (uint32_t) MAX(1, ticks);
  v->key[v->n++] = (uint8_t) idr;
  v->bad |= b.bad;
  free(b.p);
}

/* ---- The drawers of an MP4 ---- */

static long open_(FILE *f, const char *name) {
  long at = ftell(f);
  be(f, 0, 4);
  fwrite(name, 1, 4, f);
  return at;
}

static void shut(FILE *f, long at) {
  long end = ftell(f);
  fseek(f, at, SEEK_SET);
  be(f, (uint32_t) (end - at), 4);
  fseek(f, end, SEEK_SET);
}

static void matrix(FILE *f) {
  static const uint32_t m[9] = {0x10000, 0, 0, 0, 0x10000, 0, 0, 0, 0x40000000};
  for (int i = 0; i < 9; i++) be(f, m[i], 4);
}

static void index_(Film *v) {
  FILE *f = v->f;
  uint32_t all = 0;
  int keys = 0, runs = 0;
  for (int i = 0; i < v->n; i++) {
    all += v->time[i];
    keys += v->key[i];
    runs += i == 0 || v->time[i] != v->time[i - 1];
  }
  uint32_t unit = (uint32_t) v->fps * 1000, dur = all * 1000;
  long moov = open_(f, "moov"), a = open_(f, "mvhd");
  be(f, 0, 4), be(f, 0, 4), be(f, 0, 4), be(f, unit, 4), be(f, dur, 4), be(f, 0x10000, 4), be(f, 0x0100, 2), be(f, 0, 2), be(f, 0, 4), be(f, 0, 4);
  matrix(f);
  for (int i = 0; i < 6; i++) be(f, 0, 4);
  be(f, 2, 4);
  shut(f, a);
  long trak = open_(f, "trak");
  a = open_(f, "tkhd");
  be(f, 7, 4), be(f, 0, 4), be(f, 0, 4), be(f, 1, 4), be(f, 0, 4), be(f, dur, 4), be(f, 0, 4), be(f, 0, 4), be(f, 0, 4), be(f, 0, 4);
  matrix(f);
  be(f, (uint32_t) v->w << 16, 4), be(f, (uint32_t) v->h << 16, 4);
  shut(f, a);
  long mdia = open_(f, "mdia");
  a = open_(f, "mdhd");
  be(f, 0, 4), be(f, 0, 4), be(f, 0, 4), be(f, unit, 4), be(f, dur, 4), be(f, 0x55c4, 2), be(f, 0, 2);
  shut(f, a);
  a = open_(f, "hdlr");
  be(f, 0, 4), be(f, 0, 4), fwrite("vide", 1, 4, f), be(f, 0, 4), be(f, 0, 4), be(f, 0, 4), fwrite("Desenho", 1, 8, f);
  shut(f, a);
  long minf = open_(f, "minf");
  a = open_(f, "vmhd");
  be(f, 1, 4), be(f, 0, 4), be(f, 0, 4);
  shut(f, a);
  long dinf = open_(f, "dinf");
  a = open_(f, "dref");
  be(f, 0, 4), be(f, 1, 4), be(f, 12, 4), fwrite("url ", 1, 4, f), be(f, 1, 4);
  shut(f, a);
  shut(f, dinf);
  long stbl = open_(f, "stbl");
  a = open_(f, "stsd");
  be(f, 0, 4), be(f, 1, 4);
  long avc = open_(f, "avc1");
  be(f, 0, 4), be(f, 0, 2), be(f, 1, 2);
  for (int i = 0; i < 4; i++) be(f, 0, 4);
  be(f, (uint32_t) v->w, 2), be(f, (uint32_t) v->h, 2), be(f, 0x480000, 4), be(f, 0x480000, 4), be(f, 0, 4), be(f, 1, 2);
  for (int i = 0; i < 8; i++) be(f, 0, 4);
  be(f, 24, 2), be(f, 0xffff, 2);
  long c = open_(f, "avcC");
  be(f, 1, 1), fwrite(v->set + 1, 1, 3, f), be(f, 0xff, 1), be(f, 0xe1, 1), be(f, (uint32_t) v->nset, 2), fwrite(v->set, 1, (size_t) v->nset, f);
  be(f, 1, 1), be(f, (uint32_t) v->npic, 2), fwrite(v->pic, 1, (size_t) v->npic, f);
  shut(f, c);
  shut(f, avc);
  shut(f, a);
  a = open_(f, "stts");
  be(f, 0, 4), be(f, (uint32_t) runs, 4);
  for (int i = 0; i < v->n; ) {
    int j = i;
    while (j < v->n && v->time[j] == v->time[i]) j++;
    be(f, (uint32_t) (j - i), 4), be(f, v->time[i] * 1000, 4);
    i = j;
  }
  shut(f, a);
  a = open_(f, "stss");
  be(f, 0, 4), be(f, (uint32_t) keys, 4);
  for (int i = 0; i < v->n; i++) if (v->key[i]) be(f, (uint32_t) i + 1, 4);
  shut(f, a);
  a = open_(f, "stsc");
  be(f, 0, 4), be(f, 1, 4), be(f, 1, 4), be(f, 1, 4), be(f, 1, 4);
  shut(f, a);
  a = open_(f, "stsz");
  be(f, 0, 4), be(f, 0, 4), be(f, (uint32_t) v->n, 4);
  for (int i = 0; i < v->n; i++) be(f, v->size[i], 4);
  shut(f, a);
  a = open_(f, "stco");
  be(f, 0, 4), be(f, (uint32_t) v->n, 4);
  for (int i = 0; i < v->n; i++) be(f, v->at[i], 4);
  shut(f, a);
  shut(f, stbl);
  shut(f, minf);
  shut(f, mdia);
  shut(f, trak);
  shut(f, moov);
}

/* ---- GIF ---- */

static void le(FILE *f, int v) {
  fputc(v & 255, f);
  fputc(v >> 8 & 255, f);
}

typedef struct {
  int from, to;
  uint32_t many;
  int side, span;
} Bag;

static int axis;

static int byaxis(const void *a, const void *b) {
  int x = *(const uint16_t *) a, y = *(const uint16_t *) b, s = axis == 0 ? 10 : axis == 1 ? 5 : 0;
  return (x >> s & 31) - (y >> s & 31);
}

static void look(Bag *g, const uint16_t *c, const uint32_t *n) {
  int lo[3] = {31, 31, 31}, hi[3] = {0, 0, 0};
  g->many = 0;
  for (int i = g->from; i < g->to; i++) {
    int v[3] = {c[i] >> 10 & 31, c[i] >> 5 & 31, c[i] & 31};
    for (int k = 0; k < 3; k++) {
      lo[k] = MIN(lo[k], v[k]);
      hi[k] = MAX(hi[k], v[k]);
    }
    g->many += n[c[i]];
  }
  int w[3] = {(hi[0] - lo[0]) * 3, (hi[1] - lo[1]) * 4, (hi[2] - lo[2]) * 2};
  g->side = w[1] >= w[0] && w[1] >= w[2] ? 1 : w[0] >= w[2] ? 0 : 2;
  g->span = w[g->side];
}

/* The colours that say the most about it, no more than most of them. */
static int palette(const uint32_t *px, int stride, int w, int h, const uint32_t *old, uint8_t (*pal)[3], int most) {
  uint32_t *n = calloc(32768, 4), (*sum)[3] = calloc(32768, 12);
  uint16_t *c = malloc(65536);
  if (!n || !sum || !c) {
    free(n), free(sum), free(c);
    return 0;
  }
  for (int y = 0; y < h; y++)
    for (int x = 0; x < w; x++) {
      uint32_t p = px[(size_t) y * stride + x];
      if (p >> 24 < 128 || old && old[(size_t) y * w + x] == p) continue;
      int r = p & 255, g = p >> 8 & 255, b = p >> 16 & 255, k = r >> 3 << 10 | g >> 3 << 5 | b >> 3;
      n[k]++;
      sum[k][0] += (uint32_t) r;
      sum[k][1] += (uint32_t) g;
      sum[k][2] += (uint32_t) b;
    }
  int all = 0;
  for (int i = 0; i < 32768; i++) if (n[i]) c[all++] = (uint16_t) i;
  Bag bag[256];
  int bags = all ? 1 : 0;
  bag[0] = (Bag) {0, all, 0, 0, 0};
  if (all) look(bag, c, n);
  while (bags && bags < most) {
    int at = -1;
    float best = 0;
    for (int i = 0; i < bags; i++) {
      float s = bag[i].to - bag[i].from < 2 ? 0 : bag[i].span * sqrtf((float) bag[i].many);
      if (s > best) {
        best = s;
        at = i;
      }
    }
    if (at < 0) break;
    Bag *g = bag + at;
    axis = g->side;
    qsort(c + g->from, (size_t) (g->to - g->from), 2, byaxis);
    uint32_t half = 0;
    int cut = g->from;
    while (cut < g->to - 1 && half + n[c[cut]] <= g->many / 2) half += n[c[cut++]];
    cut = CLAMP(cut, g->from + 1, g->to - 1);
    bag[bags] = (Bag) {cut, g->to, 0, 0, 0};
    g->to = cut;
    look(g, c, n);
    look(bag + bags, c, n);
    bags++;
  }
  for (int i = 0; i < bags; i++) {
    uint64_t s[3] = {0, 0, 0}, k = 0;
    for (int j = bag[i].from; j < bag[i].to; j++) {
      for (int q = 0; q < 3; q++) s[q] += sum[c[j]][q];
      k += n[c[j]];
    }
    for (int q = 0; q < 3; q++) pal[i][q] = (uint8_t) (k ? (s[q] + k / 2) / k : 0);
  }
  free(n), free(sum), free(c);
  return bags;
}

typedef struct {
  FILE *f;
  uint8_t box[256];
  int n, have;
  uint32_t acc;
} Out;

static void code(Out *o, int c, int bits) {
  o->acc |= (uint32_t) c << o->have;
  o->have += bits;
  while (o->have >= 8) {
    o->box[o->n++] = (uint8_t) o->acc;
    o->acc >>= 8;
    o->have -= 8;
    if (o->n == 255) {
      fputc(255, o->f);
      fwrite(o->box, 1, 255, o->f);
      o->n = 0;
    }
  }
}

static int pack(FILE *f, const uint8_t *p, size_t n, int least) {
  Out o = {f, {0}, 0, 0, 0};
  int32_t *key = malloc(8192 * 4);
  uint16_t *val = malloc(8192 * 2);
  if (!key || !val) {
    free(key), free(val);
    return 0;
  }
  int clear = 1 << least, bits = least + 1, next = clear + 2;
  fputc(least, f);
  memset(key, 255, 8192 * 4);
  code(&o, clear, bits);
  int at = n ? p[0] : 0;
  for (size_t i = 1; i < n; i++) {
    int32_t k = at << 8 | p[i];
    uint32_t h = ((uint32_t) k * 2654435761u) >> 19;
    while (key[h] >= 0 && key[h] != k) h = (h + 1) & 8191;
    if (key[h] == k) {
      at = val[h];
      continue;
    }
    code(&o, at, bits);
    if (next < 4096) {
      key[h] = k;
      val[h] = (uint16_t) next;
      if (next++ == 1 << bits && bits < 12) bits++;
    } else {
      code(&o, clear, bits);
      memset(key, 255, 8192 * 4);
      bits = least + 1;
      next = clear + 2;
    }
    at = p[i];
  }
  if (n) code(&o, at, bits);
  if (next == 1 << bits && bits < 12) bits++;
  code(&o, clear + 1, bits);
  if (o.have) code(&o, 0, 8 - o.have);
  if (o.n) {
    fputc(o.n, f);
    fwrite(o.box, 1, (size_t) o.n, f);
  }
  fputc(0, f);
  free(key), free(val);
  return 1;
}

static void still(Film *v, const uint32_t *px, int stride, int ticks) {
  FILE *f = v->f;
  int w = v->w, h = v->h, clear = 0;
  /* With holes, each picture starts from nothing; without them, only what changed is written. */
  for (int y = 0; y < h && !clear; y++) for (int x = 0; x < w; x++) if (px[(size_t) y * stride + x] >> 24 < 128) {
    clear = 1;
    break;
  }
  if (clear) v->ticks = 1; /* from now on */
  int parts = v->n > 0 && !v->ticks;
  int l = 0, t = 0, r = w, b = h;
  if (parts) {
    l = w, t = h, r = b = 0;
    for (int y = 0; y < h; y++)
      for (int x = 0; x < w; x++) if (px[(size_t) y * stride + x] != v->last[(size_t) y * w + x]) {
        l = MIN(l, x), r = MAX(r, x + 1), t = MIN(t, y), b = MAX(b, y + 1);
      }
    if (r <= l) l = t = 0, r = b = 1;
  }
  uint8_t pal[256][3];
  memset(pal, 0, sizeof pal);
  int n = palette(px, stride, w, h, parts ? v->last : 0, pal, 255), hole = n;
  int16_t *map = malloc(32768 * 2);
  if (!map) {
    v->bad = 1;
    return;
  }
  memset(map, 255, 32768 * 2);
  int bits = 2;
  while (1 << bits < n + 1) bits++;
  size_t k = 0;
  for (int y = t; y < b; y++)
    for (int x = l; x < r; x++) {
      uint32_t p = px[(size_t) y * stride + x];
      if (p >> 24 < 128 || parts && v->last[(size_t) y * w + x] == p) {
        v->index[k++] = (uint8_t) hole;
        continue;
      }
      int d = (bayer[y & 7][x & 7] - 31) / 6;
      int cr = CLAMP((int) (p & 255) + d, 0, 255), cg = CLAMP((int) (p >> 8 & 255) + d, 0, 255), cb = CLAMP((int) (p >> 16 & 255) + d, 0, 255);
      int q = cr >> 3 << 10 | cg >> 3 << 5 | cb >> 3;
      if (map[q] < 0) {
        int best = 1 << 30, at = 0;
        cr = (cr & 248) + 4, cg = (cg & 248) + 4, cb = (cb & 248) + 4;
        for (int i = 0; i < n; i++) {
          int dr = cr - pal[i][0], dg = cg - pal[i][1], db = cb - pal[i][2], s = 3 * dr * dr + 4 * dg * dg + 2 * db * db;
          if (s < best) {
            best = s;
            at = i;
          }
        }
        map[q] = (int16_t) at;
      }
      v->index[k++] = (uint8_t) map[q];
    }
  free(map);
  int time = MAX(2, (ticks * 100 + v->fps / 2) / v->fps);
  fputc(0x21, f), fputc(0xf9, f), fputc(4, f), fputc((v->ticks ? 2 : 1) << 2 | 1, f), le(f, time), fputc(hole, f), fputc(0, f);
  fputc(0x2c, f), le(f, l), le(f, t), le(f, r - l), le(f, b - t), fputc(0x80 | (bits - 1), f);
  fwrite(pal, 3, (size_t) 1 << bits, f);
  if (!pack(f, v->index, k, bits)) v->bad = 1;
  for (int y = 0; y < h; y++) memcpy(v->last + (size_t) y * w, px + (size_t) y * stride, (size_t) w * 4);
  v->n++;
}

/* ---- For the outside ---- */

Film *film_open(const char *path, int w, int h, int fps, int gif) {
  Film *v = calloc(1, sizeof *v);
  if (!v) return 0;
  v->gif = gif;
  v->w = gif ? w : w & ~1;
  v->h = gif ? h : h & ~1;
  v->fps = CLAMP(fps, 1, 60);
  v->qp = 23;
  v->f = fopen(path, "wb+");
  int ok = v->f != 0;
  if (gif) {
    v->last = malloc((size_t) w * h * 4);
    v->index = malloc((size_t) w * h + 1);
    ok = ok && v->last && v->index;
    if (ok) {
      fwrite("GIF89a", 1, 6, v->f), le(v->f, w), le(v->f, h), fputc(0x70, v->f), fputc(0, v->f), fputc(0, v->f);
      fputc(0x21, v->f), fputc(0xff, v->f), fputc(11, v->f), fwrite("NETSCAPE2.0", 1, 11, v->f), fputc(3, v->f), fputc(1, v->f), le(v->f, 0), fputc(0, v->f);
    }
  } else {
    v->mw = (v->w + 15) / 16;
    v->mh = (v->h + 15) / 16;
    for (int p = 0; p < 3; p++) {
      size_t n = (size_t) v->mw * v->mh * (p ? 64 : 256);
      v->src[p] = malloc(n);
      v->was[p] = malloc(n);
      v->rec[p] = calloc(1, n);
      v->busy[p] = malloc((size_t) v->mw * v->mh * (p ? 4 : 16));
      ok = ok && v->src[p] && v->was[p] && v->rec[p] && v->busy[p];
    }
    if (ok) {
      heads(v);
      be(v->f, 28, 4), fwrite("ftypisom", 1, 8, v->f), be(v->f, 0x200, 4), fwrite("isomavc1mp42", 1, 12, v->f);
      be(v->f, 0, 4), fwrite("mdat", 1, 4, v->f);
    }
  }
  if (!ok) {
    film_close(v, 0);
    return 0;
  }
  return v;
}

/* ticks: how many times its usual time this picture stays. */
int film_shot(Film *v, const uint32_t *px, int stride, int ticks) {
  if (v->bad) return 0;
  if (v->gif) still(v, px, stride, ticks);
  else {
    colours(v, px, stride);
    shot(v, ticks);
  }
  if (ferror(v->f)) v->bad = 1;
  return !v->bad;
}

int film_close(Film *v, int commit) {
  if (!v) return 0;
  int ok = 0;
  if (v->f) {
    if (commit && !v->bad && v->n) {
      if (v->gif) fputc(0x3b, v->f);
      else {
        long end = ftell(v->f);
        fseek(v->f, 28, SEEK_SET);
        be(v->f, (uint32_t) (end - 28), 4);
        fseek(v->f, end, SEEK_SET);
        index_(v);
      }
      ok = !ferror(v->f) && !v->bad;
    }
    ok = !fclose(v->f) && ok;
  }
  for (int p = 0; p < 3; p++) free(v->src[p]), free(v->was[p]), free(v->rec[p]), free(v->busy[p]);
  free(v->size), free(v->at), free(v->time), free(v->key), free(v->last), free(v->index);
  free(v);
  return ok;
}
