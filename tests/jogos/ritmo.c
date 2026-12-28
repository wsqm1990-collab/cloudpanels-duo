/*
 * O ritmo do jogo, com uma tela de mentira: numa tela de 60 por segundo o jogo anda na velocidade certa, o som não
 * falta nem sobra, e quando o aparelho é lento ele mostra menos quadros e continua no tempo certo.
 * Uso: ritmo motor jogo pasta
 */
#include "../../play/host.h"
#include "../../play/pace.h"
#include <math.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <time.h>

static double hz = 60, peso, inicio;
static int mostrados;
static volatile int fim;

static void dorme(double s) {
  if (s <= 0) return;
  struct timespec t = {(time_t) s, (long) ((s - (double) (time_t) s) * 1e9)};
  nanosleep(&t, NULL);
}

/* A tela só troca de quadro na hora dela. */
static int mostra(void) {
  if (hz > 0) {
    double t = pace_now() - inicio, n = floor(t * hz) + 1;
    dorme(n / hz - t);
  }
  mostrados++;
  return 1;
}

static void *ouvido(void *x) {
  int16_t b[1024 * 2];
  double t = pace_now();
  while (!fim) {
    mix_pull(b, 1024);
    t += 1024 / 48000.0;
    dorme(t - pace_now());
  }
  return x;
}

static void gasta(double s) { double t = pace_now() + s; while (pace_now() < t) ; }

static int roda(const char *nome, double tela, double p, double segundos, int vezes, int volta) {
  hz = tela; peso = p; mostrados = 0; fim = 0;
  pace_start(tela > 0 ? tela : 60, 48000, 1024, 4);
  inicio = pace_now();
  pthread_t f;
  pthread_create(&f, NULL, ouvido, NULL);
  double t = pace_now(), t1 = 0;
  int antes = 0, seco = 0, m = 0;
  while (pace_now() - t < segundos) {
    if (peso > 0) gasta(peso);
    pace_step(vezes, volta, mostra);
    if (!t1 && pace_now() - t > segundos * .3) { t1 = pace_now(); antes = meter.played; seco = mix_dry; m = mostrados; }
  }
  double d = pace_now() - t1;
  fim = 1;
  pthread_join(f, NULL);
  double v = (meter.played - antes) / d, w = (mostrados - m) / d;
  printf("  %-34s %6.2f quadros/s (%.1f%%), %5.1f mostrados, som faltou %d vezes, cheio a %d%%, lembranças %d\n", nome, v, v / facts.fps * 100, w, mix_dry - seco, mix_full(), meter.moments);
  int bom = volta ? 1 : fabs((vezes > 1 ? v / hz : v / facts.fps) / vezes - 1) < .03 && mix_dry - seco <= 1;
  pace_stop();
  return bom;
}

int main(int c, char **v) {
  if (c < 4 || host_open(v[1], v[2], v[3], v[3])) { puts("FALHOU ao abrir"); return 1; }
  printf("%s, %.4f quadros/s\n", host_name(), facts.fps);
  int bons = 0, todos = 0;
  todos++; bons += roda("tela de 60", 60, 0, 6, 1, 0);
  todos++; bons += roda("tela de 59,8", 59.8, 0, 6, 1, 0);
  todos++; bons += roda("sem esperar a tela", 0, 0, 4, 1, 0);
  todos++; bons += roda("quadro de 14 ms", 60, .0135, 6, 1, 0);
  todos++; bons += roda("avançar 3 vezes", 60, 0, 4, 3, 0);
  roda("quadro de 25 ms (lento demais)", 60, .025, 5, 1, 0);
  roda("voltando no tempo", 60, 0, 2, 1, 1);
  host_close();
  printf("%d de %d\n", bons, todos);
  return bons != todos;
}
