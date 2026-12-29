#define _GNU_SOURCE
#include "pack.h"
#include <errno.h>
#include <fcntl.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <strings.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>
#include "archive.h"
#include "archive_entry.h"

/* ---- Memory ----------------------------------------------------------------------------------------------------------
   A .7z made with the most of everything asks for a dictionary of up to a gigabyte, and the tablet has one in all. From this size up
   it is a file, which the system brings and takes away as it needs. The libraries come here by the names in their config.h. */

#undef malloc
#undef calloc
#undef realloc
#undef free
#define LARGE (72u << 20)
static struct { void *at; size_t size; } large[8];
static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static char room[512];
/* How many are taking everything out now. Only to look inside, most of that memory is never touched, and takes no place. */
static int whole;

static void taking(int more) {
  pthread_mutex_lock(&lock);
  whole += more;
  pthread_mutex_unlock(&lock);
}

void pack_room(const char *folder) {
  pthread_mutex_lock(&lock);
  snprintf(room, sizeof room, "%s", folder ? folder : "");
  pthread_mutex_unlock(&lock);
}

static void *file_backed(size_t size) {
  void *at = MAP_FAILED;
  char name[600];
  int i, fd;
  pthread_mutex_lock(&lock);
  for (i = 0; i < 8 && large[i].at; i++) ;
  if (i < 8 && room[0] && whole > 0) {
    snprintf(name, sizeof name, "%s/pack-%d-%d", room, (int)getpid(), i);
    fd = open(name, O_RDWR | O_CREAT | O_TRUNC, 0600);
    if (fd >= 0) {
      unlink(name);
      /* Written to the end at once: with no room for it, it is better to know now than in the middle. */
      static const char zero[1 << 16];
      size_t n = 0;
      ssize_t w;
      while (n < size && (w = write(fd, zero, size - n < sizeof zero ? size - n : sizeof zero)) > 0) n += (size_t)w;
      if (n == size) at = mmap(NULL, size, PROT_READ | PROT_WRITE, MAP_SHARED, fd, 0);
      close(fd);
    }
    if (at != MAP_FAILED) {
      large[i].at = at;
      large[i].size = size;
    }
  }
  pthread_mutex_unlock(&lock);
  return at == MAP_FAILED ? NULL : at;
}

void *pack_malloc(size_t size) {
  void *p = size >= LARGE ? file_backed(size) : NULL;
  return p ? p : malloc(size);
}

void *pack_calloc(size_t n, size_t size) {
  void *p = size && n >= LARGE / size && n <= SIZE_MAX / size ? file_backed(n * size) : NULL;
  return p ? p : calloc(n, size);
}

void pack_free(void *p) {
  int i;
  if (!p) return;
  pthread_mutex_lock(&lock);
  for (i = 0; i < 8; i++)
    if (large[i].at == p) {
      munmap(p, large[i].size);
      large[i].at = NULL;
      pthread_mutex_unlock(&lock);
      return;
    }
  pthread_mutex_unlock(&lock);
  free(p);
}

void *pack_realloc(void *p, size_t size) {
  size_t had = 0;
  void *q;
  int i;
  pthread_mutex_lock(&lock);
  for (i = 0; i < 8; i++) if (p && large[i].at == p) had = large[i].size;
  pthread_mutex_unlock(&lock);
  if (!had && size < LARGE) return realloc(p, size);
  if (!had) return realloc(p, size); /* Nothing of the libraries grows to this size little by little. */
  q = pack_malloc(size);
  if (!q) return NULL;
  memcpy(q, p, had < size ? had : size);
  pack_free(p);
  return q;
}

/* It is asked for only to write, which is not here; but the name has to be. */
int archive_random(void *to, size_t n) {
  int fd = open("/dev/urandom", O_RDONLY);
  ssize_t r = fd < 0 ? -1 : read(fd, to, n);
  if (fd >= 0) close(fd);
  return r == (ssize_t)n ? ARCHIVE_OK : ARCHIVE_FAILED;
}

/* ---- Where the bytes come from ----------------------------------------------------------------------------------------- */

typedef struct {
  pack_source s;
  int n;
  int fd[256];
  int64_t from[257];
} files;

static int64_t files_read(pack_source *s, int64_t at, void *to, size_t most) {
  files *f = (files *)s;
  int i = 0;
  ssize_t r;
  if (at < 0 || at >= s->size) return 0;
  while (at >= f->from[i + 1]) i++;
  if ((int64_t)most > f->from[i + 1] - at) most = (size_t)(f->from[i + 1] - at);
  do r = pread64(f->fd[i], to, most, at - f->from[i]);
  while (r < 0 && errno == EINTR);
  return r;
}

