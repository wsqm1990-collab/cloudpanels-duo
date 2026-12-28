/*
 * A button that presses others: all together, or one step after the other, counted in pictures of the game. It is worked out
 * here, and not where the finger is heard, so that each step lasts the same in every game and on every tablet.
 */
#include "host.h"
#include <string.h>

#define PORTS 4
#define UPDOWN (1u << 4 | 1u << 5)
#define SIDES (1u << 6 | 1u << 7)

volatile uint32_t combos[PORTS];

static struct {
  uint32_t step[COMBO_STEPS];
  uint32_t loose[COMBO_STEPS]; /* what is let go of in the second half of each step, to be pressed again in the next one */
  int n, frames, way, leads;   /* leads: it has directions of its own, and the ones he holds wait */
} all[COMBOS];

static struct {
  int on, at, t, was;
} now[PORTS][COMBOS];

void combo_clear(void) {
  memset(all, 0, sizeof all);
  memset(now, 0, sizeof now);
}

void combo_set(int i, const uint32_t *step, int n, int frames, int way) {
  if (i < 0 || i >= COMBOS) return;
  memset(&all[i], 0, sizeof all[i]);
  for (int p = 0; p < PORTS; p++) memset(&now[p][i], 0, sizeof now[p][i]);
  if (n < 1) return;
  all[i].n = n > COMBO_STEPS ? COMBO_STEPS : n;
  all[i].frames = frames < 1 ? 1 : frames;
  all[i].way = way;
  for (int k = 0; k < all[i].n; k++) {
    all[i].step[k] = step[k];
    if (step[k] & (UPDOWN | SIDES)) all[i].leads = 1;
    /* The same thing twice is two touches. But a cross that only rolls, as in a half moon, does not leave the thumb. */
    if (k) all[i].loose[k - 1] = step[k - 1] == step[k] ? step[k] : step[k - 1] & step[k] & ~(UPDOWN | SIDES);
  }
}

uint32_t combo_beat(int port, uint32_t held) {
  const uint32_t want = combos[port];
  uint32_t out = 0;
  int leads = 0;
  for (int i = 0; i < COMBOS; i++) {
    const int n = all[i].n, down = (int) (want >> i & 1), first = down && !now[port][i].was;
    int *on = &now[port][i].on, *at = &now[port][i].at, *t = &now[port][i].t;
    now[port][i].was = down;
    if (!n) continue;
    if (*on && *t >= all[i].frames) {
      /* This step lasted enough. One past the last is the pause before beginning again. */
      int next = *at < n - 1 ? *at + 1 : *at == n ? 0 : all[i].way == COMBO_AGAIN ? n : *at;
      if (*at < n - 1 || (down && next != *at)) {
        *at = next;
        *t = 0;
      } else if (!down || all[i].way == COMBO_ONCE) *on = 0; /* the last step stays for as long as the finger does */
    }
    if (first && !*on) *on = 1, *at = *t = 0;
    if (!*on) continue;
    if (*at < n) out |= all[i].step[*at] & ~(*t * 2 >= all[i].frames && all[i].frames > 1 ? all[i].loose[*at] : 0);
    leads |= all[i].leads;
    ++*t;
  }
  out |= leads ? held & ~(UPDOWN | SIDES) : held;
  /* A cross does not press two sides at once, and some games go wild when it does. */
  if ((out & UPDOWN) == UPDOWN) out &= ~UPDOWN;
  if ((out & SIDES) == SIDES) out &= ~SIDES;
  return out;
}
