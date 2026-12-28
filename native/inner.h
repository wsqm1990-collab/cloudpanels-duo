/* What the parts of the engine share with each other. */
#ifndef INNER_H
#define INNER_H
#include "brisa.h"
#include <math.h>
#include <stdlib.h>
#include <string.h>

#define MIN(a, b) ((a) < (b) ? (a) : (b))
#define MAX(a, b) ((a) > (b) ? (a) : (b))
#define CLAMP(v, a, b) ((v) < (a) ? (a) : (v) > (b) ? (b) : (v))

enum {
  M_NORMAL, M_MULTIPLY, M_DARKEN, M_BURN, M_LBURN, M_DARKER, M_LIGHTEN, M_SCREEN, M_DODGE, M_ADD, M_LIGHTER,
  M_OVERLAY, M_SOFT, M_HARD, M_VIVID, M_LINEAR, M_PIN, M_MIX, M_DIFFERENCE, M_EXCLUSION, M_SUBTRACT, M_DIVIDE,
  M_HUE, M_SATURATION, M_COLOR, M_LUMINOSITY
};

static inline int d255(int x) {
  x += 128;
  return (x + (x >> 8)) >> 8;
}

/* To 64 bits, in two halves. The helper of the NDK for this asks for registers that the processors without
 * NEON do not have, and it is slower. */
static inline int64_t wide(float x) {
  int32_t h = (int32_t) (x * (1.f / 65536));
  return (int64_t) h * 65536 + (int32_t) (x - h * 65536.f);
}

/* A premultiplied pixel, a / 255 of it. */
static inline uint32_t mul(uint32_t p, uint32_t a) {
  uint32_t rb = (p & 0xff00ff) * a + 0x800080, ga = (p >> 8 & 0xff00ff) * a + 0x800080;
  rb = (rb + (rb >> 8 & 0xff00ff)) >> 8 & 0xff00ff;
  ga = (ga + (ga >> 8 & 0xff00ff)) & 0xff00ff00;
  return rb | ga;
}

static inline uint32_t premul(uint32_t c) {
  return (mul(c | 0xff000000, c >> 24) & 0xffffff) | (c & 0xff000000);
}

void par(int from, int to, int least, void (*f)(void *, int, int), void *c);
Box box(int l, int t, int r, int b);
int empty(Box b);
Box join(Box a, Box b);
Box meet(Box a, Box b);
Box all_of(const Doc *d);
void blend_inside(uint32_t *dst, const uint32_t *src, int n, int opacity, int mode);
void stroke_row(Doc *d, int y, int x0, int x1, uint32_t *row);
void shrink_px(const uint32_t *px, int sw, int sh, uint32_t *out, int w, int h, int stride);
extern const uint8_t bayer[8][8];

static inline uint32_t rnd(uint32_t *s) {
  uint32_t x = *s;
  x ^= x << 13;
  x ^= x >> 17;
  x ^= x << 5;
  return *s = x;
}

/* -1 to 1 */
static inline float wild(uint32_t *s) {
  return (int32_t) rnd(s) / 2147483648.f;
}
#endif