pack_source *pack_files(const char *const *paths, int n) {
  files *f = n > 0 && n <= 256 ? calloc(1, sizeof *f) : NULL;
  if (!f) return NULL;
  f->s.read = files_read;
  f->s.first = 1 << 16;
  f->s.most = 1 << 18;
  for (f->n = 0; f->n < n; f->n++) {
    int fd = open(paths[f->n], O_RDONLY | O_LARGEFILE);
    int64_t size = fd < 0 ? -1 : (int64_t)lseek64(fd, 0, SEEK_END);
    if (fd >= 0 && size < 0) close(fd);
    if (size < 0) {
      pack_close(&f->s);
      return NULL;
    }
    f->fd[f->n] = fd;
    f->from[f->n + 1] = f->from[f->n] + size;
  }
  f->s.size = f->from[n];
  return &f->s;
}

void pack_close(pack_source *s) {
  files *f = (files *)s;
  int i;
  if (!f) return;
  for (i = 0; i < f->n; i++) close(f->fd[i]);
  free(f);
}

/* ---- Reading ----------------------------------------------------------------------------------------------------------- */

static char said[256];

const char *pack_said(void) {
  return said;
}

static void say(const char *what, int code) {
  pthread_mutex_lock(&lock);
  if (code) snprintf(said, sizeof said, "%s: %s", what, strerror(code));
  else snprintf(said, sizeof said, "%s", what);
  pthread_mutex_unlock(&lock);
}

typedef struct {
  pack_source *s;
  int64_t at;
  size_t some; /* How much to ask for the next time. */
  int gone;    /* The bytes did not come: what the library says after this is only a consequence. */
  char *b;
  struct archive *a;
} opened;

static la_ssize_t give(struct archive *a, void *of, const void **b) {
  opened *o = of;
  int64_t left = o->s->size - o->at, r;
  size_t n = o->some;
  (void)a;
  *b = o->b;
  if (left <= 0) return 0;
  if ((int64_t)n > left) n = (size_t)left;
  r = o->s->read(o->s, o->at, o->b, n);
  if (r <= 0) {
    o->gone = 1;
    archive_set_error(a, EIO, "The bytes did not come");
    return -1;
  }
  o->at += r;
  if (o->some < o->s->most) o->some = o->some * 2 > o->s->most ? o->s->most : o->some * 2;
  return (la_ssize_t)r;
}

static la_int64_t skip(struct archive *a, void *of, la_int64_t n) {
  opened *o = of;
  (void)a;
  if (n > o->s->size - o->at) n = o->s->size - o->at;
  if (n <= 0) return 0;
  o->at += n;
  o->some = o->s->first;
  return n;
}

static la_int64_t jump(struct archive *a, void *of, la_int64_t to, int whence) {
  opened *o = of;
  (void)a;
  if (whence == SEEK_CUR) to += o->at;
  if (whence == SEEK_END) to += o->s->size;
  if (to < 0) to = 0;
  if (to > o->s->size) to = o->s->size;
  o->at = to;
  o->some = o->s->first;
  return to;
}

static int reason(opened *o) {
  const char *s = archive_error_string(o->a);
  int code = archive_errno(o->a);
  say(s ? s : "?", 0);
  if (o->gone) return PACK_FAR;
  if (!s) return PACK_BROKEN;
  if (code == ENOMEM || strstr(s, "memory") || strstr(s, "dictionary")) return PACK_MEMORY;
  if (strstr(s, "ncrypt") || strstr(s, "assphrase")) return PACK_LOCKED;
  if (strstr(s, "olume")) return PACK_PARTS;
  if (strstr(s, "nsupport") || strstr(s, "not support") || strstr(s, "codec")) return PACK_STRANGE;
  return PACK_BROKEN;
}

static void finish(opened *o) {
  if (o->a) archive_read_free(o->a);
  free(o->b);
}

static int start(opened *o, pack_source *s) {
  int why;
  memset(o, 0, sizeof *o);
  o->s = s;
  o->some = s->first;
  o->b = malloc(s->most);
  o->a = archive_read_new();
  if (!o->b || !o->a) {
    finish(o);
    return PACK_MEMORY;
  }
  archive_read_support_format_7zip(o->a);
  archive_read_support_format_rar(o->a);
  archive_read_support_format_rar5(o->a);
  archive_read_support_format_zip_seekable(o->a);
  archive_read_set_read_callback(o->a, give);
  archive_read_set_skip_callback(o->a, skip);
  archive_read_set_seek_callback(o->a, jump);
  archive_read_set_callback_data(o->a, o);
  if (archive_read_open1(o->a) == ARCHIVE_OK) return PACK_OK;
  why = reason(o);
  finish(o);
  return why;
}

