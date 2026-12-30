/* Between Java and the pages (os.cloudpanels.reader.Plate). */
#include "plate.h"
#include <android/bitmap.h>
#include <jni.h>
#include <string.h>

#define F(type, name) JNIEXPORT type JNICALL Java_os_cloudpanels_reader_Plate_##name

/* What was being opened is not wanted any more. Only for the one that heeds it. */
static volatile int stop_;

static int stopped(void *x) {
  (void) x;
  return stop_;
}

F(void, stop)(JNIEnv *e, jclass k, jboolean yes) { stop_ = yes; }

/* out: its size in the file, and as it is kept. */
F(jlong, open)(JNIEnv *e, jclass k, jbyteArray data, jint most, jint wide, jboolean half, jboolean heeds, jintArray out) {
  jbyte *b = (*e)->GetByteArrayElements(e, data, NULL);
  if (!b) return 0;
  Page *p = page_jpeg((const uint8_t *) b, (size_t) (*e)->GetArrayLength(e, data), most, wide, half, heeds ? stopped : NULL, NULL);
  (*e)->ReleaseByteArrayElements(e, data, b, JNI_ABORT);
  if (!p) return 0;
  jint v[4] = {p->w, p->h, p->pw, p->ph};
  (*e)->SetIntArrayRegion(e, out, 0, 4, v);
  return (jlong) (intptr_t) p;
}

F(jboolean, size)(JNIEnv *e, jclass k, jbyteArray data, jintArray out) {
  jbyte *b = (*e)->GetByteArrayElements(e, data, NULL);
  if (!b) return 0;
  int w, h, ok = page_size((const uint8_t *) b, (size_t) (*e)->GetArrayLength(e, data), &w, &h);
  (*e)->ReleaseByteArrayElements(e, data, b, JNI_ABORT);
  if (!ok) return 0;
  jint v[2] = {w, h};
  (*e)->SetIntArrayRegion(e, out, 0, 2, v);
  return 1;
}

/* One that Android opened, because it is not a JPEG. */
F(jlong, from)(JNIEnv *e, jclass k, jobject bitmap) {
  AndroidBitmapInfo i;
  void *px;
  if (AndroidBitmap_getInfo(e, bitmap, &i) < 0 || i.format != ANDROID_BITMAP_FORMAT_RGB_565 && i.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return 0;
  Page *p = page_new((int) i.width, (int) i.height);
  if (!p) return 0;
  if (AndroidBitmap_lockPixels(e, bitmap, &px) < 0) {
    page_free(p);
    return 0;
  }
  for (uint32_t y = 0; y < i.height; y++) {
    const uint8_t *line = (const uint8_t *) px + (size_t) y * i.stride;
    if (i.format == ANDROID_BITMAP_FORMAT_RGB_565) memcpy(p->px + (size_t) y * i.width, line, (size_t) i.width * 2);
    else page_line(p, (int) y, line);
  }
  AndroidBitmap_unlockPixels(e, bitmap);
  page_halve(p);
  return (jlong) (intptr_t) p;
}

/* Into a bitmap of the 565 kind, at (left, top) of it. */
F(jboolean, part)(JNIEnv *e, jclass k, jlong page, jobject bitmap, jint left, jint top, jint w, jint h, jdouble x, jdouble y, jdouble sx, jdouble sy, jboolean keen) {
  AndroidBitmapInfo i;
  void *px;
  if (!page || AndroidBitmap_getInfo(e, bitmap, &i) < 0 || i.format != ANDROID_BITMAP_FORMAT_RGB_565 || left < 0 || top < 0 || w < 1 || h < 1 ||
      (uint32_t) (left + w) > i.width || (uint32_t) (top + h) > i.height || AndroidBitmap_lockPixels(e, bitmap, &px) < 0) return 0;
  int stride = (int) (i.stride / 2), ok = page_part((const Page *) (intptr_t) page, (uint16_t *) px + (size_t) top * stride + left, stride, w, h, x, y, sx, sy, keen);
  AndroidBitmap_unlockPixels(e, bitmap);
  return (jboolean) ok;
}

F(void, shut)(JNIEnv *e, jclass k, jlong page) { page_free((Page *) (intptr_t) page); }
