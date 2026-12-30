/* Between Java and the engine. Colours come as Android says them, A R G B, and turn here. */
#include "key.h"
#include "sound.h"
#include "inner.h"
#include <android/bitmap.h>
#include <jni.h>

#define F(type, name) JNIEXPORT type JNICALL Java_os_cloudpanels_brisa_Engine_##name
#define D ((Doc *) (intptr_t) doc)

static uint32_t turn(jint c) {
  uint32_t v = (uint32_t) c;
  return (v & 0xff00ff00) | (v >> 16 & 255) | (v & 255) << 16;
}

static void give(JNIEnv *e, jintArray out, Box b) {
  jint v[4] = {b.l, b.t, b.r, b.b};
  if (out) (*e)->SetIntArrayRegion(e, out, 0, 4, v);
}

typedef struct {
  uint32_t *px;
  int w, h, stride;
} Pic;

static int take(JNIEnv *e, jobject b, Pic *p) {
  AndroidBitmapInfo i;
  void *px;
  if (!b || AndroidBitmap_getInfo(e, b, &i) < 0 || i.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || AndroidBitmap_lockPixels(e, b, &px) < 0) return 0;
  p->px = px;
  p->w = (int) i.width;
  p->h = (int) i.height;
  p->stride = (int) i.stride / 4;
  return 1;
}

static void drop(JNIEnv *e, jobject b) {
  AndroidBitmap_unlockPixels(e, b);
}

F(void, start)(JNIEnv *e, jclass k) { brisa_start(); }
F(jlong, open)(JNIEnv *e, jclass k, jint w, jint h) { return (jlong) (intptr_t) doc_new(w, h); }
F(void, close)(JNIEnv *e, jclass k, jlong doc) { doc_free(D); }
F(jlong, bytes)(JNIEnv *e, jclass k, jlong doc) { return doc_bytes(D); }
F(jint, layerNew)(JNIEnv *e, jclass k, jlong doc) { return layer_new(D); }
F(jint, layerCopy)(JNIEnv *e, jclass k, jlong doc, jint id) { return layer_copy(D, id); }
F(void, layerFree)(JNIEnv *e, jclass k, jlong doc, jint id) { layer_free(D, id); }
F(void, layerClear)(JNIEnv *e, jclass k, jlong doc, jint id, jint color) { layer_clear(D, id, premul(turn(color))); }
F(void, flip)(JNIEnv *e, jclass k, jlong doc, jint id, jboolean across) { doc_flip(D, id, across); }

F(void, bounds)(JNIEnv *e, jclass k, jlong doc, jint id, jintArray out) { give(e, out, layer_bounds(D, id, 1)); }

/* Five numbers for each: layer, opacity, mode, flags, mask. */
F(void, show)(JNIEnv *e, jclass k, jlong doc, jintArray all, jint n, jint paper) {
  Doc *d = D;
  jint v[MAXL * 5];
  n = MIN(n, MAXL);
  (*e)->GetIntArrayRegion(e, all, 0, n * 5, v);
  for (int i = 0; i < n; i++) d->show[i] = (Show) {v[5 * i], v[5 * i + 1], v[5 * i + 2], v[5 * i + 3], v[5 * i + 4]};
  d->shows = n;
  d->paper = turn(paper);
}

F(void, compose)(JNIEnv *e, jclass k, jlong doc, jint l, jint t, jint r, jint b) { compose(D, box(l, t, r, b)); }
F(void, quick)(JNIEnv *e, jclass k, jlong doc) { compose_quick(D); }

/* bitmap holds the screen from the row top on. */
F(void, view)(JNIEnv *e, jclass k, jlong doc, jobject bitmap, jint top, jint l, jint t, jint r, jint b, jfloatArray inv, jfloat zoom, jint stripes) {
  Pic p;
  jfloat m[6];
  (*e)->GetFloatArrayRegion(e, inv, 0, 6, m);
  if (!take(e, bitmap, &p)) return;
  Box s = meet(box(l, t, r, b), box(0, top, p.w, top + p.h));
  D->stripes = stripes;
  if (!empty(s)) view(D, p.px + (size_t) (s.t - top) * p.stride + s.l, p.stride, s, m, zoom);
  drop(e, bitmap);
}