static const char *name(struct archive_entry *e) {
  const char *s = archive_entry_pathname_utf8(e);
  if (!s) s = archive_entry_pathname(e);
  return s ? s : "";
}

/* A file, and not a folder nor a link. Some do not say what they are, and then their name tells. */
static int plain(struct archive_entry *e) {
  const char *s = name(e);
  size_t n = strlen(s);
  if (archive_entry_filetype(e) == 0) return n > 0 && s[n - 1] != '/' && s[n - 1] != '\\';
  return archive_entry_filetype(e) == AE_IFREG && !archive_entry_hardlink(e);
}

/* The next that is a file. Gives 1; 0, there are no more; or a reason, below zero. */
static int next(opened *o, struct archive_entry **e) {
  for (;;) {
    int r = archive_read_next_header(o->a, e);
    if (r == ARCHIVE_EOF) return 0;
    if (r < ARCHIVE_WARN) return -reason(o);
    if (!plain(*e)) continue;
    if (!archive_entry_is_encrypted(*e)) return 1;
    say("encrypted", 0);
    return -PACK_LOCKED;
  }
}

int pack_list(pack_source *s, pack_found found, void *of) {
  struct archive_entry *e;
  opened o;
  int i, r, why = start(&o, s);
  if (why) return why;
  for (i = 0; (r = next(&o, &e)) > 0 && found(of, i, name(e), archive_entry_size_is_set(e) ? archive_entry_size(e) : -1); i++) ;
  finish(&o);
  return r < 0 ? -r : PACK_OK;
}

int64_t pack_head(pack_source *s, int index, void *to, size_t most) {
  struct archive_entry *e;
  opened o;
  int i, r = 0, why = start(&o, s);
  size_t n = 0;
  if (why) return -why;
  for (i = 0; i <= index && (r = next(&o, &e)) > 0; i++) ;
  if (r <= 0) why = r < 0 ? -r : PACK_BROKEN;
  while (!why && n < most) {
    la_ssize_t got = archive_read_data(o.a, (char *)to + n, most - n);
    if (got == 0) break;
    if (got < 0) why = reason(&o);
    else n += (size_t)got;
  }
  finish(&o);
  return why ? -why : (int64_t)n;
}

/* ---- To the card -------------------------------------------------------------------------------------------------------- */

typedef struct {
  int fd, why;
  size_t held;
  int64_t done, told;
  pack_going going;
  void *of;
  char *hold; /* The card is slow with many small pieces. */
} sink;

enum { HOLD = 1 << 18 };

static void flush(sink *k) {
  size_t n = 0;
  while (!k->why && n < k->held) {
    ssize_t w = write(k->fd, k->hold + n, k->held - n);
    if (w > 0) n += (size_t)w;
    else if (w == 0 || errno != EINTR) {
      say("write", errno);
      k->why = PACK_ROOM;
    }
  }
  k->held = 0;
}

static void put(sink *k, const void *from, size_t n) {
  const char *b = from;
  k->done += (int64_t)n;
  while (n > 0 && !k->why) {
    size_t some = HOLD - k->held < n ? HOLD - k->held : n;
    memcpy(k->hold + k->held, b, some);
    k->held += some;
    b += some;
    n -= some;
    if (k->held == HOLD) flush(k);
  }
  if (!k->why && k->going && k->done - k->told >= 1 << 20) {
    k->told = k->done;
    if (!k->going(k->of, k->done)) k->why = PACK_STOPPED;
  }
}

static void begin(sink *k, const char *to) {
  k->held = 0;
  k->fd = open(to, O_WRONLY | O_CREAT | O_TRUNC, 0660);
  if (k->fd >= 0) return;
  say("open", errno);
  k->why = PACK_ROOM;
}

static void end(sink *k, const char *to) {
  if (k->fd < 0) return;
  flush(k);
  if (close(k->fd) && !k->why) {
    say("close", errno);
    k->why = PACK_ROOM;
  }
  if (k->why) unlink(to);
}

/* ---- .ecm ------------------------------------------------------------------------------------------------------------------
   Each sector of a disc has, after its 2048 bytes, others that are only to check and to mend them. In a .ecm they were left out, and
   here they are worked out again, as ECMA-130 says. It goes by pieces: a byte with the kind and how many, and then what each one has. */

