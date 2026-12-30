/*
 * Os motores dos videogames, sem Android: abre um jogo, aperta os botões pedidos, guarda fotos e confere que
 * salvar, voltar e recomeçar funcionam. Uso: pc motor jogo pasta quadros [quadro:botões:duração,...] [chave=valor...]
 * Também são botões: @x/y, o analógico da esquerda, de -127 a 127 para a direita e para baixo; e analog, o do controle do PlayStation.
 */
#include "../../play/host.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <zlib.h>

static double agora(void) {
  struct timespec t;
  clock_gettime(CLOCK_MONOTONIC, &t);
  return t.tv_sec + t.tv_nsec / 1e9;
}

static void be(uint8_t *p, uint32_t v) { p[0] = v >> 24; p[1] = v >> 16; p[2] = v >> 8; p[3] = v; }

static void pedaco(FILE *f, const char *tipo, const uint8_t *d, uint32_t n) {
  uint8_t b[4];
  be(b, n);
  fwrite(b, 1, 4, f);
  fwrite(tipo, 1, 4, f);
  if (n) fwrite(d, 1, n, f);
  uint32_t c = crc32(crc32(0, (const uint8_t *) tipo, 4), d, n);
  be(b, c);
  fwrite(b, 1, 4, f);
}

static void foto(const char *nome, int vezes) {
  int w = facts.w * vezes, h = facts.h * vezes;
  if (!w || !h) return;
  size_t linha = (size_t) w * 3 + 1;
  uint8_t *d = calloc(linha, (size_t) h);
  for (int y = 0; y < h; y++)
    for (int x = 0; x < w; x++) {
      uint16_t c = picture[y / vezes * facts.w + x / vezes];
      uint8_t *o = d + y * linha + 1 + x * 3;
      o[0] = (c >> 11) * 255 / 31; o[1] = (c >> 5 & 63) * 255 / 63; o[2] = (c & 31) * 255 / 31;
    }
  uLongf n = compressBound(linha * h);
  uint8_t *z = malloc(n), cab[13] = {0};
  compress2(z, &n, d, linha * h, 6);
  FILE *f = fopen(nome, "wb");
  fwrite("\x89PNG\r\n\x1a\n", 1, 8, f);
  be(cab, w); be(cab + 4, h); cab[8] = 8; cab[9] = 2;
  pedaco(f, "IHDR", cab, 13);
  pedaco(f, "IDAT", z, (uint32_t) n);
  pedaco(f, "IEND", NULL, 0);
  fclose(f);
  free(d); free(z);
}

/* Quantas cores a imagem tem, até 40: uma tela de uma cor só não é um jogo. */
static int cores(void) {
  uint16_t v[40];
  int n = 0;
  for (int i = 0; i < facts.w * facts.h && n < 40; i++) {
    int j = 0;
    while (j < n && v[j] != picture[i]) j++;
    if (j == n) v[n++] = picture[i];
  }
  return n;
}

static const char *NOMES[] = {"b", "y", "select", "start", "cima", "baixo", "esq", "dir", "a", "x", "l", "r", "l2", "r2"};

static uint32_t botoes(const char *s, size_t n) {
  uint32_t m = 0;
  while (n) {
    size_t k = 0;
    while (k < n && s[k] != '+') k++;
    for (int i = 0; i < 14; i++) if (strlen(NOMES[i]) == k && !strncmp(NOMES[i], s, k)) m |= 1u << i;
    s += k; n -= k;
    if (n) { s++; n--; }
  }
  return m;
}

typedef struct { int de, ate; uint32_t m, lado; int liga; } Toque;
static Toque t[256];
static int nt;

