/*
 * The pages of a comic, as large as they are in the file, and the parts of them that the screen asks for. A page comes out of its
 * JPEG with libjpeg-turbo (folder jpeg), and not with what comes in the tablet: the one of Android 4.4, when it is asked for a part
 * of certain pictures, gives it in black and white, or in wrong colours.
 */
#ifndef PLATE_H
#define PLATE_H
#include <stddef.h>
#include <stdint.h>

typedef struct {
  int w, h;       /* in the file */
  int pw, ph;     /* as it is kept: the same, or less when it is too large */
  uint16_t *px;   /* red, green and blue in 5, 6 and 5 bits, one line right after the other */
  uint16_t *half; /* the same at half the size, for when it is seen from far; it may not be there */
} Page;

/* most: how many points of it are kept, at most. wide: how many from side to side are enough; 0: as many as there are. half: whether to
   make the small one too. stop: asked now and then whether to give up; it may be null. Null: it is not a JPEG, it is damaged, there is no
   room, or it gave up. */
Page *page_jpeg(const uint8_t *data, size_t n, int most, int wide, int half, int (*stop)(void *), void *what);
/* w and h of a JPEG, without opening it. */
int page_size(const uint8_t *data, size_t n, int *w, int *h);
/* An empty one, to be filled by who has the picture, a line at a time, with four bytes for each point: red, green, blue and nothing; and then
   the small one. */
Page *page_new(int w, int h);
void page_line(Page *p, int y, const uint8_t *fours);
void page_halve(Page *p);
void page_free(Page *p);

/* What is seen from (x, y), in points of px, at so many of them (sx, sy) for each point of out. keen: what is seen from far keeps its edges, and
   the letters read better. 0: there was no memory for it. */
int page_part(const Page *p, uint16_t *out, int stride, int w, int h, double x, double y, double sx, double sy, int keen);
#endif
