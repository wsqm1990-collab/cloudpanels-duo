/* The files that have others inside, .7z, .rar and .zip, however large: what is in them, how one of them begins, and any of them out to
   the card. It never holds a whole file in the memory, and it may look into one that is still far away. The reading is by libarchive and
   liblzma, of which only that part is here. */
#ifndef PACK_H
#define PACK_H
#include <stddef.h>
#include <stdint.h>

/* Why it did not open. The numbers are known in Crate.java. */
enum { PACK_OK, PACK_BROKEN, PACK_LOCKED, PACK_PARTS, PACK_STRANGE, PACK_MEMORY, PACK_ROOM, PACK_STOPPED, PACK_FAR };

/* Where the bytes come from. Gives how many came, from `at` on; zero or less: they could not. */
typedef struct pack_source {
  int64_t size;
  int64_t (*read)(struct pack_source *s, int64_t at, void *to, size_t most);
  size_t first, most; /* How many to ask for at a time: at the start of each stretch, and at the most. */
} pack_source;

/* A file on the tablet, or the parts that make one, in order. Null: one of them did not open. */
pack_source *pack_files(const char *const *paths, int n);
void pack_close(pack_source *s);

/* Where the memory of the very large ones may live: a folder of the tablet itself, not of the card. */
void pack_room(const char *folder);

/* Each file inside, in the order they are. Zero: that is enough. */
typedef int (*pack_found)(void *of, int index, const char *name, int64_t size);
int pack_list(pack_source *s, pack_found found, void *of);

/* The beginning of one of them. most: how many bytes fit in `to`. Gives how many came, or a reason below zero. */
int64_t pack_head(pack_source *s, int index, void *to, size_t most);

/* Where each one goes. Null: it stays; and with *enough, so do all the ones after it. A name that ends in .ecm that goes to one that does
   not is put back as it was on the disc. */
typedef const char *(*pack_where)(void *of, int index, int *enough);
/* How many bytes are out. Zero: he gave up. */
typedef int (*pack_going)(void *of, int64_t done);
int pack_out(pack_source *s, pack_where where, pack_going going, void *of);

/* A disc kept as .ecm, without what can be worked out again: put back as it was. */
int pack_ecm(pack_source *s, const char *to, pack_going going, void *of);
/* The same for its beginning, already here. Gives how many bytes came. */
int64_t pack_unecm(const void *from, size_t n, void *to, size_t most);

/* What was said the last time that something did not open, for the record. */
const char *pack_said(void);
#endif
