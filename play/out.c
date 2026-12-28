/* The sound that comes out: the tablet asks for a little at a time, from a thread of its own, and mix.c gives it. */
#include "host.h"
#include "view.h"
#include <SLES/OpenSLES.h>
#include <SLES/OpenSLES_Android.h>
#include <stdlib.h>
#include <string.h>

#define PARTS 3

static SLObjectItf engine, mixer, player;
static SLPlayItf play;
static SLAndroidSimpleBufferQueueItf queue;
static int16_t *part[PARTS];
static int size, next;

static void more(SLAndroidSimpleBufferQueueItf q, void *x) {
  (void) x;
  int16_t *b = part[next];
  next = (next + 1) % PARTS;
  mix_pull(b, size);
  (*q)->Enqueue(q, b, (SLuint32) size * 4);
}

int out_start(int rate, int burst) {
  out_stop();
  SLEngineItf e;
  if (slCreateEngine(&engine, 0, NULL, 0, NULL, NULL) != SL_RESULT_SUCCESS || (*engine)->Realize(engine, SL_BOOLEAN_FALSE) != SL_RESULT_SUCCESS ||
      (*engine)->GetInterface(engine, SL_IID_ENGINE, &e) != SL_RESULT_SUCCESS || (*e)->CreateOutputMix(e, &mixer, 0, NULL, NULL) != SL_RESULT_SUCCESS ||
      (*mixer)->Realize(mixer, SL_BOOLEAN_FALSE) != SL_RESULT_SUCCESS) {
    out_stop();
    return 0;
  }
  size = burst < 256 ? 256 : burst > 2048 ? 2048 : burst;
  SLDataLocator_AndroidSimpleBufferQueue from = {SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE, PARTS};
  SLDataFormat_PCM pcm = {SL_DATAFORMAT_PCM, 2, (SLuint32) rate * 1000, SL_PCMSAMPLEFORMAT_FIXED_16, SL_PCMSAMPLEFORMAT_FIXED_16, SL_SPEAKER_FRONT_LEFT | SL_SPEAKER_FRONT_RIGHT, SL_BYTEORDER_LITTLEENDIAN};
  SLDataLocator_OutputMix to = {SL_DATALOCATOR_OUTPUTMIX, mixer};
  SLDataSource source = {&from, &pcm};
  SLDataSink sink = {&to, NULL};
  const SLInterfaceID want[] = {SL_IID_ANDROIDSIMPLEBUFFERQUEUE};
  const SLboolean must[] = {SL_BOOLEAN_TRUE};
  if ((*e)->CreateAudioPlayer(e, &player, &source, &sink, 1, want, must) != SL_RESULT_SUCCESS || (*player)->Realize(player, SL_BOOLEAN_FALSE) != SL_RESULT_SUCCESS ||
      (*player)->GetInterface(player, SL_IID_PLAY, &play) != SL_RESULT_SUCCESS || (*player)->GetInterface(player, SL_IID_ANDROIDSIMPLEBUFFERQUEUE, &queue) != SL_RESULT_SUCCESS) {
    out_stop();
    return 0;
  }
  for (int i = 0; i < PARTS; i++) part[i] = calloc((size_t) size, 4);
  (*queue)->RegisterCallback(queue, more, NULL);
  next = 0;
  for (int i = 0; i < PARTS; i++) (*queue)->Enqueue(queue, part[i], (SLuint32) size * 4);
  (*play)->SetPlayState(play, SL_PLAYSTATE_PLAYING);
  return 1;
}

void out_pause(int yes) { if (play) (*play)->SetPlayState(play, yes ? SL_PLAYSTATE_PAUSED : SL_PLAYSTATE_PLAYING); }

void out_stop(void) {
  if (play) (*play)->SetPlayState(play, SL_PLAYSTATE_STOPPED);
  if (player) (*player)->Destroy(player); /* it waits for the thread of the sound */
  if (mixer) (*mixer)->Destroy(mixer);
  if (engine) (*engine)->Destroy(engine);
  player = mixer = engine = NULL;
  play = NULL;
  queue = NULL;
  for (int i = 0; i < PARTS; i++) {
    free(part[i]);
    part[i] = NULL;
  }
}
