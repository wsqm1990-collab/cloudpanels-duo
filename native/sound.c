/*
 * The music of each mood, the sound of each place and the effects, for when the tablet reads out loud.
 * All of it is made here, note by note: nothing is read from a file and nothing is downloaded.
 * The recipes are those of the CloudPanels of the iPad, written again for a small processor.
 */
#include <math.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include "sound.h"

#define BLOCK 64
#define VOICES 144
#define TRACKS 6
#define PARTS 8
#define TAU 6.28318530718f

enum { SINE, TRI, SAW, SQUARE, WHITE, BROWN };
enum { OPEN_, LOW, HIGH, BAND };
enum { SFX = TRACKS, BUSES };

/* A value along the time: straight or curved from one point to the next, and then settling on goal. */
typedef struct {
  int n, bent;
  float t[8], v[8], tau, goal;
} Path;

typedef struct {
  int64_t t0, t1;
  int on, bus, wave, filter, parts, square;
  Path gain, freq, cut;
  float q, cap, amp;
  float mul[PARTS], ph[PARTS];
  float ratio, depth, dtau, mph;      /* one wave bends another: bells and metal */
  float vrate, vdepth, vtau, vph;     /* vibrato, in hertz */
  float trate, tdepth, tph;           /* the strength shakes */
  float crate, cdepth;                /* the filter breathes */
  float z[4], g, dark;
  uint32_t rnd;
} Voice;

typedef struct {
  int used, place, name, intensity, next, walker;
  double start, step, stop;
  float level, wet, gain, goal, rate;
  uint32_t rnd;
} Track;

struct Sound {
  int64_t now;
  Voice v[VOICES];
  Track t[TRACKS];
  uint32_t rnd;
  int music, effects;
  float duck, duckTo, squeeze;
  float comb[4][1800], lp[4], pass[2][600];
  int ci[4], pi[2];
};

static const int COMB[4] = {1237, 1381, 1523, 1669}, PASS[2] = {241, 83};
static float SIN[1025];

static float dice(uint32_t *s) {
  uint32_t x = *s;
  x ^= x << 13;
  x ^= x >> 17;
  x ^= x << 5;
  *s = x;
  return x / 4294967296.0f;
}

static uint32_t seeded(const char *s) {
  uint32_t h = 2166136261u;
  while (*s) h = (h ^ (uint8_t) *s++) * 16777619u;
  return h ? h : 1;
}

static float hz(float note) { return 440 * powf(2, (note - 69) / 12); }

static float along(const Path *p, float x) {
  if (x <= p->t[0]) return p->v[0];
  for (int i = 1; i < p->n; i++)
    if (x < p->t[i]) {
      float k = (x - p->t[i - 1]) / (p->t[i] - p->t[i - 1]);
      return p->bent ? p->v[i - 1] * powf(p->v[i] / p->v[i - 1], k) : p->v[i - 1] + (p->v[i] - p->v[i - 1]) * k;
    }
  float last = p->v[p->n - 1];
  return p->tau > 0 ? p->goal + (last - p->goal) * expf(-(x - p->t[p->n - 1]) / p->tau) : last;
}

static Path still(float v) {
  Path p = {1, 0, {0}, {v}, 0, 0};
  return p;
}

static Path slope(float a, float b, float time) {
  Path p = {2, 1, {0, time}, {a, b}, 0, 0};
  return p;
}

/* Up at once, and fading. */
static Path hit(float peak, float decay, float attack) {
  Path p = {2, 0, {0, attack}, {0, peak}, decay / 4, 0};
  return p;
}

static Path held(float peak, float time, float attack, float release) {
  float d = time > attack ? time : attack;
  Path p = {4, 0, {0, attack, d + .0001f, d + release}, {0, peak, peak, 0}, 0, 0};
  return p;
}

/* A voice that starts at t and lasts so many seconds. When all are busy, the oldest one gives its place. */
/* To 64 bits, in two halves: see inner.h. */
static int64_t wide(double x) {
  int32_t h = (int32_t) (x * (1. / 65536));
  return (int64_t) h * 65536 + (int32_t) (x - h * 65536.);
}

static Voice *voice(Sound *s, int bus, double t, float last, int wave) {
  Voice *v = 0;
  for (int i = 0; i < VOICES && !v; i++) if (!s->v[i].on) v = &s->v[i];
  if (!v) {
    v = &s->v[0];
    for (int i = 1; i < VOICES; i++) if (s->v[i].t0 < v->t0) v = &s->v[i];
  }
  memset(v, 0, sizeof *v);
  v->on = 1;
  v->bus = bus;
  v->t0 = wide(t * SOUND_RATE);
  v->t1 = v->t0 + wide(last * SOUND_RATE);
  v->wave = wave;
  v->parts = 1;
  v->mul[0] = 1;
  v->amp = 1;
  v->q = .7f;
  v->rnd = (uint32_t) (dice(&s->rnd) * 4000000000.0f) | 1;
  v->freq = still(440);
  return v;
}

static Voice *tone(Sound *s, int bus, double t, int wave, float f, Path gain, float last) {
  Voice *v = voice(s, bus, t, last, wave);
  v->freq = still(f);
  v->gain = gain;
  return v;
}

/* Several notes in one voice, each one twice and a little out of tune. */
static Voice *choir(Sound *s, int bus, double t, int wave, const float *notes, int n, float detune, Path gain, float level, float last) {
  Voice *v = voice(s, bus, t, last, wave);
  v->freq = still(1);
  v->gain = gain;
  v->parts = 0;
  for (int i = 0; i < n && v->parts + 2 <= PARTS; i++)
    for (int d = -1; d <= 1; d += 2) {
      v->ph[v->parts] = dice(&v->rnd);
      v->mul[v->parts++] = hz(notes[i] + d * detune / 100);
    }
  v->amp = level / (n * 1.4f > 1 ? n * 1.4f : 1);
  return v;
}

static Voice *noise(Sound *s, int bus, double t, int dark, int filter, float f, float q, Path gain, float last) {
  Voice *v = voice(s, bus, t, last, dark ? BROWN : WHITE);
  v->filter = filter;
  v->cut = still(f);
  v->q = q;
  v->gain = gain;
  return v;
}

/* ---- Instruments ---- */

static void pad(Sound *s, int b, double t, float time, const float *notes, int n, float level, float cutoff, int wave, float a) {
  float r = 1.4f, end = time + r + .05f, up = a * 2 < time ? a * 2 : time;
  Voice *v = choir(s, b, t, wave, notes, n, 7, held(1, time, a, r), level, end);
  v->filter = LOW;
  v->q = .5f;
  Path c = {3, 0, {0, up, end}, {cutoff * .6f, cutoff, cutoff * .75f}, 0, 0};
  v->cut = c;
}

