/* The sounds that go with reading out loud. */
#ifndef SOUND_H
#define SOUND_H
#include <stdint.h>

#define SOUND_RATE 22050

typedef struct Sound Sound;

Sound *sound_new(void);
void sound_free(Sound *s);
/* What is on the page now. A name that is not known, or none, is silence. */
void sound_scene(Sound *s, const char *mood, int intensity, const char *place);
/* Whether there is music, and whether there are places and effects. */
void sound_set(Sound *s, int music, int effects);
/* An effect, now. Gives how many seconds it takes. */
float sound_play(Sound *s, const char *name, int intensity);
/* Somebody is talking: the rest goes down. */
void sound_duck(Sound *s, int on);
void sound_stop(Sound *s, float time);
int sound_busy(const Sound *s);
/* The next n points, 64 by 64. Gives how many were written. */
int sound_fill(Sound *s, int16_t *to, int n);

#endif
