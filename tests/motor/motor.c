/* O motor de desenho no PC: cada peça tem de fazer o que promete, e desfazer tem de devolver ponto por ponto. */
#include "../../native/inner.h"
#include <stdio.h>
#include <zlib.h>

static int bad, good;
#define DIZ(ok, ...) do { if (ok) good++; else { bad++; printf("FALHA %s:%d ", __func__, __LINE__); printf(__VA_ARGS__); puts(""); } } while (0)

static float brush[B_N];

static void ink(float size) {
  for (int i = 0; i < B_N; i++) brush[i] = 0;
  brush[B_SIZE] = size;
  brush[B_HARD] = brush[B_ROUND] = brush[B_COUNT] = brush[B_FLOW] = brush[B_OPACITY] = brush[B_GSCALE] = brush[B_TALPHA] = 1;
  brush[B_SPACING] = .06f;
}

static uint32_t *twin(Doc *d, int id) {
  uint32_t *c = malloc((size_t) d->w * d->h * 4);
  memcpy(c, d->layer[id].px, (size_t) d->w * d->h * 4);
  return c;
}

static int same(Doc *d, int id, const uint32_t *c) { return !memcmp(d->layer[id].px, c, (size_t) d->w * d->h * 4); }

static void line(Doc *d, int id, int tool, uint32_t color, float x0, float y0, float x1, float y1) {
  stroke_begin(d, id, tool, brush, color, 0, 7);
  Pt p[40];
  for (int i = 0; i < 40; i++) p[i] = (Pt) {x0 + (x1 - x0) * i / 39, y0 + (y1 - y0) * i / 39, 1, i * 8.f};
  for (int i = 0; i < 40; i += 10) stroke_to(d, p + i, 10);
  stroke_end(d, 1);
}

static void one(Doc *d, int id, int mode, int opacity) {
  d->show[d->shows++] = (Show) {id, opacity, mode, ON, 0};
}

static void strokes(void) {
  Doc *d = doc_new(300, 260);
  int id = layer_new(d);
  ink(12);
  uint32_t *none = twin(d, id);
  line(d, id, PAINT, 0xff2030c0, 40, 130, 260, 130);
  int a = patch_end(d);
  DIZ(a != 0, "o traço não deixou como desfazer");
  DIZ(d->layer[id].px[130 * 300 + 150] == 0xff2030c0, "no meio do traço: %08x", d->layer[id].px[130 * 300 + 150]);
  DIZ(d->layer[id].px[100 * 300 + 150] == 0, "pintou longe do traço");
  uint32_t *full = twin(d, id);
  ink(30);
  line(d, id, ERASE, 0xff000000, 150, 60, 150, 200);
  int b = patch_end(d);
  DIZ(d->layer[id].px[130 * 300 + 150] == 0, "a borracha não apagou");
  uint32_t *cut = twin(d, id);
  patch_swap(d, b);
  DIZ(same(d, id, full), "desfazer a borracha não voltou igual");
  patch_swap(d, a);
  DIZ(same(d, id, none), "desfazer o traço não voltou igual");
  patch_swap(d, a);
  patch_swap(d, b);
  DIZ(same(d, id, cut), "refazer não voltou igual");
  /* Um traço que não valeu não deixa nada. */
  stroke_begin(d, id, PAINT, brush, 0xff00ff00, 0, 3);
  Pt p = {80, 80, 1, 0};
  stroke_to(d, &p, 1);
  stroke_end(d, 0);
  int c = patch_end(d);
  if (c) patch_free(d, c);
  DIZ(same(d, id, cut), "o traço cancelado ficou");
  free(none), free(full), free(cut);
  doc_free(d);
}