static void bass(Sound *s, int b, double t, float time, float note, float level, int wave, float cutoff) {
  Path g = {3, 0, {0, .006f, .02f}, {0, level, level}, 0, 0};
  if (time > .1f) {
    g.t[3] = .02f + (time - .02f) * .4f, g.v[3] = level * .68f;
    g.t[4] = time, g.v[4] = level * .6f;
    g.t[5] = time + .08f, g.v[5] = 0;
    g.n = 6;
  } else {
    g.t[3] = time + .08f, g.v[3] = 0;
    g.n = 4;
  }
  Voice *v = tone(s, b, t, wave, hz(note), g, time + .09f);
  v->filter = LOW;
  v->q = 1.1f;
  Path c = {1, 0, {0}, {cutoff * 2}, .05f, cutoff};
  v->cut = c;
  for (int i = 0; i < g.n; i++) g.v[i] *= .5f;
  tone(s, b, t, SINE, hz(note - 12), g, time + .09f);
}

static void pluck(Sound *s, int b, double t, float note, float level, float decay, int wave, float cutoff) {
  Voice *v = tone(s, b, t, wave, hz(note), hit(level, decay, .004f), decay * 2.2f + .05f);
  v->filter = LOW;
  Path c = {1, 0, {0}, {cutoff}, decay / 2, cutoff * .25f};
  v->cut = c;
}

static Voice *bell(Sound *s, int b, double t, float note, float level, float decay, float ratio, float index) {
  float f = hz(note);
  Voice *v = tone(s, b, t, SINE, f, hit(level, decay, .003f), decay * 1.6f);
  v->ratio = ratio;
  v->depth = f * index;
  v->dtau = decay / 5;
  return v;
}

static void ep(Sound *s, int b, double t, float note, float level) {
  bell(s, b, t, note, level, 2.2f, 1, 1.3f);
  bell(s, b, t, note + 12, level * .25f, 1.2f, 1, .4f);
}

static void brass(Sound *s, int b, double t, float time, const float *notes, int n, float level) {
  Voice *v = choir(s, b, t, SAW, notes, n, 5, held(1, time, .04f, .25f), level, time + .3f);
  v->filter = LOW;
  v->q = 1.6f;
  Path c = {2, 0, {0, .07f}, {420, 2300}, .25f, 1265};
  v->cut = c;
}

static void kick(Sound *s, int b, double t, float level, float f0, float f1, float decay) {
  Voice *v = tone(s, b, t, SINE, f0, hit(level, decay, .002f), decay * 1.5f);
  v->freq = slope(f0, f1, .1f);
  noise(s, b, t, 0, HIGH, 3000, .7f, hit(level * .25f, .012f, .002f), .03f);
}

static void snare(Sound *s, int b, double t, float level) {
  noise(s, b, t, 0, BAND, 1800, .8f, hit(level, .16f, .002f), .25f);
  tone(s, b, t, TRI, 185, hit(level * .5f, .08f, .002f), .15f);
}

static void hat(Sound *s, int b, double t, float level) { noise(s, b, t, 0, HIGH, 7500, .7f, hit(level, .035f, .002f), .08f); }

static void tom(Sound *s, int b, double t, float note, float level) {
  tone(s, b, t, SINE, 100, hit(level, .4f, .002f), .6f)->freq = slope(hz(note) * 1.5f, hz(note), .06f);
}

static void timpani(Sound *s, int b, double t, float note, float level) {
  tone(s, b, t, SINE, 100, hit(level, 1.4f, .002f), 2)->freq = slope(hz(note) * 1.04f, hz(note), .12f);
  noise(s, b, t, 0, LOW, 420, .7f, hit(level * .5f, .06f, .002f), .1f);
}

static void block(Sound *s, int b, double t, float level, float f) {
  noise(s, b, t, 0, BAND, f, 12, hit(level * 3, .045f, .002f), .07f);
  tone(s, b, t, SINE, f, hit(level, .04f, .002f), .08f);
}

static void heart(Sound *s, int b, double t, float level) {
  kick(s, b, t, level, 90, 38, .3f);
  kick(s, b, t + .24, level * .7f, 85, 36, .28f);
}

static void boom(Sound *s, int b, double t, float level) {
  tone(s, b, t, SINE, 50, hit(level, 2.2f, .01f), 3)->freq = slope(58, 26, 1.3f);
  noise(s, b, t, 1, LOW, 160, .7f, hit(level * .6f, 1.6f, .02f), 2.5f);
}

static void riser(Sound *s, int b, double t, float time, float level) {
  Path g = {3, 0, {0, time, time + .05f}, {0, level, 0}, 0, 0};
  noise(s, b, t, 0, BAND, 300, 3, g, time + .1f)->cut = slope(300, 7000, time);
}

static void metal(Sound *s, int b, double t, float level, float f) {
  Voice *v = tone(s, b, t, SINE, f, hit(level, 2.6f, .002f), 3.5f);
  v->ratio = 1.414f;
  v->depth = f * 6;
  v->dtau = .3f;
  v->filter = HIGH;
  v->cut = still(120);
}

static void tremolo(Sound *s, int b, double t, float time, const float *notes, int n, float level) {
  Voice *v = choir(s, b, t, SAW, notes, n, 6, held(level, time, .7f, .8f), 1, time + .9f);
  v->amp = 1;
  v->filter = LOW;
  v->cut = still(3800);
  v->trate = 9;
  v->tdepth = 1;
}

static void drone(Sound *s, int b, double t, float time, const float *notes, int n, float level, float cutoff) {
  Voice *v = choir(s, b, t, SAW, notes, n, 8, held(1, time, 1.5f, 1.5f), level, time + 1.6f);
  v->filter = LOW;
  v->q = .9f;
  v->cut = still(cutoff);
  v->crate = .09f;
  v->cdepth = cutoff * .45f;
}

static void glide(Sound *s, int b, double t, float time, float from, float to, float level) {
  Voice *v = tone(s, b, t, SINE, from, held(level, time, time * .4f, time * .4f), time * 1.5f);
  Path f = {2, 0, {0, time}, {from, to}, 0, 0};
  v->freq = f;
  v->vrate = 5.2f;
  v->vdepth = 7;
}

static Voice *bed(Sound *s, int b, double t, float time, float level, int dark, int filter, float f, float q) {
  return noise(s, b, t, dark, filter, f, q, held(level, time, 1.2f, 1.2f), time + 1.3f);
}

