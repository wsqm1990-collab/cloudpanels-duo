/* Os botões de combo, sem jogo nenhum: quadro por quadro, o que fica apertado. */
#include "../../play/host.h"
#include <stdio.h>
#include <string.h>

enum { B = 1, Y = 2, CIMA = 16, BAIXO = 32, ESQ = 64, DIR = 128, A = 256, L = 1024 };
static int falhas;

/* dedo: um caractere por quadro, '#' com o dedo no botão. espera: o que deve sair em cada quadro. */
static void ve(const char *nome, const uint32_t *passos, int n, int quadros, int jeito, uint32_t segura, const char *dedo, const uint32_t *espera) {
  combo_clear();
  combo_set(3, passos, n, quadros, jeito);
  int ok = 1;
  for (int i = 0; dedo[i]; i++) {
    combos[0] = dedo[i] == '#' ? 1u << 3 : 0;
    uint32_t v = combo_beat(0, segura);
    if (v != espera[i]) { printf("  quadro %d: saiu %x, esperava %x\n", i, v, espera[i]); ok = 0; }
  }
  combos[0] = 0;
  printf("%s %s\n", ok ? "ok   " : "FALHA", nome);
  falhas += !ok;
}
#define P(...) (const uint32_t[]) {__VA_ARGS__}

int main(void) {
  ve("L + A enquanto o dedo segura", P(L | A), 1, 2, COMBO_HOLD, 0, ".####..", P(0, L | A, L | A, L | A, L | A, 0, 0));
  ve("um toque curto ainda dura o bastante", P(L | A), 1, 3, COMBO_HOLD, 0, ".#....", P(0, L | A, L | A, L | A, 0, 0));
  ve("junto com o que ele já segura", P(L | A), 1, 1, COMBO_HOLD, DIR | B, ".##.", P(DIR | B, DIR | B | L | A, DIR | B | L | A, DIR | B));
  ve("um toque só, mesmo segurando", P(A), 1, 2, COMBO_ONCE, 0, "######.#..", P(A, A, 0, 0, 0, 0, 0, A, A, 0));
  ve("turbo", P(A), 1, 2, COMBO_AGAIN, 0, "########...", P(A, A, 0, 0, A, A, 0, 0, 0, 0, 0));
  ve("meia-lua e soco, com o direcional dele de lado", P(BAIXO, BAIXO | DIR, DIR | Y), 3, 2, COMBO_ONCE, ESQ, "##.......", P(BAIXO, BAIXO, BAIXO | DIR, BAIXO | DIR, DIR | Y, DIR | Y, ESQ, ESQ, ESQ));
  ve("em sequência, o último fica enquanto o dedo fica", P(BAIXO, B), 2, 2, COMBO_HOLD, 0, "######..", P(BAIXO, BAIXO, B, B, B, B, 0, 0));
  ve("em sequência, repetindo", P(CIMA, B), 2, 1, COMBO_AGAIN, 0, "#######..", P(CIMA, B, 0, CIMA, B, 0, CIMA, B, 0));
  ve("o mesmo botão duas vezes são dois toques", P(BAIXO, BAIXO), 2, 4, COMBO_ONCE, 0, "#.........", P(BAIXO, BAIXO, 0, 0, BAIXO, BAIXO, BAIXO, BAIXO, 0, 0));
  ve("o soco aperta de novo, e o direcional rola sem soltar", P(A | DIR, A | DIR | BAIXO), 2, 2, COMBO_ONCE, 0, "#....", P(A | DIR, DIR, A | DIR | BAIXO, A | DIR | BAIXO, 0));
  ve("nenhum combo: passa o que ele segura", P(0), 0, 2, COMBO_HOLD, DIR | A, "###", P(DIR | A, DIR | A, DIR | A));
  ve("dois lados ao mesmo tempo: nenhum", P(A), 1, 1, COMBO_HOLD, ESQ | DIR | CIMA, "#", P(A | CIMA));
  printf("%d falhas\n", falhas);
  return falhas != 0;
}
