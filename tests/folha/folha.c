/*
 * As páginas das HQs, de todo tipo de JPEG que se acha num CBZ: a cor de cada uma tem de ser a mesma, e o pedaço que a tela pede tem de ser
 * o mesmo que se acha fazendo a conta devagar. Depois, milhares de arquivos estragados, que nunca podem derrubar o app.
 * Uso: folha pasta [quantos estragados]. O que sai é igual no computador e no tablet.
 */
#include "../../plate/plate.h"
#include <dirent.h>
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

static int certos, erros;

static void ve(int bom, const char *o, const char *onde) {
  if (bom) certos++;
  else {
    erros++;
    printf("FALHA %s: %s\n", onde, o);
  }
}

static void abre3(uint16_t v, double *c) {
  c[0] = (v >> 11) * 255 / 31.;
  c[1] = (v >> 5 & 63) * 255 / 63.;
  c[2] = (v & 31) * 255 / 31.;
}

/* A cor média de um retângulo, em partes da página. */
static void media(const uint16_t *px, int w, int h, double x0, double y0, double x1, double y1, double *m) {
  int a = (int) (x0 * w), b = (int) (x1 * w), c = (int) (y0 * h), d = (int) (y1 * h);
  double n = 0, k[3];
  m[0] = m[1] = m[2] = 0;
  for (int y = c; y < d; y++)
    for (int x = a; x < b; x++, n++) {
      abre3(px[(size_t) y * w + x], k);
      for (int i = 0; i < 3; i++) m[i] += k[i];
    }
  for (int i = 0; i < 3; i++) m[i] /= n;
}

static const int COR[8][3] = {{214, 40, 40}, {40, 170, 70}, {40, 80, 210}, {240, 200, 40}, {150, 50, 170}, {30, 180, 190}, {245, 130, 30}, {120, 80, 50}};

static uint8_t *le(const char *f, size_t *n) {
  FILE *a = fopen(f, "rb");
  if (!a) return NULL;
  fseek(a, 0, SEEK_END);
  *n = (size_t) ftell(a);
  rewind(a);
  uint8_t *b = malloc(*n + 1);
  if (fread(b, 1, *n, a) != *n) *n = 0;
  fclose(a);
  return b;
}

/* A mesma conta de page_part, uma de cada vez e sem pressa. */
static void devagar(const Page *p, double x, double y, double sx, double sy, int i, int j, double *m) {
  double pesos = 0, c[3];
  m[0] = m[1] = m[2] = 0;
  double u0 = x + i * sx, u1 = u0 + sx, v0 = y + j * sy, v1 = v0 + sy;
  if (sx <= 1) u0 = x + (i + .5) * sx - .5, u1 = u0;
  if (sy <= 1) v0 = y + (j + .5) * sy - .5, v1 = v0;
  for (int b = (int) floor(v0); b <= (sy <= 1 ? (int) floor(v0) + 1 : (int) ceil(v1) - 1); b++)
    for (int a = (int) floor(u0); a <= (sx <= 1 ? (int) floor(u0) + 1 : (int) ceil(u1) - 1); a++) {
      double k = sx <= 1 ? 1 - fabs(a - u0) : fmin(a + 1, u1) - fmax(a, u0), l = sy <= 1 ? 1 - fabs(b - v0) : fmin(b + 1, v1) - fmax(b, v0);
      if (k <= 0 || l <= 0) continue;
      int q = a < 0 ? 0 : a >= p->pw ? p->pw - 1 : a, r = b < 0 ? 0 : b >= p->ph ? p->ph - 1 : b;
      abre3(p->px[(size_t) r * p->pw + q], c);
      for (int t = 0; t < 3; t++) m[t] += c[t] * k * l;
      pesos += k * l;
    }
  for (int t = 0; t < 3; t++) m[t] /= pesos;
}

static uint32_t soma(const void *b, size_t n, uint32_t s) {
  const uint8_t *p = b;
  for (size_t i = 0; i < n; i++) s = (s ^ p[i]) * 16777619u;
  return s;
}