static void swept(Voice *v, float f, float top, float time) {
  Path c = {3, 0, {0, time * .5f, time + 1.3f}, {f, top, f}, 0, 0};
  v->cut = c;
}

static void boing(Sound *s, int b, double t, float level) {
  Voice *v = tone(s, b, t, SINE, 190, hit(level, .6f, .002f), 1);
  v->vrate = 16;
  v->vdepth = 80;
  v->vtau = .2f;
}

/* ---- The music: a recipe for each mood ---- */

enum { MAJOR, MINOR, HARMONIC, PHRYGIAN, MIXOLYDIAN };
static const int8_t SCALE[5][7] = {{0, 2, 4, 5, 7, 9, 11}, {0, 2, 3, 5, 7, 8, 10}, {0, 2, 3, 5, 7, 8, 11}, {0, 1, 3, 5, 7, 8, 10}, {0, 2, 4, 5, 7, 9, 10}};
static const char *const MOODS[] = {"calm", "happy", "funny", "romantic", "sad", "mystery", "tense", "action", "scary", "heroic"};
static const struct {
  float bpm;
  int root, scale, chords[4], many, bars;
  float level, wet;
} SONG[10] = {
  {72, 62, MAJOR, {0, 5, 3, 4}, 4, 2, .9f, .5f},     {112, 55, MAJOR, {0, 4, 5, 3}, 4, 1, .9f, .25f}, {124, 53, MAJOR, {0, 3, 4, 0}, 4, 1, 2.2f, .15f},
  {66, 51, MAJOR, {0, 5, 1, 4}, 4, 2, 1.12f, .5f},   {60, 57, MINOR, {0, 5, 2, 6}, 4, 2, .95f, .55f}, {84, 49, HARMONIC, {0, 5, 3, 4}, 4, 2, 1.5f, .6f},
  {92, 50, PHRYGIAN, {0, 1, 0, 6}, 4, 2, .7f, .35f}, {140, 52, MINOR, {0, 5, 6, 0}, 4, 1, .53f, .2f}, {60, 50, PHRYGIAN, {0}, 1, 2, 1.2f, .7f},
  {100, 48, MIXOLYDIAN, {0, 6, 3, 0}, 4, 1, .67f, .3f}};

static float wander(Track *k, const float *l, int n) {
  k->walker += dice(&k->rnd) < .5f ? -1 : 1;
  k->walker = k->walker < 0 ? 0 : k->walker >= n ? n - 1 : k->walker;
  return l[k->walker];
}

