/*
 * The part of the games that knows nothing about Android: it opens an engine, gives it the buttons and keeps
 * what it draws and plays. The engines speak libretro, an open way of plugging a game engine into a program.
 * One game at a time, always from the same thread, except where it says otherwise.
 */
#ifndef HOST_H
#define HOST_H
#include <stddef.h>
#include <stdint.h>

typedef struct {
  double fps, rate;   /* pictures and samples in a second */
  float aspect;       /* width over height, as the console showed it */
  int w, h;           /* the last picture */
} Facts;

extern Facts facts;
extern uint16_t *picture;            /* the last picture, 5 6 5, one line right after the other */
extern volatile unsigned picture_no; /* goes up when a new one comes */
extern volatile uint32_t pads[4];    /* the buttons held now, one bit each; any thread may write */
extern volatile uint32_t leaning;    /* how far the two sticks lean: of the left one, 8 bits with sign to the right, and 8 down; and of the right one */
extern volatile uint32_t combos[4];  /* and the ones made by him, that press several: one bit each, by the order of combo_set */
extern volatile uint32_t point;      /* a finger on the picture: 1 + x << 1 + y << 16, 0..32767 for y and 0..16383 * 2 for x */

/* Two are not of the engine: "host_dualshock", with "enabled", gives the PlayStation the controller that shakes and has sticks; and
   "host_stick" makes the cross move the left one. */
void host_option(const char *key, const char *value);
/* 0 when it went well; otherwise what failed: 1 the engine, 2 the file, 3 the engine refused the game. */
int host_open(const char *engine, const char *game, const char *sys, const char *save);
void host_close(void);
void host_reset(void);
/* How much the game shakes the controller now: 0 to 255. */
int host_shake(void);
/* Whether the game listens to the sticks, in bits: 1, now; 2, it turns them on and off by itself; 4, the controller has them. want: 0 or 1
   turns them off or on, as the ANALOG button of the controller; -1 only asks. */
int host_analog(int want);
/* The games of more than one disc: which one to begin with, said before opening; how many there are; and to change it. */
void host_first(int i, const char *path);
int host_discs(int *now);
int host_disc(int i);
/* Runs one picture of the game. draw: 0 when nobody will see it. */
void host_run(int draw);
void host_hush(int on);
/* How full the sound is, 0 to 100, for the engines that skip pictures when late; -1: nobody is asking. */
void host_late(int full);
const char *host_name(void);

size_t host_size(void);              /* bytes of a saved moment */
int host_keep(void *to, size_t n);
int host_back(const void *from, size_t n);
void *host_memory(int which, size_t *n); /* 0: the battery of the cartridge; 1: its clock */
uint32_t host_sum(const void *p, size_t n);

/* combo.c: the buttons that press others. All but combos[] is of the thread of the game. */
#define COMBOS 32
#define COMBO_STEPS 16
enum { COMBO_HOLD, COMBO_ONCE, COMBO_AGAIN }; /* for as long as the finger is there; once for each touch; over and over */
void combo_clear(void);
/* step: the buttons of each step, together; frames: how many pictures of the game each one lasts. */
void combo_set(int i, const uint32_t *step, int n, int frames, int way);
/* One more picture: what is pressed now, with the combos over what he holds. */
uint32_t combo_beat(int port, uint32_t held);

/* mix.c: from the rate of the engine to the rate of the tablet. */
void mix_start(double from, double to, int goal);
void mix_push(const int16_t *lr, size_t n);
int mix_pull(int16_t *lr, int n);    /* from the thread of the sound */
int mix_full(void);                  /* 0 to 100 */
void mix_speed(double k);            /* 1: normal; 0: silent */
extern volatile int mix_dry;         /* how many times the sound ran out */

/* rewind.c: the last moments, each kept as what changed. */
int back_start(size_t state, size_t room);
void back_stop(void);
void back_push(const void *state);
int back_pop(void *state);           /* 0 when there is nothing older */
int back_count(void);
#endif