int main(int c, char **v) {
  if (c < 5) return 2;
  const char *pasta = v[3];
  int quadros = atoi(v[4]);
  uint32_t certa = 0; /* imagem=a1b2c3d4: a última tem de ser esta, com qualquer processador */
  mkdir(pasta, 0777);
  for (int i = 5; i < c; i++) {
    char *igual = strchr(v[i], '=');
    if (!strncmp(v[i], "imagem=", 7)) { certa = (uint32_t) strtoul(v[i] + 7, NULL, 16); continue; }
    if (igual) { *igual = 0; host_option(v[i], igual + 1); *igual = '='; continue; }
    for (char *p = v[i]; *p; ) {
      char *f = p + strcspn(p, ","), *a = strchr(p, ':');
      if (a && a < f) {
        char *b = strchr(a + 1, ':');
        int q = atoi(p), d = b && b < f ? atoi(b + 1) : 6;
        int x = 0, y = 0;
        if (a[1] == '@') sscanf(a + 2, "%d/%d", &x, &y);
        t[nt++] = (Toque) {q, q + d, botoes(a + 1, (size_t) ((b && b < f ? b : f) - a - 1)), (uint32_t) (x & 255) | (uint32_t) (y & 255) << 8, !strncmp(a + 1, "analog", 6)};
      }
      p = *f ? f + 1 : f;
    }
  }
  int e = host_open(v[1], v[2], pasta, pasta);
  if (e) { printf("FALHOU ao abrir: %d\n", e); return 1; }
  mix_start(facts.rate, 48000, 3072);
  size_t n = host_size(), b = 0;
  host_memory(0, &b);
  printf("%s: %.4f quadros/s, som a %.0f, proporção %.3f, momento %zu, bateria %zu\n", host_name(), facts.fps, facts.rate, facts.aspect, n, b);
  char nome[512];
  int16_t som[2048 * 2];
  double pior = 0, total = 0, energia = 0;
  long tirados = 0;
  int cada = quadros / 12 ? quadros / 12 : 1, falhas = 0, mais = 0;
  void *m1 = malloc(n + 8), *m2 = malloc(n + 8);
  int tremia = 0, ouvia = 0;
  for (int q = 0; q < quadros; q++) {
    uint32_t m = 0, lado = 0;
    for (int i = 0; i < nt; i++) if (q >= t[i].de && q < t[i].ate) {
      m |= t[i].m;
      lado |= t[i].lado;
      if (t[i].liga && q == t[i].de) host_analog(!(host_analog(-1) & 1));
    }
    pads[0] = m;
    leaning = lado;
    double a = agora();
    host_run(1);
    double d = agora() - a;
    total += d;
    if (host_shake() != tremia) printf("  %d: treme com força %d\n", q, tremia = host_shake());
    if (host_analog(-1) != ouvia) printf("  %d: analógico %d\n", q, ouvia = host_analog(-1));
    if (q > 5 && d > pior) pior = d;
    int k = (int) (48000 / facts.fps);
    k = mix_pull(som, k > 2048 ? 2048 : k);
    for (int i = 0; i < k; i++) energia += (double) som[2 * i] * som[2 * i];
    tirados += k;
    if (q % 20 == 0 && cores() > mais) mais = cores();
    if (q % cada == cada - 1) { snprintf(nome, sizeof nome, "%s/%05d.png", pasta, q + 1); foto(nome, 1); }
  }
  uint32_t soma = host_sum(picture, (size_t) facts.w * facts.h * 2);
  printf("  a última imagem: %08x\n", soma);
  if (certa && certa != soma) { printf("  ERRADA: tinha de ser %08x\n", certa); falhas++; }
  printf("  %d quadros de %dx%d em %.2f s (%.2f ms cada, pior %.2f), volume %.0f, som seco %d vezes\n", quadros, facts.w, facts.h, total, total / quadros * 1000, pior * 1000, tirados ? __builtin_sqrt(energia / tirados) : 0, mix_dry);
  if (mais < 3) { printf("  VAZIO: a tela nunca teve mais de %d cores\n", mais); falhas++; }
  /* Salvar, andar, voltar e andar de novo tem de dar no mesmo lugar. */
  if (n) {
    pads[0] = 0;
    if (!host_keep(m1, n)) { puts("FALHOU ao salvar"); return 1; }
    for (int i = 0; i < 60; i++) host_run(1);
    uint32_t s1 = host_sum(picture, (size_t) facts.w * facts.h * 2);
    if (!host_back(m1, n)) { puts("FALHOU ao voltar"); return 1; }
    for (int i = 0; i < 60; i++) host_run(1);
    uint32_t s2 = host_sum(picture, (size_t) facts.w * facts.h * 2);
    printf("  salvar e voltar: %s\n", s1 == s2 ? "igual" : "DIFERENTE");
    if (s1 != s2) { snprintf(nome, sizeof nome, "%s/depois.png", pasta); foto(nome, 1); }
    falhas += s1 != s2;
    /* Voltar no tempo. */
    back_start(n, 8 << 20);
    uint32_t somas[200];
    double a = agora();
    for (int i = 0; i < 200; i++) {
      host_run(1); host_run(1); host_run(1); host_run(1);
      host_keep(m2, host_size() < n ? host_size() : n);
      somas[i] = host_sum(m2, n);
      back_push(m2);
    }
    double g = agora() - a;
    int bons = 0, tem = back_count();
    for (int i = 198; i >= 0 && back_pop(m2); i--) bons += host_sum(m2, n) == somas[i];
    printf("  voltar no tempo: %d momentos guardados, %d iguais (%.2f ms por momento, com o jogo)\n", tem, bons, g * 5);
    falhas += bons != tem || (tem < 20 && n < 2 << 20); /* Os de disco não cabem muitas vezes, e neles o app não volta no tempo. */
    back_stop();
  }
  host_reset();
  for (int i = 0; i < 30; i++) host_run(1);
  host_close();
  if (!falhas) { snprintf(nome, sizeof nome, "%s/bom", pasta); fclose(fopen(nome, "wb")); }
  return falhas ? 1 : 0;
}