static void sing(Sound *s, int b, Track *k, double t) {
  int pos = k->next % 16, bar = k->next / 16, bars = SONG[k->name].bars, root = SONG[k->name].root, x = k->intensity, first = pos == 0 && bar % bars == 0;
  int degree = SONG[k->name].chords[bar / bars % SONG[k->name].many];
  float step = (float) k->step, beat = step * 4, whole = beat * 4, all = whole * bars;
  /* c[i]: the chord two octaves lower, one lower, where it is, one and two higher. */
  float at[5][4], (*c)[4] = at + 2, two[3];
  for (int o = -2; o <= 2; o++)
    for (int i = 0; i < 4; i++) {
      int d = degree + i * 2;
      c[o][i] = root + o * 12 + 12 * (d / 7) + SCALE[SONG[k->name].scale][d % 7];
    }
#define R dice(&k->rnd)
#define PICK(l, n) (l)[(int) (R * (n)) % (n)]
  switch (k->name) {
    case 0:
      if (first) pad(s, b, t, all, c[-1], 3, .13f, 1300, TRI, 1.2f);
      if (pos % 8 == 0 && R < .6f) bell(s, b, t, PICK(c[1], 3), .035f, 2.6f, 3.5f, 2);
      if (x >= 2 && pos % 2 == 0) pluck(s, b, t, c[0][pos / 2 % 3], .022f, .5f, TRI, 3200);
      if (x >= 3 && pos == 0) bass(s, b, t, beat * 3.5f, c[-2][0], .09f, TRI, 500);
      break;
    case 1:
      if (pos % 2 == 0) pluck(s, b, t, c[1][(int[]) {0, 1, 2, 1}[pos / 2 % 4]], .045f, .25f, TRI, 3200);
      if (pos == 0 || pos == 8) bass(s, b, t, beat * .8f, c[-1][0], .12f, TRI, 900);
      if (pos == 6 || pos == 14) bass(s, b, t, beat * .5f, c[-1][2] - 12, .09f, TRI, 900);
      if (pos % 4 == 2) hat(s, b, t, .022f);
      if (x >= 2) {
        if (pos == 0 || pos == 8) kick(s, b, t, .22f, 140, 42, .42f);
        if (pos == 4 || pos == 12) snare(s, b, t, .06f);
      }
      if (first) pad(s, b, t, whole, c[0], 3, .045f, 1600, SAW, .9f);
      if (x >= 3 && pos % 4 == 0 && R < .7f) bell(s, b, t, PICK(c[2], 3), .028f, 1.2f, 3.5f, 2);
      break;
    case 2:
      if (pos % 4 == 0) pluck(s, b, t, pos % 8 == 0 ? c[-1][0] : c[-1][2] - 12, .1f, .18f, SQUARE, 900);
      if (pos % 2 == 0 && R < .65f) bell(s, b, t, wander(k, c[1], 3), .04f, .35f, 4, .8f);
      if (pos % 4 == 2) block(s, b, t, .045f, pos == 6 ? 1500 : 1100);
      if (x >= 2 && pos == 12 && R < .5f) boing(s, b, t, .05f);
      break;
    case 3:
      if (first) {
        pad(s, b, t, all, c[-1], 4, .1f, 1100, TRI, 1.4f);
        for (int i = 0; i < 4; i++) ep(s, b, t + i * step * 2, c[0][i], .035f);
      } else if (pos % 4 == 0 && R < .45f) ep(s, b, t, wander(k, c[1], 4), .03f);
      if (x >= 2 && pos == 8) bass(s, b, t, beat * 3.5f, c[-2][0], .08f, SINE, 400);
      break;
    case 4:
      if (first) pad(s, b, t, all, c[-1], 3, .12f, 950, SAW, 1.6f);
      if (pos % 4 == 0 && R < .55f) ep(s, b, t, wander(k, c[1], 3), .04f);
      if (x >= 2 && first) bass(s, b, t, all - beat, c[-2][0], .08f, SINE, 300);
      if (x >= 3 && pos == 8) {
        two[0] = c[-1][0] - 12;
        pad(s, b, t, whole, two, 1, .07f, 600, SAW, .6f);
      }
      break;
    case 5: {
      static const int8_t FIGURE[6] = {0, 3, 7, 11, 7, 3}, HIGHER[3] = {0, 3, 7};
      float r = c[1][0];
      if (pos % 2 == 0) {
        float n = r + FIGURE[pos / 2 % 6];
        pluck(s, b, t, n, .03f, .4f, TRI, 3200);
        pluck(s, b, t + step * 3, n, .012f, .4f, TRI, 3200);
      }
      if (first) pad(s, b, t, all, c[-1], 3, .08f, 750, SAW, 1.5f);
      if (pos == 0 && R < .35f) bell(s, b, t, r + 24 + PICK(HIGHER, 3), .02f, 3, 3.5f, 2);
      if (x >= 2 && pos % 4 == 0) kick(s, b, t, .1f, 70, 38, .5f);
      break;
    }
    case 6:
      if (first) drone(s, b, t, all, (float[]) {root - 12, root - 5}, 2, .11f, 420);
      if (pos == 0 || x >= 2 && pos == 8 || x >= 3 && pos % 4 == 0) heart(s, b, t, .28f);
      if (x >= 2 && first) tremolo(s, b, t, all, (float[]) {root + 24, root + 25}, 2, .022f);
      if (x >= 3 && pos % 2 == 0) bass(s, b, t, step * 1.6f, root - 12, .08f, SAW, 380);
      if (x >= 2 && pos == 0 && bar % 4 == 0) boom(s, b, t, .2f);
      if (x >= 3 && pos == 0 && bar % 8 == 7) riser(s, b, t, whole, .05f);
      break;
    case 7:
      if (x >= 3 || pos % 2 == 0) bass(s, b, t, step * .9f, c[-1][0] + (pos % 4 == 2 ? 12 : 0), .11f, SAW, 950);
      if (pos == 0 || pos == 8 || x >= 2 && (pos == 7 || pos == 10)) kick(s, b, t, .34f, 140, 42, .42f);
      if (x >= 2 && (pos == 4 || pos == 12)) snare(s, b, t, .15f);
      if (x >= 2 && (x >= 3 || pos % 2 == 0)) hat(s, b, t, pos % 4 == 2 ? .028f : .016f);
      if (x >= 2 && pos == 0) brass(s, b, t, step * 3, c[0], 3, .07f);
      if (x >= 3 && pos == 6) brass(s, b, t, step * 2, c[0], 3, .055f);
      if (x >= 3 && bar % 4 == 3 && pos >= 12) tom(s, b, t, root - 12 - (pos - 12) * 3, .2f);
      if (first && x >= 2) pad(s, b, t, whole, c[-1], 3, .045f, 1400, SAW, .3f);
      break;
    case 8:
      if (first) {
        drone(s, b, t, all, (float[]) {root - 24, root - 23, root - 18}, 3, .1f, 320);
        swept(bed(s, b, t, all, .025f, 0, LOW, 420, .8f), 420, 900, all);
      }
      if (pos == 0 && R < (x >= 2 ? .5f : .3f)) metal(s, b, t + R * beat * 2, .05f, 210);
      if (first && R < .5f) glide(s, b, t + beat, beat * 5, hz(root + 36), hz(root + 36 + (R < .5f ? -1 : 1)), .012f);
      if (x >= 3 && pos == 0 && bar % 4 == 2) boom(s, b, t, .25f);
      break;
    default:
      if (pos == 0 || pos == 8) brass(s, b, t, beat * 1.7f, c[0], 3, .07f);
      if (pos == 0) timpani(s, b, t, c[-1][0], .28f);
      if (pos == 8) timpani(s, b, t, c[-1][2] - 12, .2f);
      if (x >= 2 && (pos == 12 || pos == 14 || pos == 15)) snare(s, b, t, .06f);
      if (first) pad(s, b, t, whole, c[-1], 3, .06f, 1500, SAW, .9f);
      if (x >= 3 && pos % 4 == 0) bell(s, b, t, wander(k, c[2], 3), .025f, 1.4f, 3.5f, 2);
      break;
  }
}

/* ---- The effects: what the big letters say ---- */

static const char *const EFFECTS[] = {"explosion", "punch", "slash", "gunshot", "gunfire", "laser", "zap", "whoosh", "web", "crash", "glass", "thud", "footsteps", "knock", "door", "metal", "thunder", "splash", "roar", "alarm", "beep", "ring", "engine", "screech", "magic", "boing", "pop", "snap", "heartbeat", "fire", "rumble", "crunch"};

static Voice *burst(Sound *s, int b, double t, float peak, float decay, int filter, float f, float q, int dark) { return noise(s, b, t, dark, filter, f, q, hit(peak, decay, .002f), decay * 2 + .05f); }

static Voice *fall(Sound *s, int b, double t, int wave, float f0, float f1, float time, float peak, float decay) {
  Voice *v = tone(s, b, t, wave, f0, hit(peak, decay, .002f), decay * 2 + time);
  v->freq = slope(f0, f1, time);
  return v;
}

static Voice *hum(Sound *s, int b, double t, int wave, float f, float level, float time, float attack, float release) { return tone(s, b, t, wave, f, held(level, time, attack, release), time + release + .05f); }