F(void, strokeBegin)(JNIEnv *e, jclass k, jlong doc, jint layer, jint tool, jfloatArray brush, jint color, jboolean lock, jfloat unit, jint seed) {
  jfloat b[B_N];
  (*e)->GetFloatArrayRegion(e, brush, 0, B_N, b);
  D->unit = unit;
  stroke_begin(D, layer, tool, b, turn(color), lock, (uint32_t) seed);
}

static Pt *points_of(JNIEnv *e, jfloatArray a, int n) {
  Pt *p = malloc((size_t) MAX(1, n) * sizeof(Pt));
  if (p) (*e)->GetFloatArrayRegion(e, a, 0, n * 4, (jfloat *) p);
  return p;
}

F(void, strokeTo)(JNIEnv *e, jclass k, jlong doc, jfloatArray pts, jint n, jintArray out) {
  Pt *p = points_of(e, pts, n);
  if (p) give(e, out, stroke_to(D, p, n));
  free(p);
}

F(void, strokePath)(JNIEnv *e, jclass k, jlong doc, jfloatArray pts, jint n, jintArray out) {
  Pt *p = points_of(e, pts, n);
  if (p) give(e, out, stroke_path(D, p, n));
  free(p);
}

F(void, strokeEnd)(JNIEnv *e, jclass k, jlong doc, jboolean commit, jintArray out) { give(e, out, stroke_end(D, commit)); }

F(void, mirror)(JNIEnv *e, jclass k, jlong doc, jint mode, jfloat x, jfloat y, jfloat angle, jint n, jboolean turned) {
  D->mirror = (Mirror) {mode, x, y, angle, n, turned};
}

F(void, patchBegin)(JNIEnv *e, jclass k, jlong doc, jint layer) { patch_begin(D, layer); }
F(void, patchTouch)(JNIEnv *e, jclass k, jlong doc, jint l, jint t, jint r, jint b) { patch_touch(D, box(l, t, r, b)); }
F(jint, patchEnd)(JNIEnv *e, jclass k, jlong doc) { return patch_end(D); }
F(void, patchSwap)(JNIEnv *e, jclass k, jlong doc, jint id, jintArray out) { give(e, out, patch_swap(D, id)); }
F(void, patchFree)(JNIEnv *e, jclass k, jlong doc, jint id) { patch_free(D, id); }
F(jint, patchBytes)(JNIEnv *e, jclass k, jlong doc, jint id) { return patch_bytes(D, id); }

F(void, fill)(JNIEnv *e, jclass k, jlong doc, jint layer, jint x, jint y, jint color, jint tolerance, jint reference, jboolean lock, jintArray out) {
  give(e, out, fill(D, layer, x, y, turn(color), tolerance, reference, lock));
}
F(void, fillAll)(JNIEnv *e, jclass k, jlong doc, jint layer, jint color, jboolean lock, jintArray out) { give(e, out, fill_all(D, layer, turn(color), lock)); }
F(void, eraseAll)(JNIEnv *e, jclass k, jlong doc, jint layer, jintArray out) { give(e, out, erase_all(D, layer)); }
F(jint, pick)(JNIEnv *e, jclass k, jlong doc, jint x, jint y, jint layer) { return (jint) turn((jint) pick(D, x, y, layer)); }

F(jboolean, chosen)(JNIEnv *e, jclass k, jlong doc) { return D->sel != 0; }
F(void, selNone)(JNIEnv *e, jclass k, jlong doc) { sel_none(D); }
F(void, selBox)(JNIEnv *e, jclass k, jlong doc, jint l, jint t, jint r, jint b) { sel_box(D, box(l, t, r, b)); }
F(void, selInvert)(JNIEnv *e, jclass k, jlong doc) { sel_invert(D); }
F(void, selFeather)(JNIEnv *e, jclass k, jlong doc, jfloat r) { sel_feather(D, r); }
F(void, selGrow)(JNIEnv *e, jclass k, jlong doc, jint by) { sel_grow(D, by); }
F(void, selAuto)(JNIEnv *e, jclass k, jlong doc, jint layer, jint x, jint y, jint tolerance, jint op) { sel_auto(D, layer, x, y, tolerance, op); }
F(void, selLayer)(JNIEnv *e, jclass k, jlong doc, jint layer, jint op) { sel_layer(D, layer, op); }
F(void, selBounds)(JNIEnv *e, jclass k, jlong doc, jintArray out) { give(e, out, sel_bounds(D)); }