typedef struct {
  int state, kind, shift;
  uint32_t many, sum;
  size_t have, need;
  uint8_t in[2340];
  sink *to;
} ecm;

static uint32_t check[256];
static uint8_t twice[256], back[256];

static void tables(void) {
  uint32_t i, k;
  for (i = 0; i < 256; i++) {
    uint32_t c = i, t = i << 1 ^ (i & 0x80 ? 0x11d : 0);
    for (k = 0; k < 8; k++) c = c >> 1 ^ (c & 1 ? 0xd8018001u : 0);
    twice[i] = (uint8_t)t;
    back[(i ^ t) & 255] = (uint8_t)i;
    check[i] = c;
  }
}

static uint32_t checked(uint32_t c, const uint8_t *b, size_t n) {
  while (n-- > 0) c = c >> 8 ^ check[(c ^ *b++) & 255];
  return c;
}

static void little(uint8_t *to, uint32_t v) {
  int i;
  for (i = 0; i < 4; i++) to[i] = (uint8_t)(v >> 8 * i);
}

/* The bytes that mend: `lines` lines of `long_` bytes each, that go through b in jumps. */
static void mend(const uint8_t *b, int lines, int many, int per, int jump_, uint8_t *to) {
  int size = lines * many, i, k;
  for (i = 0; i < lines; i++) {
    int at = (i >> 1) * per + (i & 1);
    uint8_t x = 0, y = 0;
    for (k = 0; k < many; k++) {
      x = twice[x ^ b[at]];
      y ^= b[at];
      at += jump_;
      if (at >= size) at -= size;
    }
    x = back[twice[x] ^ y];
    to[i] = x;
    to[i + lines] = x ^ y;
  }
}

/* One sector of this kind, out of what was kept of it. Gives where it starts in s; the length is of the kind. */
static uint8_t *sector(int kind, const uint8_t *in, uint8_t *s) {
  memset(s, 0, 2352);
  if (kind == 1) {
    memset(s + 1, 255, 10);
    memcpy(s + 12, in, 3);
    s[15] = 1;
    memcpy(s + 16, in + 3, 2048);
    little(s + 2064, checked(0, s, 2064));
  } else {
    /* Where it is on the disc is not in the sum of these: it stays at zero here, and it is not of this piece. */
    size_t n = kind == 2 ? 2052 : 2328;
    memcpy(s + 16, in, 4);
    memcpy(s + 20, in, n);
    little(s + 20 + n, checked(0, s + 16, n + 4));
  }
  if (kind < 3) {
    mend(s + 12, 86, 24, 2, 86, s + 2076);
    mend(s + 12, 52, 43, 86, 88, s + 2248);
  }
  return kind == 1 ? s : s + 16;
}

static void ecm_put(ecm *m, const uint8_t *b, size_t n) {
  static const size_t kept[] = {0, 2051, 2052, 2328};
  uint8_t s[2352];
  while (n > 0 && !m->to->why) {
    if (m->state == 0 || m->state == 4 || (m->state == 3 && m->kind > 0)) { /* What has to be whole: the mark, a sector, the last sum. */
      size_t some = m->need - m->have < n ? m->need - m->have : n;
      memcpy(m->in + m->have, b, some);
      m->have += some;
      b += some;
      n -= some;
      if (m->have < m->need) return;
      m->have = 0;
      if (m->state == 0) {
        if (memcmp(m->in, "ECM", 4)) m->to->why = PACK_BROKEN;
        m->state = 1;
      } else if (m->state == 4) {
        uint8_t sum[4];
        little(sum, m->sum);
        if (memcmp(sum, m->in, 4)) {
          say("ecm: sum", 0);
          m->to->why = PACK_BROKEN;
        }
        m->state = 5;
      } else {
        size_t size = m->kind == 1 ? 2352 : 2336;
        uint8_t *x = sector(m->kind, m->in, s);
        m->sum = checked(m->sum, x, size);
        put(m->to, x, size);
        if (--m->many == 0) m->state = 1;
      }
    } else if (m->state == 3) {
      size_t some = m->many < n ? m->many : n;
      m->sum = checked(m->sum, b, some);
      put(m->to, b, some);
      b += some;
      n -= some;
      if ((m->many -= (uint32_t)some) == 0) m->state = 1;
    } else if (m->state == 5) return; /* What comes after the end is of nobody. */
    else {
      if (m->state == 1) {
        m->kind = *b & 3;
        m->many = *b >> 2 & 31;
        m->shift = 5;
      } else {
        m->many |= (uint32_t)(*b & 127) << m->shift;
        m->shift += 7;
      }
      m->state = *b & 128 ? 2 : 3;
      b++;
      n--;
      if (m->state == 2) {
        if (m->shift > 31) m->to->why = PACK_BROKEN;
        continue;
      }
      if (m->many == 0xffffffffu) {
        m->state = 4;
        m->need = 4;
      } else {
        m->many++;
        m->need = kept[m->kind];
      }
    }
  }
}