static float effect(Sound *s, int b, int which, double t, float k) {
  uint32_t *r = &s->rnd;
  Voice *v;
  switch (which) {
    case 0:
      v = burst(s, b, t, .9f * k, 2, LOW, 7000, .6f, 0);
      v->cut.tau = .35f;
      v->cut.goal = 180;
      burst(s, b, t, .8f * k, 2.8f, LOW, 300, .7f, 1);
      fall(s, b, t, SINE, 72, 28, .9f, .9f * k, 1.3f);
      return 2.6f;
    case 1:
      fall(s, b, t, SINE, 150, 55, .07f, .9f * k, .16f);
      burst(s, b, t, .6f * k, .05f, BAND, 1100, 1.2f, 0);
      burst(s, b, t, .25f * k, .02f, HIGH, 3000, .7f, 0);
      return .3f;
    case 2:
      k *= 1.4f;
      burst(s, b, t, .35f * k, .15f, BAND, 1500, 1.4f, 0)->cut = slope(1500, 6000, .12f);
      bell(s, b, t + .05, 98, .12f * k, .9f, 2.01f, 1.5f);
      return .7f;
    case 3:
      burst(s, b, t, k, .1f, HIGH, 500, .7f, 0);
      fall(s, b, t, SINE, 110, 45, .1f, .7f * k, .15f);
      burst(s, b, t, .3f * k, .35f, LOW, 1200, .7f, 0);
      return .9f;
    case 4:
      for (int i = 0; i < 7; i++) {
        double at = t + i * .085 + dice(r) * .01;
        burst(s, b, at, .6f * k, .07f, HIGH, 600, .7f, 0);
        fall(s, b, at, SINE, 120, 50, .06f, .4f * k, .08f);
      }
      return 1;
    case 5:
      k *= 1.3f;
      for (int i = 0; i < 2; i++) {
        v = tone(s, b, t, i ? SQUARE : SAW, 1600, hit(.22f * k, .25f, .002f), .5f);
        v->freq = slope(1600 + i * 70, 180, .22f);
        v->filter = BAND;
        v->cut = still(1200);
      }
      return .35f;
    case 6:
      k *= 1.3f;
      v = hum(s, b, t, SAW, 120, .25f * k, .5f, .01f, .08f);
      v->vrate = 37;
      v->vdepth = 300;
      v->square = 1;
      v->filter = BAND;
      v->cut = still(1800);
      v->q = 1;
      for (int i = 0; i < 6; i++) burst(s, b, t + dice(r) * .5, .2f * k, .015f, HIGH, 2500, .7f, 0);
      return .6f;
    case 7: {
      k *= 1.4f;
      Path g = {3, 0, {0, .2f, .55f}, {0, .5f * k, 0}, 0, 0}, c = {3, 1, {0, .25f, .55f}, {250, 2600, 500}, 0, 0};
      noise(s, b, t, 0, BAND, 250, 1.8f, g, .6f)->cut = c;
      return .6f;
    }
    case 8:
      k *= 2;
      burst(s, b, t, .4f * k, .08f, BAND, 5000, 2.5f, 0)->cut = slope(5000, 1200, .1f);
      fall(s, b, t, SINE, 2400, 700, .07f, .08f * k, .06f);
      return .2f;
    case 9:
      for (int i = 0; i < 4; i++) burst(s, b, t + (float[]) {0, .04f, .1f, .19f}[i], (float[]) {.7f, .5f, .4f, .3f}[i] * k, .25f, BAND, 2000 + dice(r) * 2000, .8f, 0);
      fall(s, b, t, SINE, 100, 44, .1f, .6f * k, .22f);
      for (int i = 0; i < 6; i++) bell(s, b, t + .05 + dice(r) * .5, 100 + (int) (dice(r) * 14), .03f * k, .25f, 1.5f, 1);
      return 1.2f;
    case 10:
      burst(s, b, t, .45f * k, .3f, HIGH, 4500, .7f, 0);
      for (int i = 0; i < 10; i++) fall(s, b, t + dice(r) * .6, SINE, 3000 + dice(r) * 4500, 2800, .02f, .04f * k, .25f);
      return 1;
    case 12:
      k *= 1.3f;
      for (int i = 0; i < 3; i++) {
        burst(s, b, t + i * .38, .3f * k, .04f, LOW, 1100, .7f, 0);
        fall(s, b, t + i * .38, SINE, 120, 60, .05f, .25f * k, .07f);
      }
      return 1.1f;
    case 13:
      k *= 1.3f;
      for (int i = 0; i < 3; i++) {
        burst(s, b, t + i * .17, .5f * k, .03f, BAND, 800, 5, 0);
        fall(s, b, t + i * .17, SINE, 210, 170, .03f, .3f * k, .05f);
      }
      return .6f;
    case 14:
      burst(s, b, t, .3f * k, .01f, HIGH, 3000, .7f, 0);
      fall(s, b, t + .03, SINE, 100, 44, .1f, k, .22f);
      burst(s, b, t + .03, .4f * k, .3f, LOW, 400, .7f, 1);
      return .7f;
    case 15:
      metal(s, b, t, .25f * k, 330);
      burst(s, b, t, .3f * k, .03f, HIGH, 2000, .7f, 0);
      return 1.6f;
    case 16:
      burst(s, b, t, .5f * k, .2f, HIGH, 1200, .7f, 0);
      for (int i = 0; i < 3; i++) {
        float at = (float[]) {.1f, .6f, 1.3f}[i];
        burst(s, b, t + at, .8f * (1 - at / 3) * k, (float[]) {1.2f, 1.6f, 2}[i], LOW, 220, .7f, 1);
      }
      fall(s, b, t, SINE, 45, 38, 1, .4f * k, 2.5f);
      return 3.2f;
    case 17:
      k *= 1.3f;
      burst(s, b, t, .6f * k, .5f, BAND, 600, 1, 0)->cut = slope(600, 2200, .25f);
      for (int i = 0; i < 8; i++) fall(s, b, t + dice(r) * .7, SINE, 700 + dice(r) * 1500, 400, .04f, .05f * k, .05f);
      return .9f;
    case 18:
      for (int i = 0; i < 2; i++) {
        v = hum(s, b, t, SAW, i ? 117 : 78, .45f * k, .6f, .25f, .8f);
        v->vrate = 6;
        v->vdepth = 6;
        v->filter = LOW;
        v->cut = still(900);
        v->q = .8f;
      }
      burst(s, b, t, .25f * k, .9f, BAND, 420, .8f, 0);
      return 1.5f;
    case 19:
      k *= 1.8f;
      v = hum(s, b, t, TRI, 680, .12f * k, 1.6f, .05f, .2f);
      v->vrate = 1 / .6f;
      v->vdepth = 110;
      v->square = 1;
      v->freq = still(790);
      return 1.9f;
    case 20:
      for (int i = 0; i < 2; i++) hum(s, b, t + i * .21, SINE, 1050, .14f * k * 1.6f, .11f, .005f, .01f);
      return .4f;
    case 21:
      for (int i = 0; i < 4; i++) {
        v = hum(s, b, t + i / 2 * .65, SINE, i % 2 ? 1580 : 1250, .08f * k * 1.6f, .45f, .01f, .03f);
        v->trate = 18;
        v->tdepth = 1;
      }
      return 1.2f;
    case 22:
      for (int i = 0; i < 2; i++) {
        float f = i ? 96 : 48;
        v = hum(s, b, t, SAW, f, .3f * k, 1.1f, .15f, .4f);
        Path p = {3, 1, {0, .8f, 1.4f}, {f, f * 2, f * 1.7f}, 0, 0}, c = {2, 0, {0, .8f}, {500, 1200}, 0, 0};
        v->freq = p;
        v->filter = LOW;
        v->q = 1;
        v->cut = c;
        v->trate = 24;
        v->tdepth = .6f;
      }
      return 1.6f;
    case 23: {
      k *= 2;
      Path p = {2, 0, {0, 1}, {1900, 1500}, 0, 0};
      v = hum(s, b, t, SAW, 1900, .18f * k, .8f, .03f, .25f);
      v->freq = p;
      v->vrate = 9;
      v->vdepth = 30;
      v->filter = BAND;
      v->cut = still(2400);
      v->q = 5;
      burst(s, b, t, .15f * k, .8f, BAND, 3000, 1, 0);
      return 1.1f;
    }
    case 24:
      k *= 1.4f;
      for (int i = 0; i < 10; i++) bell(s, b, t + i * .055, 84 + (int[]) {0, 2, 4, 7, 9, 12, 14, 16, 19, 21}[i], .045f * k, 1.2f, 3.5f, 2);
      noise(s, b, t, 0, HIGH, 6000, .7f, held(.05f * k, .8f, .3f, .4f), 1.3f);
      return 1.4f;
    case 25: boing(s, b, t, .3f * k); return .8f;
    case 26: fall(s, b, t, SINE, 700, 180, .05f, .45f * k, .06f); return .15f;
    case 27:
      burst(s, b, t, .6f * k, .012f, HIGH, 2500, .7f, 0);
      burst(s, b, t, .3f * k, .03f, BAND, 1500, .7f, 0);
      return .12f;
    case 28:
      heart(s, b, t, .6f * k);
      heart(s, b, t + .75, .6f * k);
      return 1.5f;
    case 29:
      burst(s, b, t, .5f * k, 1.1f, LOW, 250, .7f, 0)->cut = slope(250, 2200, .35f);
      for (int i = 0; i < 14; i++) burst(s, b, t + dice(r), .1f * k, .015f, HIGH, 2000, .7f, 0);
      return 1.3f;
    case 30:
      noise(s, b, t, 1, LOW, 160, .7f, held(.7f * k, .8f, .4f, 1.6f), 3);
      fall(s, b, t, SINE, 40, 36, 2, .35f * k, 2);
      return 2.4f;
    case 31:
      for (int i = 0; i < 5; i++) burst(s, b, t + i * .045, .4f * k, .04f, BAND, 1200 + dice(r) * 2000, 1, 0);
      fall(s, b, t, SINE, 100, 44, .1f, .5f * k, .22f);
      return .4f;
    default:
      if (which != 11) k *= .6f;
      fall(s, b, t, SINE, 100, 44, .1f, .9f * k, .22f);
      burst(s, b, t, .35f * k, .06f, LOW, 600, .7f, 0);
      return .35f;
  }
}