static void mixing(void) {
  Doc *d = doc_new(64, 64);
  int a = layer_new(d), b = layer_new(d);
  layer_clear(d, a, 0xff4080c0);
  layer_clear(d, b, 0xff808080);
  const struct {
    int mode;
    uint32_t want;
  } all[] = {{M_NORMAL, 0xff808080}, {M_MULTIPLY, 0xff204060}, {M_SCREEN, 0xffa0c0e0}, {M_DARKEN, 0xff408080}, {M_LIGHTEN, 0xff8080c0}, {M_ADD, 0xffc0ffff}, {M_DIFFERENCE, 0xff400040}, {M_SUBTRACT, 0xff000040}};
  for (unsigned i = 0; i < sizeof all / sizeof *all; i++) {
    d->shows = 0;
    d->paper = 0xffffffff;
    one(d, a, 0, 255);
    one(d, b, all[i].mode, 255);
    compose(d, all_of(d));
    uint32_t c = d->comp[32 * 64 + 32];
    int longe = 0;
    for (int k = 0; k < 32; k += 8) longe = MAX(longe, abs((int) (c >> k & 255) - (int) (all[i].want >> k & 255)));
    DIZ(longe <= 2, "mistura %d: %08x em vez de %08x", all[i].mode, c, all[i].want);
  }
  /* Metade da opacidade, e a máscara que esconde. */
  d->shows = 0;
  one(d, a, 0, 255);
  one(d, b, 0, 128);
  compose(d, all_of(d));
  DIZ(abs((int) (d->comp[0] & 255) - 0x80) <= 34, "opacidade: %08x", d->comp[0]);
  int m = layer_new(d);
  layer_clear(d, m, 0xff000000);
  d->show[1].opacity = 255;
  d->show[1].mask = m;
  compose(d, all_of(d));
  DIZ(d->comp[0] == 0xff4080c0, "a máscara preta não escondeu: %08x", d->comp[0]);
  doc_free(d);
}

static void filling(void) {
  Doc *d = doc_new(200, 200);
  int id = layer_new(d);
  ink(5);
  Pt p[80];
  for (int i = 0; i < 80; i++) p[i] = (Pt) {100 + 60 * cosf(i * 6.2832f / 79), 100 + 60 * sinf(i * 6.2832f / 79), 1, i * 8.f};
  stroke_begin(d, id, PAINT, brush, 0xff101010, 0, 1);
  stroke_to(d, p, 80);
  stroke_end(d, 1);
  patch_end(d);
  /* O balde olha o que está na tela. */
  one(d, id, 0, 255);
  compose(d, all_of(d));
  fill(d, id, 100, 100, 0xff3070f0, 60, 0, 0);
  patch_end(d);
  DIZ(d->layer[id].px[100 * 200 + 100] == 0xff3070f0, "não preencheu por dentro");
  DIZ(d->layer[id].px[10 * 200 + 10] == 0, "vazou para fora");
  DIZ(d->layer[id].px[100 * 200 + 40] >> 24 == 255, "sobrou uma fresta junto da linha");
  /* Só dentro do que foi escolhido. */
  sel_auto(d, id, 100, 100, 20, 0);
  Box b = sel_bounds(d);
  DIZ(b.l > 30 && b.r < 170, "seleção de %d a %d", b.l, b.r);
  ink(40);
  line(d, id, PAINT, 0xff00ff00, 5, 100, 195, 100);
  patch_end(d);
  DIZ(d->layer[id].px[100 * 200 + 15] == 0, "pintou fora da seleção");
  DIZ(d->layer[id].px[100 * 200 + 100] == 0xff00ff00, "não pintou dentro da seleção");
  sel_none(d);
  doc_free(d);
}

static void adjusting(void) {
  Doc *d = doc_new(160, 120);
  int id = layer_new(d);
  ink(20);
  line(d, id, PAINT, 0xff2060e0, 10, 60, 150, 60);
  patch_end(d);
  uint32_t *c = twin(d, id);
  float none[16] = {0}, blur[16] = {6};
  adj_begin(d, id);
  adj_apply(d, A_GAUSS, blur, 0);
  DIZ(!same(d, id, c), "o desfoque não mudou nada");
  adj_apply(d, A_HSB, none, 0);
  DIZ(same(d, id, c), "sem ajuste, devia ficar igual");
  adj_apply(d, A_GAUSS, blur, 0);
  adj_end(d, 0);
  int p = patch_end(d);
  if (p) patch_free(d, p);
  DIZ(same(d, id, c), "cancelar o ajuste não devolveu");
  for (int i = 0; i < 2; i++) {
    adj_begin(d, id);
    adj_apply(d, A_INVERT, none, 0);
    adj_end(d, 1);
    p = patch_end(d);
  }
  DIZ(d->layer[id].px[60 * 160 + 80] == 0xff2060e0, "inverter duas vezes: %08x", d->layer[id].px[60 * 160 + 80]);
  patch_swap(d, p);
  DIZ(d->layer[id].px[60 * 160 + 80] == 0xffdf9f1f, "invertida: %08x", d->layer[id].px[60 * 160 + 80]);
  free(c);
  doc_free(d);
}

