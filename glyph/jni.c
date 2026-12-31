/* The letters of a page of a PDF, one by one, for os.cloudpanels.books.Pdf. The library that draws the pages is already in the app, and it
   knows how to tell them; what comes with it for Java only draws. Here its functions are found by their names, and nothing else is done. */
#include <dlfcn.h>
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>

#define F(type, name) JNIEXPORT type JNICALL Java_os_cloudpanels_books_Pdf_##name

static void *(*load_)(void *page);
static void (*close_)(void *text);
static int (*count_)(void *text);
static unsigned (*letter_)(void *text, int i);
static void (*box_)(void *text, int i, double *left, double *right, double *bottom, double *top);
static double (*size_)(void *text, int i);

F(jboolean, ready)(JNIEnv *e, jclass k) {
  if (size_) return JNI_TRUE;
  void *lib = dlopen("libmodpdfium.so", RTLD_NOW);
  if (!lib) return JNI_FALSE;
  load_ = (void *(*)(void *)) dlsym(lib, "FPDFText_LoadPage");
  close_ = (void (*)(void *)) dlsym(lib, "FPDFText_ClosePage");
  count_ = (int (*)(void *)) dlsym(lib, "FPDFText_CountChars");
  letter_ = (unsigned (*)(void *, int)) dlsym(lib, "FPDFText_GetUnicode");
  box_ = (void (*)(void *, int, double *, double *, double *, double *)) dlsym(lib, "FPDFText_GetCharBox");
  if (load_ && close_ && count_ && letter_ && box_) size_ = (double (*)(void *, int)) dlsym(lib, "FPDFText_GetFontSize");
  return size_ != NULL;
}

/* page: as the library knows it. 0: it has no letters that can be read. */
F(jlong, text)(JNIEnv *e, jclass k, jlong page) { return page ? (jlong) (intptr_t) load_((void *) (intptr_t) page) : 0; }

F(jint, count)(JNIEnv *e, jclass k, jlong text) {
  int n = count_((void *) (intptr_t) text);
  return n < 0 ? 0 : n > 60000 ? 60000 : n;
}

/* What each one is; its box (left, bottom, right, top); and its size. */
F(void, read)(JNIEnv *e, jclass k, jlong text, jcharArray letters, jfloatArray boxes, jfloatArray sizes, jint n) {
  void *t = (void *) (intptr_t) text;
  jchar *c = malloc(n * sizeof(jchar) + 1);
  jfloat *b = malloc(4 * n * sizeof(jfloat) + 1), *s = malloc(n * sizeof(jfloat) + 1);
  if (c && b && s) {
    for (int i = 0; i < n; i++) {
      unsigned u = letter_(t, i);
      double l = 0, r = 0, d = 0, a = 0;
      box_(t, i, &l, &r, &d, &a);
      c[i] = u > 0xffff ? 0xfffd : (jchar) u;
      b[4 * i] = (jfloat) l;
      b[4 * i + 1] = (jfloat) d;
      b[4 * i + 2] = (jfloat) r;
      b[4 * i + 3] = (jfloat) a;
      s[i] = (jfloat) size_(t, i);
    }
    (*e)->SetCharArrayRegion(e, letters, 0, n, c);
    (*e)->SetFloatArrayRegion(e, boxes, 0, 4 * n, b);
    (*e)->SetFloatArrayRegion(e, sizes, 0, n, s);
  }
  free(c);
  free(b);
  free(s);
}

F(void, shut)(JNIEnv *e, jclass k, jlong text) { close_((void *) (intptr_t) text); }