/* ---- The places: rain, wind, a city at night ---- */

static const char *const PLACES[] = {"city", "night", "rain", "storm", "wind", "indoors", "fire", "water", "forest", "space"};
static const float LOUD[10] = {1, 2.5f, .5f, .35f, 1.4f, 1.7f, 1.25f, 1.4f, 2.5f, .8f};

static void surround(Sound *s, int b, Track *k, double t) {
  int first = k->next % 32 == 0;
  float part = 8, step = .25f;
  Voice *v;
  switch (k->name) {
    case 0:
      if (first) {
        bed(s, b, t, part, .05f, 1, LOW, 260, .7f);
        bed(s, b, t, part, .012f, 0, BAND, 750, .5f);
      }
      if (R < .02f) {
        Path g = {3, 0, {0, 1.5f, 3}, {0, .02f, 0}, 0, 0}, c = {3, 0, {0, 1.5f, 3}, {380, 900, 380}, 0, 0};
        noise(s, b, t, 0, BAND, 380, .8f, g, 3.1f)->cut = c;
      }
      if (R < .004f) {
        v = tone(s, b, t, TRI, 800, held(.005f, 3.5f, 1, 1), 4.7f);
        v->vrate = 1;
        v->vdepth = 100;
        v->filter = LOW;
        v->cut = still(1500);
      }
      break;
    case 1:
      if (first) bed(s, b, t, part, .012f, 0, BAND, 500, .7f);
      if (R < .45f) {
        double at = t + R * .2;
        float f = 4400 + R * 400;
        for (int i = 0; i < 3; i++) hum(s, b, at + i * .045, SINE, f, .005f, .022f, .004f, .006f);
      }
      break;
    case 2:
    case 3:
      if (first) {
        bed(s, b, t, part, k->name == 2 ? .055f : .085f, 0, HIGH, k->name == 2 ? 1000 : 900, .7f)->cap = k->name == 2 ? 6500 : 6000;
        bed(s, b, t, part, k->name == 2 ? .03f : .05f, 1, LOW, k->name == 2 ? 380 : 320, .7f);
      }
      if (k->name == 2) {
        for (int i = 0; i < 3; i++)
          if (R < .6f) {
            v = tone(s, b, t + R * step, SINE, 2500, hit(.006f, .02f, .002f), .06f);
            v->freq = slope(2500 + R * 2500, 1500, .02f);
          }
      } else if (R < .012f) effect(s, b, 16, t, .55f);
      break;
    case 4:
      if (first) swept(bed(s, b, t, part, .05f, 0, BAND, 420, 1.1f), 420, 950, part);
      break;
    case 5:
      if (first) bed(s, b, t, part, .022f, 1, LOW, 180, .7f);
      break;
    case 6:
      if (first) bed(s, b, t, part, .04f, 1, LOW, 350, .7f);
      for (int i = 1 + (int) (R * 3); i > 0; i--) noise(s, b, t + R * step, 0, HIGH, 2000, .7f, hit(.015f + R * .03f, .015f + R * .02f, .002f), .06f);
      break;
    case 7:
      if (first) {
        Path g = {5, 0, {0, .3f, part * .45f, part + 1, part + 1.3f}, {0, .018f, .06f, .018f, 0}, 0, 0}, c = {3, 0, {0, part * .45f, part + 1}, {350, 1400, 350}, 0, 0};
        noise(s, b, t, 0, LOW, 350, .7f, g, part + 1.4f)->cut = c;
      }
      break;
    case 8:
      if (first) bed(s, b, t, part, .012f, 0, BAND, 600, .6f);
      if (R < .08f)
        for (int i = 2 + (int) (R * 3); i > 0; i--) {
          v = hum(s, b, t + i * .11, SINE, 3000, .008f, .06f, .01f, .02f);
          v->freq = slope(2600 + R * 600, 3800 + R * 600, .07f);
        }
      break;
    default:
      if (first) {
        tone(s, b, t, SINE, 55, held(.018f, part, 1.2f, 1.2f), part + 1.3f);
        tone(s, b, t, SINE, 110, held(.009f, part, 1.2f, 1.2f), part + 1.3f);
        bed(s, b, t, part, .018f, 1, LOW, 130, .7f);
      }
      if (R < .03f) hum(s, b, t, SINE, 1300, .005f, .08f, .005f, .02f);
      break;
  }
}
#undef R
#undef PICK

