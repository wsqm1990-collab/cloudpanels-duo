/*
 * The sound, from the rate of the engine to the rate of the tablet. The screen sets the pace of the game, and
 * no two clocks agree: the pitch moves by up to half a percent, which nobody hears, and the sound neither runs
 * out nor piles up.
 */
#include "host.h"
#include <math.h>
#include <string.h>

#define TAPS 16
#define PHASES 64
#define RING 16384 /* a power of two, in pairs of samples */
#define PAST 4096

volatile int mix_dry;

static float bank[PHASES + 1][TAPS];
static float past[2][PAST + TAPS];
static int held;                       /* samples waiting in past */
static double at, base, bend = 1;      /* where the next sample is; how many of the engine for one of the tablet */
static int16_t ring[RING * 2];
static volatile unsigned head, tail;   /* written by the game, read by the sound */
static int goal = 3072, primed;
static float fade;

void mix_start(double from, double to, int want) {
  base = from / to;
  bend = 1;
  at = 0;
  held = TAPS;
  memset(past, 0, sizeof past);
  head = tail = 0;
  primed = 0;
  fade = 0;
  goal = want < 512 ? 512 : want > RING * 3 / 4 ? RING * 3 / 4 : want;
  mix_dry = 0;
  double cut = base > 1 ? 0.92 / base : 0.92;
  for (int p = 0; p <= PHASES; p++) {
    double sum = 0;
    for (int i = 0; i < TAPS; i++) {
      double x = i - (TAPS / 2 - 1) - (double) p / PHASES, a = M_PI * x * cut, w = (x + TAPS / 2.0) / TAPS;
      double s = fabs(a) < 1e-9 ? 1 : sin(a) / a, h = w <= 0 || w >= 1 ? 0 : 0.42 - 0.5 * cos(2 * M_PI * w) + 0.08 * cos(4 * M_PI * w);
      bank[p][i] = (float) (s * h);
      sum += s * h;
    }
    for (int i = 0; i < TAPS; i++) bank[p][i] /= (float) sum;
  }
}

void mix_speed(double k) { bend = k; }

static int waiting(void) { return (int) ((head - tail) & (RING - 1)); }

int mix_full(void) {
  int f = waiting() * 50 / goal;
  return f > 100 ? 100 : f;
}

static int16_t whole(float v) { return (int16_t) (v > 32767 ? 32767 : v < -32768 ? -32768 : (int) lrintf(v)); }

static void drain(void) {
  double k = bend <= 0 ? 1 : bend, lean = (double) (waiting() - goal) / goal;
  double step = base * k * (1 + (lean > 1 ? 1 : lean < -1 ? -1 : lean) * 0.005);
  unsigned h = head;
  int free_ = RING - 1 - waiting();
  while (at + TAPS < held) {
    int i = (int) at;
    float f = (float) (at - i) * PHASES;
    int p = (int) f;
    f -= (float) p;
    const float *a = bank[p], *b = bank[p + 1], *l = past[0] + i, *r = past[1] + i;
    float x = 0, y = 0;
    for (int t = 0; t < TAPS; t++) {
      float c = a[t] + (b[t] - a[t]) * f;
      x += l[t] * c;
      y += r[t] * c;
    }
    at += step;
    if (free_-- <= 0 || bend <= 0) continue; /* too fast to hear it all, or silent */
    ring[h * 2] = whole(x);
    ring[h * 2 + 1] = whole(y);
    h = (h + 1) & (RING - 1);
  }
  __sync_synchronize();
  head = h;
  int gone = (int) at;
  if (gone > held) gone = held;
  held -= gone;
  at -= gone;
  memmove(past[0], past[0] + gone, (size_t) held * sizeof(float));
  memmove(past[1], past[1] + gone, (size_t) held * sizeof(float));
}

void mix_push(const int16_t *lr, size_t n) {
  while (n) {
    int k = PAST + TAPS - held;
    if (k > (int) n) k = (int) n;
    if (k > 1024) k = 1024;
    if (k <= 0) { drain(); if (PAST + TAPS - held <= 0) held = TAPS; continue; }
    for (int i = 0; i < k; i++) {
      past[0][held + i] = lr[2 * i];
      past[1][held + i] = lr[2 * i + 1];
    }
    held += k;
    lr += 2 * k;
    n -= (size_t) k;
    if (held >= 512 || !n) drain();
  }
}

/* It waits to have enough before it starts, and dies away instead of stopping with a click. */
int mix_pull(int16_t *lr, int n) {
  int have = waiting();
  if (!primed && have >= goal) primed = 1;
  if (primed && have < n) {
    primed = 0;
    mix_dry++;
  }
  unsigned t = tail;
  int k = primed ? n : have < n ? have : 0;
  for (int i = 0; i < n; i++) {
    float to = primed ? 1 : 0;
    fade += (to - fade) * 0.02f;
    if (i < k) {
      lr[2 * i] = (int16_t) ((float) ring[t * 2] * fade);
      lr[2 * i + 1] = (int16_t) ((float) ring[t * 2 + 1] * fade);
      t = (t + 1) & (RING - 1);
    } else lr[2 * i] = lr[2 * i + 1] = 0;
  }
  __sync_synchronize();
  tail = t;
  return k;
}
