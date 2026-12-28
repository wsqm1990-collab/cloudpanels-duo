/* view.c: the picture on the screen, by the graphics chip. All of it from the thread of the game. */
#ifndef VIEW_H
#define VIEW_H
#include <android/native_window.h>

enum { CRISP, SOFT, TUBE, POCKET };

/* Takes the window for itself; NULL lets go of the one it has. 0: it could not be used. */
int view_window(ANativeWindow *w);
/* Without the graphics chip, for the devices where it does not help: Android itself makes the picture larger. */
void view_plain(int yes);
/* Where the picture goes, in pixels of the window, from the top left. */
void view_place(int x, int y, int w, int h);
void view_look(int filter, int glow);
/* Draws the last picture and shows it. It waits for the screen. 0: there is nowhere to draw. */
int view_draw(void);
void view_size(int *w, int *h);

/* out.c: the sound that comes out. */
int out_start(int rate, int burst);
void out_pause(int yes);
void out_stop(void);

/* fall.c: where to write, and the first line, if an engine falls. */
void fall_watch(const char *file, const char *first);
#endif