static int uma(const char *pasta, const char *nome) {
  char f[600];
  size_t n;
  snprintf(f, sizeof f, "%s/%s", pasta, nome);
  uint8_t *b = le(f, &n);
  int w = 0, h = 0, cinza = strstr(nome, "cinza") != NULL, cortado = strstr(nome, "cortado") != NULL;
  ve(page_size(b, n, &w, &h) && w == 320 && h == 488, "o tamanho dela", nome);
  uint32_t s = 2166136261u;
  for (int most = 400000; most >= 10000; most /= 4) {
    Page *p = page_jpeg(b, n, most, 0, 1, NULL, NULL);
    ve(p != NULL, "não abriu", nome);
    if (!p) continue;
    ve(p->w == 320 && p->h == 488 && p->pw * p->ph <= most && p->pw * p->ph * 5 > (most < 320 * 488 ? most : 320 * 488), "o tamanho guardado", nome);
    s = soma(p->px, (size_t) p->pw * p->ph * 2, s);
    for (int i = 0; i < 8; i++) {
      double m[3], x = (10 + (i % 4) * 76) / 320., y = (140 + (i / 4) * 76) / 488.;
      media(p->px, p->pw, p->ph, x + .05, y + .035, x + .16, y + .105, m);
      double g = COR[i][0] * .299 + COR[i][1] * .587 + COR[i][2] * .114, pior = 0;
      for (int k = 0; k < 3; k++) pior = fmax(pior, fabs(m[k] - (cinza ? g : COR[i][k])));
      char t[80];
      snprintf(t, sizeof t, "cor %d errada por %.0f (%d pontos)", i, pior, p->pw);
      ve(pior < (cortado ? 14 : 5), t, nome);
    }
    page_free(p);
  }
  /* Os pedaços: de perto, de longe, na beirada, e com a página pequena ajudando. */
  Page *p = page_jpeg(b, n, 1 << 20, 0, 0, NULL, NULL);
  static const double PARTE[][3] = {{0, 0, 1}, {20.3, 130.7, 1}, {20.3, 130.7, .37}, {100, 300, .5}, {-20, -15, 1.1}, {290, 460, .8}, {5.5, 7.25, 1.12}};
  for (size_t i = 0; i < sizeof PARTE / sizeof *PARTE; i++) {
    enum { W = 61, H = 47 };
    uint16_t o[W * H];
    double x = PARTE[i][0], y = PARTE[i][1], z = PARTE[i][2], pior = 0, fora = 0;
    memset(o, 0, sizeof o);
    ve(page_part(p, o, W, W, H, x, y, z, z, i & 1), "pedaço", nome);
    s = soma(o, sizeof o, s);
    for (int j = 0; j < H; j++)
      for (int k = 0; k < W; k++) {
        double m[3], c[3];
        devagar(p, x, y, z, z, k, j, m);
        abre3(o[j * W + k], c);
        for (int t = 0; t < 3; t++) {
          pior = fmax(pior, fabs(c[t] - m[t]));
          fora += (c[t] - m[t]) / (W * H * 3);
        }
      }
    char t[90];
    snprintf(t, sizeof t, "pedaço %d: até %.1f, em média %.2f", (int) i, pior, fora);
    ve(pior < 13 && fabs(fora) < 1, t, nome);
  }
  /* De longe as bordas ficam mais fortes; mas a cor de cada lugar continua a mesma. */
  page_halve(p);
  for (double z = 1.3; z < 9; z *= 1.45) {
    int a = (int) (320 / z), c = (int) (488 / z);
    uint16_t *o = malloc((size_t) a * c * 2);
    ve(page_part(p, o, a, a, c, 0, 0, z, z, 1), "de longe", nome);
    s = soma(o, (size_t) a * c * 2, s);
    double m[3], q[3], pior = 0;
    for (int i = 0; i < 6; i++) {
      media(o, a, c, (i % 2) * .5, (i / 2) / 3., (i % 2) * .5 + .5, (i / 2) / 3. + 1 / 3., m);
      media(p->px, p->pw, p->ph, (i % 2) * .5, (i / 2) / 3., (i % 2) * .5 + .5, (i / 2) / 3. + 1 / 3., q);
      for (int k = 0; k < 3; k++) pior = fmax(pior, fabs(m[k] - q[k]));
    }
    char t[60];
    snprintf(t, sizeof t, "de longe %.2f: %.1f", z, pior);
    ve(pior < (z > 5 ? 6.5 : 4), t, nome);
    free(o);
  }
  page_free(p);
  printf("  %-20s %08x\n", nome, s);
  free(b);
  return 1;
}

static int vezes;

static int desiste(void *x) { return ++vezes > *(int *) x; }

static uint32_t dado = 12345;

static uint32_t sorte(uint32_t n) {
  dado ^= dado << 13;
  dado ^= dado >> 17;
  dado ^= dado << 5;
  return dado % n;
}

int main(int c, char **v) {
  char *nomes[64];
  int n = 0, muitos = c > 2 ? atoi(v[2]) : 0;
  DIR *d = opendir(v[1]);
  for (struct dirent *e; d && (e = readdir(d)) && n < 64; ) if (strstr(e->d_name, ".jpg")) nomes[n++] = strdup(e->d_name);
  if (d) closedir(d);
  for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) if (strcmp(nomes[i], nomes[j]) > 0) { char *t = nomes[i]; nomes[i] = nomes[j]; nomes[j] = t; }
  ve(n >= 14, "faltam páginas", v[1]);
  for (int i = 0; i < n; i++) uma(v[1], nomes[i]);
  /* Quem lê desiste no meio, em qualquer ponto. */
  for (int i = 0; i < n; i++) {
    char f[600];
    size_t z;
    snprintf(f, sizeof f, "%s/%s", v[1], nomes[i]);
    uint8_t *b = le(f, &z);
    for (int quando = 0; quando < 12; quando++) {
      vezes = 0;
      page_free(page_jpeg(b, z, 1 << 20, 0, 1, desiste, &quando));
      ve(vezes == quando + 1 || vezes <= quando, "não parou quando devia", nomes[i]);
    }
    free(b);
  }
  int abriu = 0;
  for (int k = 0; k < muitos; k++) {
    char f[600];
    size_t z;
    snprintf(f, sizeof f, "%s/%s", v[1], nomes[k % n]);
    uint8_t *b = le(f, &z);
    if (sorte(3) == 0) z = 2 + sorte((uint32_t) z - 2);
    for (int i = 1 + (int) sorte(12); i > 0; i--) b[2 + sorte((uint32_t) (sorte(2) ? z < 700 ? z : 700 : z) - 2)] = (uint8_t) sorte(256);
    vezes = 0;
    int basta = 400;
    Page *p = page_jpeg(b, z, 300000, (int) sorte(320), 1, desiste, &basta);
    if (p) {
      uint16_t o[40 * 40];
      page_part(p, o, 40, 40, 40, 3, 5, p->pw / 40., p->ph / 40., k & 1);
      abriu++;
      page_free(p);
    }
    free(b);
  }
  if (muitos) printf("  %d arquivos estragados: %d ainda abriram, e nenhum derrubou nada\n", muitos, abriu);
  while (n) free(nomes[--n]);
  printf("páginas: %d certos, %d falhas\n", certos, erros);
  return erros > 0;
}