static void ecm_start(ecm *m, sink *to) {
  static pthread_once_t once = PTHREAD_ONCE_INIT;
  pthread_once(&once, tables);
  memset(m, 0, sizeof *m);
  m->need = 4;
  m->to = to;
}

static int ends(const char *s, const char *with) {
  size_t n = strlen(s), k = strlen(with);
  return n > k && !strcasecmp(s + n - k, with);
}

int pack_ecm(pack_source *s, const char *to, pack_going going, void *of) {
  sink k = {-1, 0, 0, 0, 0, going, of, NULL};
  uint8_t *b = malloc(1 << 17);
  int64_t at = 0, r;
  ecm m;
  k.hold = malloc(HOLD);
  if (!b || !k.hold) k.why = PACK_MEMORY;
  else begin(&k, to);
  ecm_start(&m, &k);
  while (!k.why && at < s->size) {
    r = s->read(s, at, b, 1 << 17);
    if (r <= 0) k.why = PACK_FAR;
    else ecm_put(&m, b, (size_t)r);
    at += r;
  }
  if (!k.why && m.state != 5) {
    say("ecm: short", 0);
    k.why = PACK_BROKEN;
  }
  end(&k, to);
  free(b);
  free(k.hold);
  return k.why;
}

int64_t pack_unecm(const void *from, size_t n, void *to, size_t most) {
  sink k = {-1, 0, 0, 0, 0, NULL, NULL, NULL};
  size_t at = 0;
  int64_t got;
  ecm m;
  k.hold = malloc(HOLD);
  if (!k.hold) return -PACK_MEMORY;
  ecm_start(&m, &k);
  /* A little at a time, so that what comes out never fills what holds it. */
  while (!k.why && at < n && k.held < most && k.held < HOLD - 8192) {
    size_t some = n - at < 1024 ? n - at : 1024;
    ecm_put(&m, (const uint8_t *)from + at, some);
    at += some;
  }
  got = k.why ? -k.why : (int64_t)(k.held < most ? k.held : most);
  if (got > 0) memcpy(to, k.hold, (size_t)got);
  free(k.hold);
  return got;
}

/* ---- All of it out ------------------------------------------------------------------------------------------------------- */

int pack_out(pack_source *s, pack_where where, pack_going going, void *of) {
  sink k = {-1, 0, 0, 0, 0, going, of, NULL};
  struct archive_entry *e;
  opened o;
  int i, r = 0, enough = 0, why = start(&o, s);
  if (why) return why;
  taking(1);
  k.hold = malloc(HOLD);
  if (!k.hold) k.why = PACK_MEMORY;
  for (i = 0; !k.why && !enough && (r = next(&o, &e)) > 0; i++) {
    const char *to = where(of, i, &enough);
    int64_t at = 0;
    int thin;
    ecm m;
    if (!to) continue;
    thin = ends(name(e), ".ecm") && !ends(to, ".ecm");
    ecm_start(&m, &k);
    begin(&k, to);
    while (!k.why) {
      const void *b;
      size_t n;
      la_int64_t from;
      r = archive_read_data_block(o.a, &b, &n, &from);
      if (r == ARCHIVE_EOF) break;
      if (r != ARCHIVE_OK) k.why = reason(&o); /* Also when it only warns: the sum of the file does not match. */
      else if (n > 0 && from != at) { /* What is only zeros may be left out; none of these does it, and a game cannot be missing a piece. */
        say("hole", 0);
        k.why = PACK_BROKEN;
      } else {
        at += (int64_t)n;
        if (thin) ecm_put(&m, b, n);
        else put(&k, b, n);
      }
    }
    if (!k.why && ((archive_entry_size_is_set(e) && at != archive_entry_size(e)) || (thin && m.state != 5))) {
      say("short", 0);
      k.why = PACK_BROKEN;
    }
    end(&k, to);
  }
  if (!k.why && r < 0) k.why = -r;
  free(k.hold);
  finish(&o);
  taking(-1);
  return k.why;
}