static void moving(void) {
  Doc *d = doc_new(200, 150);
  int id = layer_new(d);
  ink(16);
  line(d, id, PAINT, 0xff2060e0, 30, 40, 80, 40);
  patch_end(d);
  uint32_t *was = twin(d, id);
  Box b;
  uint32_t *piece = lift(d, id, &b, 1);
  DIZ(piece != 0, "não pegou nada");
  Box left = layer_bounds(d, id, 1);
  DIZ(empty(left), "ficou alguma coisa no lugar");
  /* Vai 60 para a direita e 50 para baixo. */
  float inv[9] = {1, 0, -(float) b.l - 60, 0, 1, -(float) b.t - 50, 0, 0, 1};
  land(d, id, piece, b.r - b.l, b.b - b.t, inv, 1);
  int p = patch_end(d);
  DIZ(d->layer[id].px[90 * 200 + 115] == 0xff2060e0, "não chegou no lugar: %08x", d->layer[id].px[90 * 200 + 115]);
  patch_swap(d, p);
  DIZ(same(d, id, was), "desfazer o movimento não voltou igual");
  free(piece);
  uint32_t *c = twin(d, id);
  doc_flip(d, id, 1);
  DIZ(d->layer[id].px[40 * 200 + 145] == 0xff2060e0, "não virou");
  doc_flip(d, id, 1);
  DIZ(same(d, id, c), "virar duas vezes não voltou igual");
  DIZ(doc_crop(d, 20, 10, 100, 80) && d->w == 100 && d->h == 80, "cortar");
  DIZ(d->layer[id].px[30 * 100 + 35] == 0xff2060e0, "cortado fora do lugar: %08x", d->layer[id].px[30 * 100 + 35]);
  DIZ(doc_crop(d, -10, -10, 140, 120) && d->layer[id].px[40 * 140 + 45] == 0xff2060e0, "aumentar a folha");
  DIZ(doc_scale(d, 280, 240) && d->layer[id].px[80 * 280 + 90] == 0xff2060e0, "aumentar o desenho");
  DIZ(doc_scale(d, 70, 60) && d->layer[id].px[20 * 70 + 22] >> 24 > 200, "diminuir o desenho");
  free(was), free(c);
  doc_free(d);
}

static void sending(const char *folder) {
  int w = 150, h = 200;
  uint32_t *px = malloc((size_t) w * h * 4);
  for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = 0xff000000 | (uint32_t) x << 16 | (uint32_t) y << 8 | 90;
  char f[400];
  snprintf(f, sizeof f, "%s/a.png", folder);
  DIZ(png_write(px, w, h, f), "PNG");
  for (int gif = 0; gif < 2; gif++) {
    snprintf(f, sizeof f, "%s/a.%s", folder, gif ? "gif" : "mp4");
    Film *v = film_open(f, w, h, 12, gif);
    DIZ(v != 0, "abrir o filme");
    for (int i = 0; v && i < 30; i++) {
      for (int y = 0; y < 20; y++) for (int x = 0; x < 20; x++) px[(40 + i * 3 + y) * w + 30 + i * 3 + x] = 0xff2040f0;
      DIZ(film_shot(v, px, w, 1), "quadro %d", i);
    }
    DIZ(film_close(v, 1), "fechar o filme");
  }
  free(px);
}