/* What is opaque in the bitmap, put at x, y. */
F(void, selPut)(JNIEnv *e, jclass k, jlong doc, jobject bitmap, jint x, jint y, jint op) {
  Pic p;
  if (!take(e, bitmap, &p)) return;
  sel_put(D, (const uint8_t *) p.px + 3, p.stride * 4, 4, box(x, y, x + p.w, y + p.h), op);
  drop(e, bitmap);
}

/* One byte for each point, to keep it or to bring it back. */
F(jbyteArray, selGet)(JNIEnv *e, jclass k, jlong doc) {
  Doc *d = D;
  if (!d->sel) return 0;
  jbyteArray a = (*e)->NewByteArray(e, d->w * d->h);
  if (a) (*e)->SetByteArrayRegion(e, a, 0, d->w * d->h, (const jbyte *) d->sel);
  return a;
}
F(void, selSet)(JNIEnv *e, jclass k, jlong doc, jbyteArray a) {
  Doc *d = D;
  int n = d->w * d->h;
  sel_none(d);
  if (!a || (*e)->GetArrayLength(e, a) != n) return;
  d->sel = malloc((size_t) n);
  if (d->sel) (*e)->GetByteArrayRegion(e, a, 0, n, (jbyte *) d->sel);
}

F(void, adjBegin)(JNIEnv *e, jclass k, jlong doc, jint layer) { adj_begin(D, layer); }
F(void, adjApply)(JNIEnv *e, jclass k, jlong doc, jint kind, jfloatArray p, jbyteArray lut, jintArray out) {
  jfloat v[16] = {0};
  if (p) (*e)->GetFloatArrayRegion(e, p, 0, MIN(16, (*e)->GetArrayLength(e, p)), v);
  uint8_t t[1024] = {0};
  if (lut) (*e)->GetByteArrayRegion(e, lut, 0, MIN(1024, (*e)->GetArrayLength(e, lut)), (jbyte *) t);
  give(e, out, adj_apply(D, kind, v, t));
}
F(void, adjEnd)(JNIEnv *e, jclass k, jlong doc, jboolean commit, jintArray out) { give(e, out, adj_end(D, commit)); }
F(jboolean, adjPencil)(JNIEnv *e, jclass k, jlong doc) { return (jboolean) adj_pencil(D); }
F(void, cloneFrom)(JNIEnv *e, jclass k, jlong doc, jint layer, jint dx, jint dy) { clone_from(D, layer, dx, dy); }
F(void, liquify)(JNIEnv *e, jclass k, jlong doc, jint mode, jfloat x, jfloat y, jfloat dx, jfloat dy, jfloat r, jfloat power, jintArray out) {
  give(e, out, liquify(D, mode, x, y, dx, dy, r, power));
}

F(jlong, lift)(JNIEnv *e, jclass k, jlong doc, jint layer, jboolean cut, jintArray out) {
  Box b = {0, 0, 0, 0};
  uint32_t *p = lift(D, layer, &b, cut);
  give(e, out, b);
  return (jlong) (intptr_t) p;
}
F(void, pieceFree)(JNIEnv *e, jclass k, jlong piece) { free((void *) (intptr_t) piece); }
F(jlong, pieceNew)(JNIEnv *e, jclass k, jobject bitmap) {
  Pic p;
  if (!take(e, bitmap, &p)) return 0;
  uint32_t *o = malloc((size_t) p.w * p.h * 4);
  if (o) for (int y = 0; y < p.h; y++) memcpy(o + (size_t) y * p.w, p.px + (size_t) y * p.stride, (size_t) p.w * 4);
  drop(e, bitmap);
  return (jlong) (intptr_t) o;
}
F(void, pieceTo)(JNIEnv *e, jclass k, jlong piece, jint w, jint h, jobject bitmap) {
  Pic p;
  if (!piece || !take(e, bitmap, &p)) return;
  shrink_px((const uint32_t *) (intptr_t) piece, w, h, p.px, p.w, p.h, p.stride);
  drop(e, bitmap);
}
F(void, land)(JNIEnv *e, jclass k, jlong doc, jint layer, jlong piece, jint w, jint h, jfloatArray inv, jboolean nearest, jintArray out) {
  jfloat m[9];
  (*e)->GetFloatArrayRegion(e, inv, 0, 9, m);
  give(e, out, land(D, layer, (const uint32_t *) (intptr_t) piece, w, h, m, nearest));
}
F(void, landMesh)(JNIEnv *e, jclass k, jlong doc, jint layer, jlong piece, jint w, jint h, jint gw, jint gh, jfloatArray xy, jboolean nearest, jintArray out) {
  int n = (gw + 1) * (gh + 1) * 2;
  float *v = malloc((size_t) n * sizeof(float));
  if (!v) return;
  (*e)->GetFloatArrayRegion(e, xy, 0, n, v);
  give(e, out, land_mesh(D, layer, (const uint32_t *) (intptr_t) piece, w, h, gw, gh, v, nearest));
  free(v);
}

