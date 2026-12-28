/* Os sons da leitura, sem alto-falante: cada um soa, nenhum estoura, e a parada faz silêncio.
 * som [pasta]: com uma pasta, grava cada um em WAV para ouvir. */
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "../../native/sound.h"

static int bad;
static void ok(int x, const char *what, const char *who) {
  if (!x) { printf("FALHA %s: %s\n", who, what); bad++; }
}

static void wav(const char *dir, const char *name, const int16_t *b, int n) {
  char p[500];
  if (!dir) return;
  snprintf(p, sizeof p, "%s/%s.wav", dir, name);
  FILE *f = fopen(p, "wb");
  int32_t rate = SOUND_RATE, h[11] = {0x46464952, 36 + n * 2, 0x45564157, 0x20746d66, 16, 0x00010001, rate, rate * 2, 0x00100002, 0x61746164, n * 2};
  fwrite(h, 4, 11, f);
  fwrite(b, 2, n, f);
  fclose(f);
}

static double loud(const int16_t *b, int n, double *top) {
  double e = 0;
  *top = 0;
  for (int i = 0; i < n; i++) {
    double x = b[i] / 32768.0;
    e += x * x;
    if (fabs(x) > *top) *top = fabs(x);
  }
  return 20 * log10(sqrt(e / n) + 1e-9);
}

int main(int c, char **v) {
  const char *dir = c > 1 ? v[1] : 0;
  const char *moods[] = {"calm", "happy", "funny", "romantic", "sad", "mystery", "tense", "action", "scary", "heroic"};
  const char *places[] = {"city", "night", "rain", "storm", "wind", "indoors", "fire", "water", "forest", "space"};
  const char *effects[] = {"explosion", "punch", "slash", "gunshot", "gunfire", "laser", "zap", "whoosh", "web", "crash", "glass", "thud", "footsteps", "knock", "door", "metal", "thunder", "splash", "roar", "alarm", "beep", "ring", "engine", "screech", "magic", "boing", "pop", "snap", "heartbeat", "fire", "rumble", "crunch"};
  int n = SOUND_RATE * 20 / 64 * 64;
  int16_t *b = malloc(n * 2);
  double top;
  for (int i = 0; i < 10; i++)
    for (int x = 1; x <= 3; x++) {
      Sound *s = sound_new();
      sound_scene(s, moods[i], x, "none");
      sound_fill(s, b, n);
      double l = loud(b + SOUND_RATE * 3, n - SOUND_RATE * 3, &top);
      char name[80];
      snprintf(name, sizeof name, "musica-%s-%d", moods[i], x);
      if (dir) printf("%-20s %6.1f dB  pico %.2f\n", name, l, top);
      wav(dir, name, b, n);
      ok(l > -34 && l < -10, "fora do volume", name);
      ok(top < .97, "estourou", name);
      sound_free(s);
    }
  for (int i = 0; i < 10; i++) {
    Sound *s = sound_new();
    sound_scene(s, "none", 2, places[i]);
    sound_fill(s, b, n);
    double l = loud(b + SOUND_RATE * 4, n - SOUND_RATE * 4, &top);
    char name[80];
    snprintf(name, sizeof name, "lugar-%s", places[i]);
    if (dir) printf("%-20s %6.1f dB  pico %.2f\n", name, l, top);
    wav(dir, name, b, n);
    ok(l > -52 && l < -18, "fora do volume", name);
    ok(top < .97, "estourou", name);
    sound_free(s);
  }
  for (int i = 0; i < 32; i++) {
    Sound *s = sound_new();
    float t = sound_play(s, effects[i], 2);
    int m = (int) ((t + 1.2f) * SOUND_RATE) / 64 * 64;
    sound_fill(s, b, m);
    double l = loud(b, (int) (t * SOUND_RATE), &top);
    char name[80];
    snprintf(name, sizeof name, "efeito-%s", effects[i]);
    if (dir) printf("%-20s %6.1f dB  pico %.2f  %.1f s\n", name, l, top, t);
    wav(dir, name, b, m);
    ok(l > -36, "quase não se ouve", name);
    ok(top < .97, "estourou", name);
    sound_free(s);
  }
  /* Uma cena vira outra, alguém fala por cima, e tudo para. */
  Sound *s = sound_new();
  sound_scene(s, "calm", 1, "rain");
  sound_fill(s, b, SOUND_RATE * 5 / 64 * 64);
  double before = loud(b + SOUND_RATE * 3, SOUND_RATE, &top);
  sound_duck(s, 1);
  sound_fill(s, b, SOUND_RATE * 2 / 64 * 64);
  double under = loud(b + SOUND_RATE, SOUND_RATE / 2, &top);
  ok(under < before - 1, "não abaixou para a fala", "fala");
  sound_duck(s, 0);
  sound_scene(s, "action", 3, "storm");
  sound_fill(s, b, n);
  for (int i = 0; i < 40; i++) sound_play(s, effects[i % 32], 3);
  sound_fill(s, b, n);
  loud(b, n, &top);
  ok(top < .97, "estourou", "tudo junto");
  sound_stop(s, .8f);
  sound_fill(s, b, n);
  ok(loud(b + SOUND_RATE * 8, SOUND_RATE * 2, &top) < -80, "não fez silêncio", "parada");
  ok(!sound_busy(s), "ficou trabalhando", "parada");
  sound_set(s, 0, 0);
  sound_scene(s, "happy", 2, "city");
  ok(sound_play(s, "punch", 2) == 0 && !sound_busy(s), "tocou desligado", "desligado");
  sound_free(s);
  free(b);
  printf(bad ? "sons: %d falhas\n" : "sons: 10 músicas em 3 forças, 10 lugares e 32 efeitos, todos certos\n", bad);
  return bad != 0;
}
