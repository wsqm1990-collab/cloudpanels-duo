/* Between Java and the games. Everything comes from the thread of the game, except pad() and point(). */
#include "host.h"
#include "pace.h"
#include "view.h"
#include <android/bitmap.h>
#include <android/native_window_jni.h>
#include <jni.h>
#include <string.h>

#define F(type, name) JNIEXPORT type JNICALL Java_os_cloudpanels_play_Engine_##name

F(void, option)(JNIEnv *e, jclass k, jstring key, jstring value) {
  const char *a = (*e)->GetStringUTFChars(e, key, NULL), *b = (*e)->GetStringUTFChars(e, value, NULL);
  if (a && b) host_option(a, b);
  if (a) (*e)->ReleaseStringUTFChars(e, key, a);
  if (b) (*e)->ReleaseStringUTFChars(e, value, b);
}

F(jint, open)(JNIEnv *e, jclass k, jstring engine, jstring game, jstring sys, jstring save) {
  const char *a = (*e)->GetStringUTFChars(e, engine, NULL), *b = (*e)->GetStringUTFChars(e, game, NULL);
  const char *c = (*e)->GetStringUTFChars(e, sys, NULL), *d = (*e)->GetStringUTFChars(e, save, NULL);
  jint r = a && b && c && d ? host_open(a, b, c, d) : 1;
  if (a) (*e)->ReleaseStringUTFChars(e, engine, a);
  if (b) (*e)->ReleaseStringUTFChars(e, game, b);
  if (c) (*e)->ReleaseStringUTFChars(e, sys, c);
  if (d) (*e)->ReleaseStringUTFChars(e, save, d);
  return r;
}

F(void, fall)(JNIEnv *e, jclass k, jstring file, jstring first) {
  const char *a = (*e)->GetStringUTFChars(e, file, NULL), *b = (*e)->GetStringUTFChars(e, first, NULL);
  if (a && b) fall_watch(a, b);
  if (a) (*e)->ReleaseStringUTFChars(e, file, a);
  if (b) (*e)->ReleaseStringUTFChars(e, first, b);
}

F(void, close)(JNIEnv *e, jclass k) {
  out_stop();
  pace_stop();
  host_close();
}

F(void, reset)(JNIEnv *e, jclass k) { host_reset(); }

F(void, first)(JNIEnv *e, jclass k, jint i, jstring path) {
  const char *a = (*e)->GetStringUTFChars(e, path, NULL);
  if (a) host_first(i, a);
  if (a) (*e)->ReleaseStringUTFChars(e, path, a);
}

/* How many, and which one is in, a thousand times each. */
F(jint, discs)(JNIEnv *e, jclass k) {
  int now, n = host_discs(&now);
  return n * 1000 + now;
}

F(jboolean, disc)(JNIEnv *e, jclass k, jint i) { return (jboolean) host_disc(i); }
F(jstring, name)(JNIEnv *e, jclass k) { return (*e)->NewStringUTF(e, host_name()); }

F(void, facts)(JNIEnv *e, jclass k, jdoubleArray out) {
  jdouble v[6] = {facts.fps, facts.rate, facts.aspect, facts.w, facts.h, (double) host_size()};
  (*e)->SetDoubleArrayRegion(e, out, 0, 6, v);
}

F(jboolean, start)(JNIEnv *e, jclass k, jdouble hz, jint rate, jint burst, jint rewind) {
  out_stop();
  pace_start(hz, rate, burst, rewind);
  return (jboolean) (rate > 0 && out_start(rate, burst));
}

F(void, rest)(JNIEnv *e, jclass k, jboolean yes) {
  out_pause(yes);
  if (!yes) pace_again();
}

F(jboolean, step)(JNIEnv *e, jclass k, jint speed, jboolean back) { return (jboolean) pace_step(speed, back, view_draw); }
F(jint, shake)(JNIEnv *e, jclass k) { return host_shake(); }

/* As fast as it goes, with no screen and no sound: for the covers. */
F(void, run)(JNIEnv *e, jclass k, jint n, jboolean draw) {
  host_hush(1);
  for (int i = 0; i < n; i++) host_run(draw || i >= n - 2);
  host_hush(0);
}

F(jboolean, window)(JNIEnv *e, jclass k, jobject surface) { return (jboolean) view_window(surface ? ANativeWindow_fromSurface(e, surface) : NULL); }
F(void, plain)(JNIEnv *e, jclass k, jboolean yes) { view_plain(yes); }
F(void, place)(JNIEnv *e, jclass k, jint x, jint y, jint w, jint h) { view_place(x, y, w, h); }
F(void, look)(JNIEnv *e, jclass k, jint filter, jboolean glow) { view_look(filter, glow); }
F(jboolean, draw)(JNIEnv *e, jclass k) { return (jboolean) view_draw(); }