F(jboolean, crop)(JNIEnv *e, jclass k, jlong doc, jint x, jint y, jint w, jint h) { return (jboolean) doc_crop(D, x, y, w, h); }
F(jboolean, scale)(JNIEnv *e, jclass k, jlong doc, jint w, jint h) { return (jboolean) doc_scale(D, w, h); }

/* The whole drawing, or a layer, in a bitmap of any smaller size. */
F(void, shrink)(JNIEnv *e, jclass k, jlong doc, jint layer, jobject bitmap) {
  Pic p;
  if (!take(e, bitmap, &p)) return;
  if (layer > 0) shrink_px(D->layer[layer].px, D->w, D->h, p.px, p.w, p.h, p.stride);
  else shrink(D, p.px, p.w, p.h, p.stride);
  drop(e, bitmap);
}

/* The whole drawing at half its size, or at a quarter of it, whichever has the size of the bitmap: both are always ready, and are only copied. */
F(jboolean, glance)(JNIEnv *e, jclass k, jlong doc, jobject bitmap) {
  Pic p;
  Doc *d = D;
  if (!take(e, bitmap, &p)) return 0;
  int w = (d->w + 1) / 2, h = (d->h + 1) / 2;
  const uint32_t *px = d->half;
  if (p.w != w) {
    w = (w + 1) / 2;
    h = (h + 1) / 2;
    px = d->quarter;
  }
  int ok = p.w == w && p.h == h && px;
  if (ok) for (int y = 0; y < h; y++) memcpy(p.px + (size_t) y * p.stride, px + (size_t) y * w, (size_t) w * 4);
  drop(e, bitmap);
  return (jboolean) ok;
}

/* Only some of the layers, from..to in the order they are shown, over the paper or over nothing. */
F(void, some)(JNIEnv *e, jclass k, jlong doc, jint from, jint to, jint paper, jobject bitmap) {
  Pic p;
  Doc *d = D;
  if (!take(e, bitmap, &p)) return;
  /* A band at a time, so that no second copy of the drawing is needed. */
  int band = 256;
  uint32_t *room = malloc((size_t) d->w * (band + 8) * 4);
  if (room && p.w == d->w && p.h == d->h) compose_to(d, all_of(d), p.px, p.stride, turn(paper), from, to);
  else if (room)
    for (int y = 0; y < p.h; y++) {
      int y0 = (int) ((int64_t) y * d->h / p.h), y1 = MIN(d->h, MAX(y0 + 1, (int) ((int64_t) (y + 1) * d->h / p.h)));
      if (y1 - y0 > band) y1 = y0 + band;
      compose_to(d, box(0, y0, d->w, y1), room, d->w, turn(paper), from, to);
      shrink_px(room, d->w, y1 - y0, p.px + (size_t) y * p.stride, p.w, 1, p.stride);
    }
  free(room);
  drop(e, bitmap);
}

/* A picture becomes part of a layer, at x, y. */
F(void, put)(JNIEnv *e, jclass k, jlong doc, jint layer, jobject bitmap, jint x, jint y) {
  Pic p;
  Doc *d = D;
  if (!take(e, bitmap, &p)) return;
  Box r = meet(box(x, y, x + p.w, y + p.h), all_of(d));
  for (int j = r.t; j < r.b; j++) memcpy(d->layer[layer].px + (size_t) j * d->w + r.l, p.px + (size_t) (j - y) * p.stride + r.l - x, (size_t) MAX(0, r.r - r.l) * 4);
  drop(e, bitmap);
}
F(void, get)(JNIEnv *e, jclass k, jlong doc, jint layer, jobject bitmap) {
  Pic p;
  Doc *d = D;
  if (!take(e, bitmap, &p)) return;
  const uint32_t *px = layer > 0 ? d->layer[layer].px : d->comp;
  for (int j = 0; j < MIN(p.h, d->h); j++) memcpy(p.px + (size_t) j * p.stride, px + (size_t) j * d->w, (size_t) MIN(p.w, d->w) * 4);
  drop(e, bitmap);
}

