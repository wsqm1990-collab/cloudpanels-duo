/* Brisa: the drawing engine of CLOUDE OS. Plain C, no Android in here, so it is tested on any computer.
 * Pixels are premultiplied, in memory order R G B A, as Android keeps them. */
#ifndef BRISA_H
#define BRISA_H
#include <stdint.h>

#define MAXL 48 /* layers, masks included */
#define TILE 64

typedef struct {
  int l, t, r, b;
} Box;

typedef struct {
  uint32_t *px;
} Layer;

/* What the screen shows, from the bottom to the top. */
enum { ON = 1, CLIP = 2, LOCK = 4 };
typedef struct {
  int id, opacity, mode, flags, mask;
} Show;

typedef struct {
  float x, y, p, t;
} Pt;

/* The numbers that make a brush, in the order Java sends them. */
enum {
  B_SHAPE, B_GRAIN, B_SIZE, B_HARD, B_ROUND, B_ANGLE, B_FOLLOW, B_SPACING, B_SCATTER, B_COUNT,
  B_JSIZE, B_JALPHA, B_JANGLE, B_FLOW, B_OPACITY, B_GLAZE, B_GSCALE, B_GDEPTH, B_GCONTRAST, B_GMOVE,
  B_GHEIGHT, B_TIN, B_TOUT, B_TSIZE, B_TALPHA, B_VSIZE, B_VALPHA, B_PSIZE, B_PALPHA, B_SMOOTH,
  B_HUE, B_SAT, B_VAL, B_WET, B_PULL, B_BLEND, B_N
};

enum { PAINT = 0, ERASE = 1, SMUDGE = 2, REVEAL = 3 };

typedef struct Patch {
  int id, layer, bytes;
  Box all;
  uint32_t **tile; /* NULL: not saved. */
  uint32_t *flat;  /* when the whole tile is of one colour */
  uint8_t *kind;   /* 0 nothing, 1 full, 2 flat */
  struct Patch *next;
} Patch;

typedef struct {
  uint8_t *px;
  int side, levels;
  uint8_t *mip[8];
} Tex;

typedef struct {
  float mode, cx, cy, angle;
  int n, turn;
} Mirror;

typedef struct {
  int w, h;
  Layer layer[MAXL];
  Show show[MAXL];
  int shows;
  uint32_t paper; /* 0: none */
  uint32_t *comp, *half, *quarter;

  /* The selection. NULL: everything. */
  uint8_t *sel;
  int stripes;

  /* The stroke under way. */
  int live, target, tool, lock;
  float b[B_N];
  uint32_t color;
  uint16_t *wet;
  uint32_t *wetc; /* when each touch of the brush has its own colour */
  int colourful;
  uint32_t *from; /* what REVEAL brings */
  int fromx, fromy, fromown;
  Box dirty, fresh;
  Pt *pts;
  int npts, cap;
  float left, len, total, speed, lx, ly, lp, mx, my, sx, sy, sp, lt, dir, wx, wy, wp;
  int started, exact;
  uint32_t seed, rnd;
  float load[4];
  int loaded;
  uint16_t *carry;
  int carryn;
  float carryx, carryy;
  Mirror mirror;
  float unit; /* pixels of the drawing in one of the screen */

  Patch *patch, *patches;
  int patchid;

  /* An adjustment under way. */
  uint32_t *orig;
  int adj;
  Box adjbox;
  float *push; /* liquify: where each point comes from */
  int pw, ph;
} Doc;

Doc *doc_new(int w, int h);
void doc_free(Doc *d);
int layer_new(Doc *d);
int layer_copy(Doc *d, int from);
void layer_free(Doc *d, int id);
void layer_clear(Doc *d, int id, uint32_t color);
long doc_bytes(Doc *d);
void doc_flip(Doc *d, int id, int across);
Box layer_bounds(Doc *d, int id, int alpha);