/* ---- Putting it together ---- */

static int named(const char *const *l, int n, const char *name) {
  for (int i = 0; name && i < n; i++) if (!strcmp(l[i], name)) return i;
  return -1;
}

Sound *sound_new(void) {
  Sound *s = calloc(1, sizeof *s);
  if (!s) return 0;
  for (int i = 0; i <= 1024; i++) SIN[i] = sinf(i * TAU / 1024);
  s->rnd = seeded("noise");
  s->music = s->effects = 1;
  s->duck = s->duckTo = 1;
  s->squeeze = 1;
  return s;
}

void sound_free(Sound *s) { free(s); }

static double seconds(const Sound *s) { return ((int32_t) (s->now >> 16) * 65536. + (int32_t) (s->now & 65535)) / SOUND_RATE; }

static void fade(Sound *s, Track *k, float time) {
  if (!k->used || k->stop > 0) return;
  k->goal = 0;
  k->rate = 3 / time;
  k->stop = seconds(s) + time;
}

static void begin(Sound *s, int place, int name, int intensity, float in) {
  Track *k = 0;
  for (int i = 0; i < TRACKS && !k; i++) if (!s->t[i].used) k = &s->t[i];
  if (!k) return;
  memset(k, 0, sizeof *k);
  k->used = 1;
  k->place = place;
  k->name = name;
  k->intensity = intensity;
  k->start = seconds(s) + .05;
  k->step = place ? .25 : 60 / SONG[name].bpm / 4;
  k->level = place ? LOUD[name] : SONG[name].level;
  k->wet = place ? 0 : SONG[name].wet;
  k->goal = 1;
  k->rate = 2.2f / in;
  k->rnd = seeded(place ? PLACES[name] : MOODS[name]);
}

void sound_scene(Sound *s, const char *mood, int intensity, const char *place) {
  int m = s->music ? named(MOODS, 10, mood) : -1, p = s->effects ? named(PLACES, 10, place) : -1, same = 0;
  intensity = intensity < 1 ? 1 : intensity > 3 ? 3 : intensity;
  int sudden = m == 7 || m == 8;
  for (int i = 0; i < TRACKS; i++) {
    Track *k = &s->t[i];
    if (!k->used || k->stop > 0) continue;
    if (k->name == (k->place ? p : m)) {
      k->intensity = intensity;
      same |= k->place ? 2 : 1;
    } else fade(s, k, k->place ? 2.5f : sudden ? .9f : 2.4f);
  }
  if (m >= 0 && !(same & 1)) begin(s, 0, m, intensity, sudden ? .35f : 2);
  if (p >= 0 && !(same & 2)) begin(s, 1, p, intensity, 2.5f);
}

void sound_set(Sound *s, int music, int effects) {
  s->music = music;
  s->effects = effects;
}

float sound_play(Sound *s, const char *name, int intensity) {
  if (!s->effects) return 0;
  int n = named(EFFECTS, 32, name);
  return effect(s, SFX, n < 0 ? 99 : n, seconds(s) + .01, .7f + .15f * (intensity < 1 ? 1 : intensity > 3 ? 3 : intensity));
}

void sound_duck(Sound *s, int on) { s->duckTo = on ? 0 : 1; }

void sound_stop(Sound *s, float time) {
  for (int i = 0; i < TRACKS; i++) fade(s, &s->t[i], time);
  s->duckTo = 1;
}

int sound_busy(const Sound *s) {
  for (int i = 0; i < VOICES; i++) if (s->v[i].on) return 1;
  for (int i = 0; i < TRACKS; i++) if (s->t[i].used) return 1;
  return 0;
}

static inline float sine(float p) {
  float x = (p - floorf(p)) * 1024;
  int i = (int) x;
  return SIN[i] + (SIN[i + 1] - SIN[i]) * (x - i);
}

/* Rounds the corners of a saw or a square, which would whistle at this rate. */
static inline float blep(float p, float d) {
  if (p < d) {
    p /= d;
    return p + p - p * p - 1;
  }
  if (p > 1 - d) {
    p = (p - 1) / d;
    return p * p + p + p + 1;
  }
  return 0;
}

static void coef(int kind, float f, float q, float *c) {
  f = f < 20 ? 20 : f > SOUND_RATE * .46f ? SOUND_RATE * .46f : f;
  float w = f / SOUND_RATE, sn = sine(w), cs = sine(w + .25f), a = kind == BAND ? sn / (2 * q) : sn / (2 * powf(10, q / 20)), n = 1 / (1 + a);
  if (kind == LOW) c[0] = c[2] = (1 - cs) / 2 * n, c[1] = (1 - cs) * n;
  else if (kind == HIGH) c[0] = c[2] = (1 + cs) / 2 * n, c[1] = -(1 + cs) * n;
  else c[0] = a * n, c[1] = 0, c[2] = -a * n;
  c[3] = -2 * cs * n;
  c[4] = (1 - a) * n;
}

static inline float pass(const float *c, float *z, float x) {
  float y = c[0] * x + z[0];
  z[0] = c[1] * x - c[3] * y + z[1];
  z[1] = c[2] * x - c[4] * y;
  return y;
}