/* A copy to write down later, while the drawing goes on. */
F(jlong, copy)(JNIEnv *e, jclass k, jlong doc, jint layer) {
  Doc *d = D;
  size_t n = (size_t) d->w * d->h * 4;
  const uint32_t *px = layer > 0 ? d->layer[layer].px : d->comp;
  uint32_t *o = px ? malloc(n) : 0;
  if (o) memcpy(o, px, n);
  return (jlong) (intptr_t) o;
}
F(jboolean, png)(JNIEnv *e, jclass k, jlong copy, jint w, jint h, jstring path) {
  const char *s = (*e)->GetStringUTFChars(e, path, 0);
  if (!s) return 0;
  int ok = copy && png_write((const uint32_t *) (intptr_t) copy, w, h, s);
  (*e)->ReleaseStringUTFChars(e, path, s);
  return (jboolean) ok;
}

/* Rows of a copy, without their alpha, for files that want their colours apart: r, g, b, a, or how much a mask shows. */
F(void, plane)(JNIEnv *e, jclass k, jlong copy, jint w, jint y, jint which, jbyteArray out) {
  const uint32_t *p = (const uint32_t *) (intptr_t) copy + (size_t) y * w;
  jbyte *o = (*e)->GetPrimitiveArrayCritical(e, out, 0);
  if (!o) return;
  if (which == 4)
    for (int x = 0; x < w; x++) {
      uint32_t m = p[x], g = (((m & 255) * 77 + (m >> 8 & 255) * 151 + (m >> 16 & 255) * 28) >> 8) + 255 - (m >> 24);
      o[x] = (jbyte) MIN(255u, g);
    }
  else for (int x = 0; x < w; x++) {
    uint32_t a = p[x] >> 24, v = p[x] >> (8 * which) & 255;
    o[x] = (jbyte) (which == 3 ? a : a == 0 ? 0 : a == 255 ? v : MIN(255u, (v * 255 + a / 2) / a));
  }
  (*e)->ReleasePrimitiveArrayCritical(e, out, o, 0);
}

/* Moving pictures. */
F(jlong, filmOpen)(JNIEnv *e, jclass k, jstring path, jint w, jint h, jint fps, jboolean gif) {
  const char *s = (*e)->GetStringUTFChars(e, path, 0);
  if (!s) return 0;
  Film *v = film_open(s, w, h, fps, gif);
  (*e)->ReleaseStringUTFChars(e, path, s);
  return (jlong) (intptr_t) v;
}
F(jboolean, filmShot)(JNIEnv *e, jclass k, jlong film, jobject bitmap, jint ticks) {
  Pic p;
  if (!film || !take(e, bitmap, &p)) return 0;
  int ok = film_shot((Film *) (intptr_t) film, p.px, p.stride, ticks);
  drop(e, bitmap);
  return (jboolean) ok;
}
F(jboolean, filmClose)(JNIEnv *e, jclass k, jlong film, jboolean commit) { return (jboolean) film_close((Film *) (intptr_t) film, commit); }

