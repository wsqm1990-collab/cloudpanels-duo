#ifndef PACE_H
#define PACE_H

typedef struct {
  double took;                      /* the work of one picture, in seconds */
  int played, shown, missed;        /* since the last look */
  int gap, moments;                 /* how often it is remembered, and how many are; -1: none are */
  int end;                          /* it went back as far as it goes */
} Meter;

extern Meter meter;

/* hz: the screen; rate, burst: the sound; rewind: megabytes to remember the last moments, or 0. */
void pace_start(double hz, int rate, int burst, int rewind);
void pace_stop(void);
void pace_again(void);
double pace_now(void);
/* speed: how many pictures of the game for each one on the screen. back: time goes the other way. */
int pace_step(int speed, int back, int (*show)(void));
#endif
