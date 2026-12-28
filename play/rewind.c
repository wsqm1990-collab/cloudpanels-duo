/*
 * Going back in time. The moment of now is kept whole; each one before it, only as what was different, in
 * words of 32 bits: how many are the same, how many are not, and these. From one moment to the next little
 * changes, and a few megabytes hold minutes.
 */
#include "host.h"
#include <stdlib.h>
#include <string.h>

typedef struct {
  size_t at, n;
} Piece;

#define PIECES 8192

static uint32_t *whole_, *ring;
static size_t words, size, room_, at;
static Piece pieces[PIECES];
static int first, count, full;

void back_stop(void) {
  free(whole_);
  free(ring);
  whole_ = ring = NULL;
  count = first = full = 0;
  at = 0;
}

int back_start(size_t state, size_t room) {
  back_stop();
  if (!state) return 0;
  size = state;
  words = (state + 3) / 4;
  room_ = room / 4;
  if (room_ < words * 2 + 64) room_ = words * 2 + 64;
  whole_ = calloc(words, 4);
  ring = malloc(room_ * 4);
  if (whole_ && ring) return 1;
  back_stop();
  return 0;
}

int back_count(void) { return count; }

static void drop(void) {
  first = (first + 1) % PIECES;
  count--;
}

/* Makes room for the worst case, all of it different, before writing. */
static size_t make(size_t most) {
  if (at + most > room_) {
    while (count && pieces[first].at >= at) drop(); /* what was after the end of the writing goes away */
    at = 0;
  }
  while (count && pieces[first].at < at + most && pieces[first].at + pieces[first].n > at) drop();
  if (count == PIECES) drop();
  return at;
}

void back_push(const void *state) {
  if (!ring) return;
  const uint32_t *now = state;
  if (!full) {
    memcpy(whole_, state, size);
    full = 1;
    return;
  }
  size_t o = make(words * 2 + 8), start = o, i = 0;
  while (i < words) {
    size_t a = i;
    while (i + 8 <= words && !((whole_[i] ^ now[i]) | (whole_[i + 1] ^ now[i + 1]) | (whole_[i + 2] ^ now[i + 2]) | (whole_[i + 3] ^ now[i + 3]) |
                               (whole_[i + 4] ^ now[i + 4]) | (whole_[i + 5] ^ now[i + 5]) | (whole_[i + 6] ^ now[i + 6]) | (whole_[i + 7] ^ now[i + 7]))) i += 8;
    while (i < words && whole_[i] == now[i]) i++;
    size_t same = i - a, b = i;
    /* A pair of equal words in the middle of the different ones is not worth a new piece. */
    while (i < words && (whole_[i] != now[i] || (i + 1 < words && whole_[i + 1] != now[i + 1]))) i++;
    if (i == b) break;
    ring[o++] = (uint32_t) same;
    ring[o++] = (uint32_t) (i - b);
    memcpy(ring + o, whole_ + b, (i - b) * 4);
    o += i - b;
  }
  memcpy(whole_, state, size);
  pieces[(first + count++) % PIECES] = (Piece) {start, o - start};
  at = o;
}

int back_pop(void *state) {
  if (!ring || !full) return 0;
  if (count) {
    Piece p = pieces[(first + --count) % PIECES];
    const uint32_t *d = ring + p.at, *end = d + p.n;
    uint32_t *w = whole_;
    while (d < end) {
      w += *d++;
      size_t n = *d++;
      memcpy(w, d, n * 4);
      w += n;
      d += n;
    }
    at = p.at;
    memcpy(state, whole_, size);
    return 1;
  }
  return 0;
}
