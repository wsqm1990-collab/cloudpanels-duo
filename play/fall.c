/*
 * When an engine falls, the game closes and nobody sees why. Before that, this writes down which piece fell and at what
 * point of it, for the maintenance screen: a photo of that screen is enough to find the place in the code. And it leaves in
 * silence: the shelf tells what happened, and Android does not put its own notice over it, as if the whole app had stopped.
 */
#define _GNU_SOURCE
#include "view.h"
#include <dlfcn.h>
#include <fcntl.h>
#include <signal.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <ucontext.h>
#include <unistd.h>
#ifdef __ANDROID__
#include <android/log.h>
#endif

static char place[400], head[300], text[900];
static const int kinds[] = {SIGSEGV, SIGBUS, SIGILL, SIGFPE, SIGABRT};

static char *put(char *o, const char *s) {
  while (*s && o < text + sizeof text - 1) *o++ = *s++;
  return o;
}

static char *number(char *o, uintptr_t v, unsigned base) {
  char b[24];
  int i = sizeof b - 1;
  b[i] = 0;
  do b[--i] = "0123456789abcdef"[v % base];
  while ((v /= base));
  return put(o, b + i);
}

static char *point(char *o, const char *name, uintptr_t at) {
  Dl_info d;
  o = put(put(o, "\n"), name);
  if (at && dladdr((void *) at, &d) && d.dli_fname) {
    const char *n = strrchr(d.dli_fname, '/');
    o = put(put(o, n ? n + 1 : d.dli_fname), " 0x");
    o = number(o, at - (uintptr_t) d.dli_fbase, 16);
    if (d.dli_sname) o = put(put(put(o, " ("), d.dli_sname), ")");
    return o;
  }
  return number(put(o, "0x"), at, 16);
}

static void fell(int s, siginfo_t *i, void *x) {
  uintptr_t pc = 0, lr = 0;
  const ucontext_t *u = x;
  (void) u;
  alarm(4); /* whatever happens in here, it ends */
#if defined(__arm__)
  pc = u->uc_mcontext.arm_pc;
  lr = u->uc_mcontext.arm_lr;
#elif defined(__i386__)
  pc = (uintptr_t) u->uc_mcontext.gregs[REG_EIP];
#endif
  char *o = put(text, head);
  o = number(put(o, "\nsinal "), (uintptr_t) s, 10);
  o = number(put(o, " em 0x"), (uintptr_t) i->si_addr, 16);
  o = point(o, "", pc);
  o = point(o, "< ", lr);
  int f = open(place, O_WRONLY | O_CREAT | O_TRUNC, 0600);
  if (f >= 0) {
    if (write(f, text, (size_t) (o - text)) < 0) o = text;
    close(f);
  }
#ifdef __ANDROID__
  *o = 0;
  __android_log_write(ANDROID_LOG_ERROR, "jogo-caiu", text);
#endif
  kill(getpid(), SIGKILL);
  _exit(1);
}

/* From the thread of the game: it gets a stack apart, for when the fall is for lack of it. */
void fall_watch(const char *file, const char *first) {
  static stack_t apart;
  strncpy(place, file, sizeof place - 1);
  strncpy(head, first, sizeof head - 1);
  if (apart.ss_sp) return;
  apart.ss_size = 32768;
  apart.ss_sp = malloc(apart.ss_size);
  if (!apart.ss_sp || sigaltstack(&apart, NULL)) return;
  struct sigaction a;
  memset(&a, 0, sizeof a);
  a.sa_sigaction = fell;
  a.sa_flags = SA_SIGINFO | SA_ONSTACK;
  for (unsigned k = 0; k < sizeof kinds / sizeof *kinds; k++) sigaction(kinds[k], &a, NULL);
}
