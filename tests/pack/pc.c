/* pc lista|comeco|tira|ecm ARQUIVO[+ARQUIVO...] [...]: o leitor de .7z, .rar e .zip, no computador e dentro do Android. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/resource.h>
#include <time.h>
#include "../../pack/pack.h"

static int64_t sizes[4096];
static char names[4096][300];
static int many, asked;
static int64_t came;
static const char *folder;
static char path[1024];

static int found(void *of, int i, const char *name, int64_t size) {
  (void)of;
  if (i >= 4096) return 0;
  sizes[i] = size;
  snprintf(names[i], sizeof names[i], "%s", name);
  many = i + 1;
  return 1;
}

/* SO=n tira só esse; o nome que sai é o número, e o .ecm volta a ser o disco. */
static const char *where(void *of, int i, int *enough) {
  const char *so = getenv("SO");
  (void)of;
  if (so && atoi(so) != i) return NULL;
  if (so) *enough = 1;
  snprintf(path, sizeof path, "%s/%d", folder, i);
  return path;
}

static int going(void *of, int64_t done) {
  int64_t *stop = of;
  return !*stop || done < *stop;
}

/* Como se estivesse longe: conta o que pede, e falha depois de FALHA vezes. */
typedef struct {
  pack_source s, *in;
} longe;

static int64_t far_read(pack_source *s, int64_t at, void *to, size_t most) {
  const char *f = getenv("FALHA");
  int64_t r;
  if (f && asked >= atoi(f)) return -1;
  asked++;
  r = ((longe *)s)->in->read(((longe *)s)->in, at, to, most);
  if (r > 0) came += r;
  if (getenv("VER")) fprintf(stderr, "  %lld +%zu\n", (long long)at, most);
  return r;
}

int main(int argc, char **argv) {
  static const char *why[] = {"certo", "estragado", "senha", "partes", "estranho", "memoria", "lugar", "parou", "longe"};
  const char *parts[256];
  pack_source *s;
  longe l;
  char *p;
  int r, i, n = 0;
  if (argc < 3) return 2;
  pack_room(getenv("SALA"));
  for (p = strtok(argv[2], "+"); p && n < 256; p = strtok(NULL, "+")) parts[n++] = p;
  s = pack_files(parts, n);
  if (!s) return puts("nao abriu"), 1;
  l.in = s;
  l.s.size = s->size;
  l.s.read = far_read;
  l.s.first = 1 << 15;
  l.s.most = 1 << 18;
  if (getenv("LONGE")) s = &l.s;
  if (!strcmp(argv[1], "lista")) {
    r = pack_list(s, found, NULL);
    for (i = 0; i < many; i++) printf("%lld\t%s\n", (long long)sizes[i], names[i]);
    printf("%s%s%s\n", why[r], r ? ": " : "", r ? pack_said() : "");
  } else if (!strcmp(argv[1], "comeco")) {
    size_t most = (size_t)atol(argv[4]);
    char *b = malloc(most);
    int64_t k = pack_head(s, atoi(argv[3]), b, most);
    if (k > 0) fwrite(b, 1, (size_t)k, stdout);
    else fprintf(stderr, "%s: %s\n", why[-k], pack_said());
    r = k < 0;
  } else {
    int64_t stop = argc > 4 ? atoll(argv[4]) : 0;
    struct timespec a, b;
    struct rusage u;
    folder = argv[3];
    clock_gettime(CLOCK_MONOTONIC, &a);
    r = !strcmp(argv[1], "ecm") ? pack_ecm(s, argv[3], going, &stop) : pack_out(s, where, going, &stop);
    clock_gettime(CLOCK_MONOTONIC, &b);
    getrusage(RUSAGE_SELF, &u);
    printf("%s%s%s\t%.2f s\t%ld KB\n", why[r], r ? ": " : "", r ? pack_said() : "", (b.tv_sec - a.tv_sec) + (b.tv_nsec - a.tv_nsec) / 1e9, u.ru_maxrss);
  }
  if (getenv("LONGE")) fprintf(stderr, "pedidos %d, %lld KB\n", asked, (long long)came >> 10);
  pack_close(l.in);
  return r;
}