static void speak(Voice *v, int64_t now, float *out) {
  float x[BLOCK], age = (int32_t) (now - v->t0) / (float) SOUND_RATE, half = age + BLOCK * .5f / SOUND_RATE, dt = BLOCK / (float) SOUND_RATE;
  if (age < 0) age = half = 0;
  float g1 = along(&v->gain, age + dt) * v->amp, f = along(&v->freq, half);
  if (v->trate > 0) {
    v->tph += v->trate * dt;
    g1 *= 1 - v->tdepth * (.5f - .5f * sine(v->tph));
  }
  if (v->wave == WHITE)
    for (int i = 0; i < BLOCK; i++) x[i] = (dice(&v->rnd) * 2 - 1) * .75f;
  else if (v->wave == BROWN)
    for (int i = 0; i < BLOCK; i++) {
      v->dark = (v->dark + .04f * (dice(&v->rnd) * 2 - 1)) / 1.04f;
      x[i] = v->dark * 3;
    }
  else {
    if (v->vrate > 0) {
      v->vph += v->vrate * dt;
      float w = sine(v->vph);
      f += (v->square ? w >= 0 ? 1 : -1 : w) * v->vdepth * (v->vtau > 0 ? expf(-age / v->vtau) : 1);
    }
    memset(x, 0, sizeof x);
    float bend = v->ratio > 0 ? v->depth * expf(-age / v->dtau) / SOUND_RATE : 0, md = f * v->ratio / SOUND_RATE;
    for (int j = 0; j < v->parts; j++) {
      float d = f * v->mul[j] / SOUND_RATE, p = v->ph[j];
      if (d <= 0 || d >= .5f) continue;
      if (v->wave == SINE && v->ratio > 0)
        for (int i = 0; i < BLOCK; i++) {
          x[i] += sine(p);
          v->mph += md;
          v->mph -= floorf(v->mph);
          p += d + bend * sine(v->mph);
          p -= floorf(p);
        }
      else
        for (int i = 0; i < BLOCK; i++) {
          x[i] += v->wave == SINE ? sine(p) : v->wave == TRI ? 4 * fabsf(p - .5f) - 1 : v->wave == SAW ? 2 * p - 1 - blep(p, d) : (p < .5f ? 1 : -1) + blep(p, d) - blep(p < .5f ? p + .5f : p - .5f, d);
          p += d;
          if (p >= 1) p -= 1;
        }
      v->ph[j] = p;
    }
  }
  if (v->filter) {
    float c[5], cut = along(&v->cut, half);
    if (v->crate > 0) cut += v->cdepth * sine(half * v->crate);
    coef(v->filter, cut, v->q, c);
    for (int i = 0; i < BLOCK; i++) x[i] = pass(c, v->z, x[i]);
    if (v->cap > 0) {
      coef(LOW, v->cap, .7f, c);
      for (int i = 0; i < BLOCK; i++) x[i] = pass(c, v->z + 2, x[i]);
    }
  }
  float g = v->g, dg = (g1 - g) / BLOCK;
  for (int i = 0; i < BLOCK; i++) {
    out[i] += x[i] * g;
    g += dg;
  }
  v->g = g1;
}

/* How loud the music, the places and the effects are among themselves, as in the original. */
#define MUSIC_ .55f
#define PLACE_ .75f
#define EFFECT_ .75f

static void turn(Sound *s, float *to) {
  static const float GAIN = 1.9f;
  float bus[BUSES][BLOCK], wet[BLOCK] = {0};
  int live[BUSES] = {0};
  double now = seconds(s), ahead = now + .06;
  for (int i = 0; i < TRACKS; i++) {
    Track *k = &s->t[i];
    if (!k->used) continue;
    if (k->stop > 0 && now > k->stop + 4) {
      k->used = 0;
      continue;
    }
    for (double t; (t = k->start + k->next * k->step) < ahead && !(k->stop > 0 && t >= k->stop); k->next++)
      if (k->place) surround(s, i, k, t);
      else sing(s, i, k, t);
  }
  for (int i = 0; i < VOICES; i++) {
    Voice *v = &s->v[i];
    if (!v->on || v->t0 >= s->now + BLOCK) continue;
    if (v->t1 <= s->now) {
      v->on = 0;
      continue;
    }
    if (!live[v->bus]) memset(bus[v->bus], 0, sizeof bus[0]), live[v->bus] = 1;
    speak(v, s->now, bus[v->bus]);
  }
  float dt = BLOCK / (float) SOUND_RATE;
  s->duck += (s->duckTo - s->duck) * (1 - expf(-dt / (s->duckTo < s->duck ? .08f : .4f)));
  memset(to, 0, sizeof(float) * BLOCK);
  for (int i = 0; i < TRACKS; i++) {
    Track *k = &s->t[i];
    if (!k->used) continue;
    float g = k->gain;
    k->gain += (k->goal - k->gain) * (1 - expf(-dt * k->rate));
    if (!live[i]) continue;
    float low = k->place ? .7f : .42f, l = k->level * (k->place ? PLACE_ : MUSIC_) * (low + (1 - low) * s->duck), dg = (k->gain - g) / BLOCK;
    for (int j = 0; j < BLOCK; j++, g += dg) {
      float x = bus[i][j] * g * l;
      to[j] += x;
      wet[j] += x * k->wet;
    }
  }
  if (live[SFX])
    for (int j = 0; j < BLOCK; j++) {
      to[j] += bus[SFX][j] * EFFECT_;
      wet[j] += bus[SFX][j] * EFFECT_ * .22f;
    }
  /* A room: four echoes that lose their shine as they go, and two that blur them. */
  for (int j = 0; j < BLOCK; j++) {
    float x = 0;
    for (int i = 0; i < 4; i++) {
      float *e = &s->comb[i][s->ci[i]], y = *e;
      s->lp[i] += (y - s->lp[i]) * .55f;
      *e = wet[j] + s->lp[i] * .84f;
      if (++s->ci[i] >= COMB[i]) s->ci[i] = 0;
      x += y;
    }
    x *= .3f;
    for (int i = 0; i < 2; i++) {
      float *e = &s->pass[i][s->pi[i]], y = *e;
      *e = x + y * .5f;
      x = y - *e * .5f;
      if (++s->pi[i] >= PASS[i]) s->pi[i] = 0;
    }
    to[j] += x;
  }
  /* The loud parts are held back, so that nothing breaks and the quiet ones can be heard. */
  float top = 0;
  for (int j = 0; j < BLOCK; j++) {
    float a = fabsf(to[j]);
    if (a > top) top = a;
  }
  float want = top > .16f ? powf(top / .16f, -.62f) : 1, g = s->squeeze;
  s->squeeze += (want - g) * (1 - expf(-dt / (want < g ? .004f : .3f)));
  float dg = (s->squeeze - g) / BLOCK;
  for (int j = 0; j < BLOCK; j++, g += dg) {
    float x = to[j] * g * GAIN, a = fabsf(x);
    to[j] = a <= .6f ? x : (x < 0 ? -1 : 1) * (.96f - .36f * expf((.6f - a) / .36f));
  }
  s->now += BLOCK;
}

int sound_fill(Sound *s, int16_t *to, int n) {
  float x[BLOCK];
  int done = 0;
  for (; done + BLOCK <= n; done += BLOCK) {
    turn(s, x);
    for (int i = 0; i < BLOCK; i++) {
      float y = x[i] * 32000;
      to[done + i] = (int16_t) (y > 32767 ? 32767 : y < -32768 ? -32768 : y);
    }
  }
  return done;
}
