/*
 * Só no ensaio: um controle de videogame ligado ao Android simulado, pelo mesmo caminho por que um de verdade chega.
 * Uso: controle <arquivo de ordens>. Cada linha que entra no arquivo é uma ordem: "k 304 1" aperta, "k 304 0" solta,
 * "e 16 -1" move um eixo, "z 200" espera. "fim" desliga.
 */
#include <fcntl.h>
#include <linux/uinput.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/time.h>
#include <unistd.h>

static int fd;

static void manda(int tipo, int codigo, int valor) {
  struct input_event e;
  memset(&e, 0, sizeof e);
  gettimeofday(&e.time, NULL);
  e.type = (unsigned short) tipo;
  e.code = (unsigned short) codigo;
  e.value = valor;
  if (write(fd, &e, sizeof e) < 0) perror("evento");
}

int main(int c, char **v) {
  if (c < 2) return 2;
  if ((fd = open("/dev/uinput", O_WRONLY | O_NONBLOCK)) < 0 && (fd = open("/dev/input/uinput", O_WRONLY | O_NONBLOCK)) < 0) {
    perror("uinput");
    return 1;
  }
  static const int teclas[] = {BTN_A, BTN_B, BTN_X, BTN_Y, BTN_TL, BTN_TR, BTN_TL2, BTN_TR2, BTN_SELECT, BTN_START, BTN_MODE, BTN_THUMBL, BTN_THUMBR};
  static const int eixos[] = {ABS_X, ABS_Y, ABS_Z, ABS_RZ, ABS_HAT0X, ABS_HAT0Y};
  ioctl(fd, UI_SET_EVBIT, EV_KEY);
  ioctl(fd, UI_SET_EVBIT, EV_ABS);
  for (unsigned i = 0; i < sizeof teclas / sizeof *teclas; i++) ioctl(fd, UI_SET_KEYBIT, teclas[i]);
  struct uinput_user_dev u;
  memset(&u, 0, sizeof u);
  strcpy(u.name, "Controle de ensaio");
  u.id.bustype = BUS_BLUETOOTH;
  u.id.vendor = 0x1234;
  u.id.product = 0x5678;
  u.id.version = 1;
  for (unsigned i = 0; i < sizeof eixos / sizeof *eixos; i++) {
    ioctl(fd, UI_SET_ABSBIT, eixos[i]);
    int m = eixos[i] >= ABS_HAT0X ? 1 : 127;
    u.absmin[eixos[i]] = -m;
    u.absmax[eixos[i]] = m;
  }
  if (write(fd, &u, sizeof u) != sizeof u || ioctl(fd, UI_DEV_CREATE) < 0) {
    perror("criar");
    return 1;
  }
  puts("ligado");
  fflush(stdout);
  FILE *f = NULL;
  char l[80];
  while (1) {
    if (!f) f = fopen(v[1], "r");
    if (!f || !fgets(l, sizeof l, f)) {
      if (f) clearerr(f);
      usleep(8000);
      continue;
    }
    int a = 0, b = 0;
    if (!strncmp(l, "fim", 3)) break;
    if (l[0] == 'z' && sscanf(l + 1, "%d", &a) == 1) usleep((useconds_t) a * 1000);
    else if (sscanf(l + 1, "%d %d", &a, &b) == 2) {
      manda(l[0] == 'e' ? EV_ABS : EV_KEY, a, b);
      manda(EV_SYN, SYN_REPORT, 0);
    }
  }
  ioctl(fd, UI_DEV_DESTROY);
  return 0;
}
