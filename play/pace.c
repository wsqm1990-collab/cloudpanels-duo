/*
 * One picture after the other, at the pace of the console. When the pace of the screen is nearly the same, it is the
 * screen that leads, and nothing jumps. When the tablet is late, it goes on playing and shows fewer pictures; and when
 * not even that is enough, the sound gets slower along with the game, instead of breaking.
 */
#include "pace.h"
#include "host.h"
#include <stdlib.h>
#include <string.h>
#include <time.h>

Meter meter;

static double period, due, before, each, took, cost; /* in seconds */
static int locked, skipped, frame, gap, backwards, hold;
static uint8_t *moment;
static size_t state;

double pace_now(void) {
  struct timespec t;
  clock_gettime(CLOCK_MONOTONIC, &t);
  return (double) t.tv_sec + (double) t.tv_nsec / 1e9;
}

/* How much of the processor this thread has had until now, in seconds. */
static double worked(void) {
  struct timespec t;
  if (clock_gettime(CLOCK_THREAD_CPUTIME_ID, &t)) return 0;
  return (double) t.tv_sec + (double) t.tv_nsec / 1e9;
}

static void rest(double s) {
  if (s <= 0) return;
  struct timespec t = {(time_t) s, (long) ((s - (double) (time_t) s) * 1e9)};
  nanosleep(&t, NULL);
}

void pace_start(double hz, int rate, int burst, int rewind) {
  double fps = facts.fps > 10 && facts.fps < 200 ? facts.fps : 60, screen = hz > 20 && hz < 300 ? 1 / hz : 1 / 60.0;
  pace_stop();
  locked = fps * screen > .975 && fps * screen < 1.025;
  period = locked ? screen : 1 / fps;
  /* Led by the screen, the game runs a hair faster or slower than in the console, and the sound goes along. */
  /* What comes from a disc is heavier, and may be late for longer: more of the sound is ready ahead. */
  int disc, late = host_discs(&disc) > 0 ? 20 : 40;
  mix_start(facts.rate * (locked ? 1 / (fps * screen) : 1), rate, burst * 2 + rate / late + 256);
  skipped = frame = hold = backwards = 0;
  took = cost = 0;
  each = period;
  memset(&meter, 0, sizeof meter);
  gap = 4;
  state = rewind > 0 ? host_size() : 0;
  if (state) moment = malloc(state + 16);
  if (moment && !back_start(state, (size_t) rewind << 20)) {
    free(moment);
    moment = NULL;
  }
  pace_again();
}

void pace_stop(void) {
  back_stop();
  free(moment);
  moment = NULL;
}

/* After a stop, the clock begins again. */
void pace_again(void) {
  due = pace_now();
  before = 0;
}

/* It may cost up to one twentieth of the time of the game: when a moment is heavy, they are kept further apart. */
static void remember(void) {
  if (!moment || frame % gap) return;
  double t = pace_now();
  if (host_keep(moment, state)) back_push(moment);
  cost += (pace_now() - t - cost) * .2;
  int g = (int) (cost / (period * .05)) + 1;
  gap = g < 4 ? 4 : g > 20 ? 20 : g;
}

static void rewind_(void) {
  if (!backwards) {
    backwards = 1;
    hold = 0;
    host_hush(1);
  }
  if (hold-- > 0) return;
  hold = gap / 3;
  if (back_pop(moment)) host_back(moment, state);
  else meter.end = 1;
  host_late(100);
  host_run(1);
}

static void stood(double out, double ran, double busy, double shown) {
  double all = out + ran + shown;
  if (all < .1 || all > 5) return;
  int k = out > ran && out > shown ? 3 : shown > ran ? 2 : busy > ran * .6 ? 0 : 1, ms = (int) (all * 1000);
  meter.stuck[k]++;
  if (ms <= meter.longest) return;
  meter.longest = ms;
  meter.whose = k;
}

int pace_step(int speed, int back, int (*show)(void)) {
  double t0 = pace_now(), late = t0 - due, had = worked();
  unsigned seen = picture_no;
  int draw = 1, n = speed < 1 ? 1 : speed;
  if (back && moment) rewind_();
  else {
    if (backwards) {
      backwards = 0;
      host_hush(0);
    }
    meter.end = 0;
    /* Behind by more than a picture: this one is played and heard, but not drawn. */
    draw = n > 1 || late < period * 1.4 || skipped >= (late > period * 3 ? 3 : 2);
    skipped = draw ? 0 : skipped + 1;
    for (int i = 0; i < n; i++) {
      int eye = draw && i == n - 1;
      host_late(eye ? 100 : 0);
      host_run(eye);
      frame++;
      remember();
    }
  }
  double t1 = pace_now();
  had = worked() - had;
  took += ((t1 - t0) / n - took) * .05;
  if (!draw) meter.missed++;
  else if (show()) meter.shown++;
  else rest(period * .5); /* nobody is looking */
  meter.played += n;

  double t = pace_now(), off = t - (due += period);
  if (before > 0 && n == 1 && !back) stood(t0 - before, t1 - t0, had, t - t1);
  if (n > 1 || back) {
    due = t;
    if (before > 0 && t - before < period * .8) rest(period * .9 - (t - before));
  } else if (locked) {
    if (off < period * -.5) rest(period * -.5 - off);     /* the screen did not wait */
    else due += off * (off < period * .5 ? .1 : .01);     /* no two clocks agree: ours leans to the one of the screen */
  } else if (off < 0) rest(-off);
  if (off > period * 8) due = t;                          /* it stopped for a while: no use in running after it */

  t = pace_now();
  if (before > 0 && t - before < .5) each += ((t - before) / n - each) * .04;
  before = t;
  double real = period / each;                            /* how fast it is really going */
  mix_speed(n > 1 ? (real < 1 ? 1 : real) : real > .97 ? 1 : real < .4 ? .4 : real);
  meter.took = took;
  meter.gap = gap;
  meter.moments = moment ? back_count() : -1;
  return picture_no != seen;
}