F(void, pad)(JNIEnv *e, jclass k, jint port, jint held, jint made) {
  if (port < 0 || port > 3) return;
  pads[port] = (uint32_t) held;
  combos[port] = (uint32_t) made;
}

F(void, lean)(JNIEnv *e, jclass k, jint x, jint y, jint rx, jint ry) { leaning = (uint32_t) (x & 255) | (uint32_t) (y & 255) << 8 | (uint32_t) (rx & 255) << 16 | (uint32_t) (ry & 255) << 24; }
F(jint, analog)(JNIEnv *e, jclass k, jint want) { return host_analog(want); }

/* One after the other: how many steps, how long each lasts, what happens while it is held, and the buttons of each step. */
F(void, combos)(JNIEnv *e, jclass k, jintArray from) {
  jint v[COMBOS * (COMBO_STEPS + 3)];
  jsize n = (*e)->GetArrayLength(e, from);
  if (n > (jsize) (sizeof v / sizeof *v)) n = sizeof v / sizeof *v;
  (*e)->GetIntArrayRegion(e, from, 0, n, v);
  combo_clear();
  for (int i = 0, c = 0; i + 3 <= n && c < COMBOS; c++) {
    int many = v[i];
    if (many < 0 || many > COMBO_STEPS || i + 3 + many > n) return;
    combo_set(c, (const uint32_t *) v + i + 3, many, v[i + 1], v[i + 2]);
    i += 3 + many;
  }
}

F(void, point)(JNIEnv *e, jclass k, jint v) { point = (uint32_t) v; }

F(jboolean, keep)(JNIEnv *e, jclass k, jbyteArray to) {
  jbyte *b = (*e)->GetByteArrayElements(e, to, NULL);
  if (!b) return 0;
  int ok = host_keep(b, (size_t) (*e)->GetArrayLength(e, to));
  (*e)->ReleaseByteArrayElements(e, to, b, 0);
  return (jboolean) ok;
}

F(jboolean, back)(JNIEnv *e, jclass k, jbyteArray from) {
  jbyte *b = (*e)->GetByteArrayElements(e, from, NULL);
  if (!b) return 0;
  int ok = host_back(b, (size_t) (*e)->GetArrayLength(e, from));
  (*e)->ReleaseByteArrayElements(e, from, b, JNI_ABORT);
  return (jboolean) ok;
}

/* The battery of the cartridge (0) or its clock (1). */
F(jbyteArray, memory)(JNIEnv *e, jclass k, jint which) {
  size_t n;
  void *p = host_memory(which, &n);
  if (!p || !n) return NULL;
  jbyteArray a = (*e)->NewByteArray(e, (jsize) n);
  if (a) (*e)->SetByteArrayRegion(e, a, 0, (jsize) n, p);
  return a;
}

F(jboolean, remind)(JNIEnv *e, jclass k, jint which, jbyteArray from) {
  size_t n;
  void *p = host_memory(which, &n);
  jsize m = (*e)->GetArrayLength(e, from);
  if (!p || !n || m <= 0) return 0;
  (*e)->GetByteArrayRegion(e, from, 0, (size_t) m < n ? m : (jsize) n, p);
  return 1;
}

F(jint, sum)(JNIEnv *e, jclass k, jint which) {
  size_t n;
  void *p = host_memory(which, &n);
  return p ? (jint) host_sum(p, n) : 0;
}

/* The last picture, into a bitmap of its size, of the 565 kind. */
F(jboolean, shot)(JNIEnv *e, jclass k, jobject bitmap) {
  AndroidBitmapInfo i;
  void *px;
  if (!picture || AndroidBitmap_getInfo(e, bitmap, &i) < 0 || i.format != ANDROID_BITMAP_FORMAT_RGB_565 || (int) i.width != facts.w || (int) i.height != facts.h ||
      AndroidBitmap_lockPixels(e, bitmap, &px) < 0) return 0;
  for (int y = 0; y < facts.h; y++) memcpy((uint8_t *) px + (size_t) y * i.stride, picture + (size_t) y * facts.w, (size_t) facts.w * 2);
  AndroidBitmap_unlockPixels(e, bitmap);
  return 1;
}

F(void, meter)(JNIEnv *e, jclass k, jintArray out) {
  jint v[15] = {meter.played, meter.shown, meter.missed, (jint) (meter.took * 1e6), meter.gap, meter.moments, mix_dry, mix_full(), meter.end,
      meter.stuck[0], meter.stuck[1], meter.stuck[2], meter.stuck[3], meter.longest, meter.whose};
  meter.played = meter.shown = meter.missed = meter.longest = 0;
  memset(meter.stuck, 0, sizeof meter.stuck);
  mix_dry = 0;
  jsize n = (*e)->GetArrayLength(e, out);
  (*e)->SetIntArrayRegion(e, out, 0, n < 15 ? n : 15, v);
}