/* What goes behind the voice that reads. */
#define S ((Sound *) (intptr_t) sound)
F(jlong, soundNew)(JNIEnv *e, jclass k) { return (jlong) (intptr_t) sound_new(); }
F(void, soundFree)(JNIEnv *e, jclass k, jlong sound) { sound_free(S); }
F(void, soundScene)(JNIEnv *e, jclass k, jlong sound, jstring mood, jint intensity, jstring place) {
  const char *m = mood ? (*e)->GetStringUTFChars(e, mood, 0) : 0, *p = place ? (*e)->GetStringUTFChars(e, place, 0) : 0;
  sound_scene(S, m, intensity, p);
  if (m) (*e)->ReleaseStringUTFChars(e, mood, m);
  if (p) (*e)->ReleaseStringUTFChars(e, place, p);
}
F(void, soundSet)(JNIEnv *e, jclass k, jlong sound, jboolean music, jboolean effects) { sound_set(S, music, effects); }
F(jfloat, soundPlay)(JNIEnv *e, jclass k, jlong sound, jstring name, jint intensity) {
  const char *n = name ? (*e)->GetStringUTFChars(e, name, 0) : 0;
  float t = sound_play(S, n, intensity);
  if (n) (*e)->ReleaseStringUTFChars(e, name, n);
  return t;
}
F(void, soundDuck)(JNIEnv *e, jclass k, jlong sound, jboolean on) { sound_duck(S, on); }
F(void, soundStop)(JNIEnv *e, jclass k, jlong sound, jfloat time) { sound_stop(S, time); }
F(jboolean, soundBusy)(JNIEnv *e, jclass k, jlong sound) { return (jboolean) sound_busy(S); }
F(jint, soundFill)(JNIEnv *e, jclass k, jlong sound, jshortArray to, jint n) {
  jshort b[2048];
  n = sound_fill(S, b, n > 2048 ? 2048 : n);
  (*e)->SetShortArrayRegion(e, to, 0, n, b);
  return n;
}

F(void, preview)(JNIEnv *e, jclass k, jfloatArray brush, jint color, jobject bitmap, jboolean wave) {
  Pic p;
  jfloat b[B_N];
  (*e)->GetFloatArrayRegion(e, brush, 0, B_N, b);
  if (!take(e, bitmap, &p)) return;
  preview(b, turn(color), p.px, p.w, p.h, p.stride, wave);
  drop(e, bitmap);
}

/* From the password of MEGA to its key. */
F(jbyteArray, stretch)(JNIEnv *e, jclass k, jbyteArray password, jbyteArray salt, jint turns) {
  uint8_t out[64];
  jsize n = (*e)->GetArrayLength(e, password), m = (*e)->GetArrayLength(e, salt);
  jbyte *p = (*e)->GetByteArrayElements(e, password, 0), *s = (*e)->GetByteArrayElements(e, salt, 0);
  jbyteArray r = 0;
  if (p && s && (r = (*e)->NewByteArray(e, 64))) {
    key_stretch((const uint8_t *) p, (size_t) n, (const uint8_t *) s, (size_t) m, turns, out);
    (*e)->SetByteArrayRegion(e, r, 0, 64, (const jbyte *) out);
    memset(out, 0, sizeof out);
  }
  if (p) (*e)->ReleaseByteArrayElements(e, password, p, JNI_ABORT);
  if (s) (*e)->ReleaseByteArrayElements(e, salt, s, JNI_ABORT);
  return r;
}

F(jint, cash)(JNIEnv *e, jclass k, jbyteArray token, jint n) {
  jbyte t[48];
  if ((*e)->GetArrayLength(e, token) != 48) return -1;
  (*e)->GetByteArrayRegion(e, token, 0, 48, t);
  return (jint) key_cash((const uint8_t *) t, (uint32_t) n);
}

/* A shape or a grain from a picture: which place it has. */
F(jboolean, tip)(JNIEnv *e, jclass k, jboolean grain, jint place, jbyteArray px) {
  if ((*e)->GetArrayLength(e, px) != TIP * TIP) return JNI_FALSE;
  jbyte *p = (*e)->GetByteArrayElements(e, px, 0);
  if (!p) return JNI_FALSE;
  int ok = tip_put(grain, place, (const uint8_t *) p);
  (*e)->ReleaseByteArrayElements(e, px, p, JNI_ABORT);
  return ok ? JNI_TRUE : JNI_FALSE;
}

/* A shape or a grain, to choose from. */
F(void, texture)(JNIEnv *e, jclass k, jboolean grain, jint which, jobject bitmap) {
  Pic p;
  brisa_start();
  Tex *t = grain ? &brisa_grain[which] : &brisa_shape[which];
  if (!t->px || !take(e, bitmap, &p)) return;
  for (int y = 0; y < p.h; y++)
    for (int x = 0; x < p.w; x++) {
      int a = grain ? t->px[(y % t->side) * t->side + x % t->side] : t->px[y * t->side / p.h * t->side + x * t->side / p.w];
      p.px[(size_t) y * p.stride + x] = (uint32_t) a * 0x01010101u;
    }
  drop(e, bitmap);
}