/* Todos os pincéis da lista, com tudo o que eles têm, sem sair da memória que é deles. */
static void library(const char *list) {
  FILE *f = fopen(list, "r");
  char l[600];
  int n = 0;
  static const char *names[] = {"shape", "grain", "size", "hard", "round", "angle", "follow", "spacing", "scatter", "count", "jsize", "jalpha", "jangle", "flow", "opacity", "glaze", "gscale", "gdepth", "gcontrast", "gmove", "gheight", "tin", "tout", "tsize", "talpha", "vsize", "valpha", "psize", "palpha", "smooth", "hue", "sat", "val", "wet", "pull", "blend"};
  Doc *d = doc_new(360, 240);
  int id = layer_new(d);
  while (f && fgets(l, sizeof l, f)) {
    if (*l == '#' || !strchr(l, '|')) continue;
    char *p = l;
    for (int i = 0; i < 5 && p; i++) p = strchr(p, '|') + 1;
    ink(24);
    for (char *q = strtok(p, " \r\n"); q; q = strtok(0, " \r\n")) {
      char *e = strchr(q, '=');
      if (!e) continue;
      *e = 0;
      int i = 0;
      while (i < B_N && strcmp(names[i], q)) i++;
      DIZ(i < B_N, "nome estranho na lista: %s", q);
      if (i < B_N) brush[i] = (float) atof(e + 1);
    }
    brush[B_SIZE] = 24;
    layer_clear(d, id, 0);
    for (int tool = 0; tool < 3; tool++) {
      line(d, id, tool, 0xff3050d0, -30, 40, 390, 210);
      if (tool == 0) DIZ(!empty(layer_bounds(d, id, 4)), "o pincel %d não riscou", n);
      patch_end(d);
    }
    n++;
  }
  if (f) fclose(f);
  DIZ(n >= 40, "só %d pincéis", n);
  while (d->patches) patch_free(d, d->patches->id);
  doc_free(d);
  printf("%d pincéis\n", n);
}

/* Uma forma e um papel vindos de imagens: meia-lua, e listras. */
static void pictures(void) {
  static uint8_t px[TIP * TIP], stripes[TIP * TIP];
  for (int y = 0; y < TIP; y++)
    for (int x = 0; x < TIP; x++) {
      px[y * TIP + x] = x < TIP / 2 && x > 2 && y > 2 && y < TIP - 3 ? 255 : 0;
      stripes[y * TIP + x] = y / 16 & 1 ? 255 : 0;
    }
  DIZ(!tip_put(0, OWN, px) && !tip_put(1, -1, px), "aceitou um lugar que não existe");
  Doc *d = doc_new(200, 200);
  int id = layer_new(d);
  ink(80);
  brush[B_SHAPE] = brisa_shapes + 3;
  Pt p = {100, 100, 1, 0};
  stroke_begin(d, id, 0, brush, 0xff000000, 0, 7);
  stroke_to(d, &p, 1);
  stroke_end(d, 1);
  patch_end(d);
  DIZ(d->layer[id].px[100 * 200 + 80] >> 24 > 200 && d->layer[id].px[100 * 200 + 120] >> 24 > 200, "sem a imagem, o pincel tinha de ser redondo");
  for (int again = 0; again < 2; again++) {
    DIZ(tip_put(0, 3, px) && tip_put(1, OWN - 1, stripes), "não guardou a imagem");
    layer_clear(d, id, 0);
    stroke_begin(d, id, 0, brush, 0xff000000, 0, 7);
    stroke_to(d, &p, 1);
    stroke_end(d, 1);
    patch_end(d);
    uint32_t on = d->layer[id].px[100 * 200 + (again ? 120 : 80)] >> 24, off = d->layer[id].px[100 * 200 + (again ? 80 : 120)] >> 24;
    DIZ(on > 200 && off < 8, "a forma da imagem não saiu: %u e %u", on, off);
    for (int y = 0; y < TIP; y++) for (int x = 0; x < TIP; x++) px[y * TIP + x] = x > TIP / 2 && x < TIP - 3 && y > 2 && y < TIP - 3 ? 255 : 0;
  }
  ink(120);
  brush[B_GRAIN] = brisa_grains + OWN - 1;
  brush[B_GDEPTH] = 1;
  layer_clear(d, id, 0);
  stroke_begin(d, id, 0, brush, 0xff000000, 0, 7);
  stroke_to(d, &p, 1);
  stroke_end(d, 1);
  patch_end(d);
  int full = 0, none = 0;
  for (int y = 70; y < 130; y++) {
    uint32_t a = d->layer[id].px[y * 200 + 100] >> 24;
    full += a > 200;
    none += a < 50;
  }
  DIZ(full > 15 && none > 15, "as listras do papel não saíram: %d e %d", full, none);
  while (d->patches) patch_free(d, d->patches->id);
  doc_free(d);
}

int main(int n, char **v) {
  if (n < 3) return 2;
  brisa_start();
  strokes();
  pictures();
  mixing();
  filling();
  adjusting();
  moving();
  sending(v[1]);
  library(v[2]);
  printf("motor de desenho: %d certos, %d falhas\n", good, bad);
  return bad != 0;
}