void blend_row(uint32_t *dst, const uint32_t *src, int n, int opacity, int mode);
void compose(Doc *d, Box r);
void compose_quick(Doc *d);
void compose_to(Doc *d, Box r, uint32_t *out, int stride, uint32_t paper, int from, int to);
void view(Doc *d, uint32_t *out, int stride, Box screen, const float *inv, float zoom);
void shrink(Doc *d, uint32_t *out, int w, int h, int stride);
void shrink_px(const uint32_t *px, int sw, int sh, uint32_t *out, int w, int h, int stride);

void stroke_begin(Doc *d, int layer, int tool, const float *b, uint32_t color, int lock, uint32_t seed);
Box stroke_to(Doc *d, const Pt *p, int n);
Box stroke_path(Doc *d, const Pt *p, int n);
Box stroke_end(Doc *d, int commit);

void patch_begin(Doc *d, int layer);
void patch_touch(Doc *d, Box r);
int patch_end(Doc *d);
Box patch_swap(Doc *d, int id);
void patch_free(Doc *d, int id);
int patch_bytes(Doc *d, int id);

Box fill(Doc *d, int layer, int x, int y, uint32_t color, int tolerance, int reference, int lock);
Box fill_all(Doc *d, int layer, uint32_t color, int lock);
Box erase_all(Doc *d, int layer);
uint32_t pick(Doc *d, int x, int y, int layer);

void sel_none(Doc *d);
void sel_put(Doc *d, const uint8_t *a, int stride, int step, Box at, int op);
void sel_auto(Doc *d, int layer, int x, int y, int tolerance, int op);
void sel_layer(Doc *d, int layer, int op);
void sel_invert(Doc *d);
void sel_feather(Doc *d, float r);
void sel_grow(Doc *d, int by);
void sel_box(Doc *d, Box b);
Box sel_bounds(Doc *d);

enum {
  A_OPACITY, A_GAUSS, A_MOTION, A_ZOOM, A_HSB, A_BALANCE, A_CURVES, A_GRADIENT, A_NOISE, A_SHARPEN,
  A_BLOOM, A_GLITCH, A_HALFTONE, A_FRINGE, A_RECOLOR, A_INVERT, A_LIQUIFY, A_POSTER
};
void adj_begin(Doc *d, int layer);
Box adj_apply(Doc *d, int kind, const float *p, const uint8_t *lut);
Box adj_end(Doc *d, int commit);
int adj_pencil(Doc *d); /* What was adjusted becomes what a REVEAL stroke brings. */
void clone_from(Doc *d, int layer, int dx, int dy);
Box liquify(Doc *d, int mode, float x, float y, float dx, float dy, float r, float power);

/* Moving things. */
uint32_t *lift(Doc *d, int layer, Box *box, int cut);
Box land(Doc *d, int layer, const uint32_t *px, int w, int h, const float *inv, int nearest);
Box land_mesh(Doc *d, int layer, const uint32_t *px, int w, int h, int gw, int gh, const float *xy, int nearest);
int doc_crop(Doc *d, int x, int y, int w, int h);
int doc_scale(Doc *d, int w, int h);

/* The brush by itself, for the library. */
void preview(const float *b, uint32_t color, uint32_t *out, int w, int h, int stride, int wave);

int png_write(const uint32_t *px, int w, int h, const char *path);

/* Moving pictures: an MP4, or a GIF. */
typedef struct Film Film;
Film *film_open(const char *path, int w, int h, int fps, int gif);
int film_shot(Film *v, const uint32_t *px, int stride, int ticks);
int film_close(Film *v, int commit);
extern int brisa_threads;
extern Tex brisa_shape[], brisa_grain[];
extern const int brisa_shapes, brisa_grains;
#define OWN 12  /* places for shapes and papers that came from a picture, after the ones of the app */
#define TIP 256 /* their side */
int tip_put(int grain, int place, const uint8_t *px);
void brisa_start(void);
#endif
