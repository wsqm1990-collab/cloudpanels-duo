/* Between Java and the files that have others inside. See Crate.java. */
#include "pack.h"
#include <jni.h>
#include <stdlib.h>
#include <string.h>

#define F(type, name) JNIEXPORT type JNICALL Java_os_cloudpanels_play_Crate_##name

/* ---- Where the bytes come from: the files of these paths or, without them, something far away, that Java asks for ---- */

typedef struct {
  pack_source s;
  JNIEnv *e;
  jobject from;
  jmethodID read;
  jbyteArray hold;
} far;

enum { SOME = 1 << 18 };

static int64_t far_read(pack_source *s, int64_t at, void *to, size_t most) {
  far *f = (far *)s;
  JNIEnv *e = f->e;
  jint n;
  if ((*e)->ExceptionCheck(e)) return -1;
  n = (*e)->CallIntMethod(e, f->from, f->read, (jlong)at, f->hold, (jint)(most < SOME ? most : SOME));
  if ((*e)->ExceptionCheck(e) || n <= 0 || n > SOME) return -1;
  (*e)->GetByteArrayRegion(e, f->hold, 0, n, to);
  return n;
}

typedef struct {
  pack_source *files;
  far f;
} place;

static pack_source *from(JNIEnv *e, place *p, jobjectArray paths, jobject blocks) {
  memset(p, 0, sizeof *p);
  if (paths) {
    const char *path[256];
    jstring s[256];
    jint i, n = (*e)->GetArrayLength(e, paths), got = 0;
    if (n > 256) return NULL;
    for (i = 0; i < n; i++) {
      s[i] = (*e)->GetObjectArrayElement(e, paths, i);
      path[i] = s[i] ? (*e)->GetStringUTFChars(e, s[i], NULL) : NULL;
      got += path[i] != NULL;
    }
    if (got == n) p->files = pack_files(path, n);
    for (i = 0; i < n; i++) {
      if (path[i]) (*e)->ReleaseStringUTFChars(e, s[i], path[i]);
      if (s[i]) (*e)->DeleteLocalRef(e, s[i]);
    }
    return p->files;
  } else {
    jclass k = (*e)->GetObjectClass(e, blocks);
    jmethodID size = (*e)->GetMethodID(e, k, "size", "()J");
    p->f.e = e;
    p->f.from = blocks;
    p->f.read = (*e)->GetMethodID(e, k, "read", "(J[BI)I");
    p->f.hold = (*e)->NewByteArray(e, SOME);
    if (!size || !p->f.read || !p->f.hold) return NULL;
    p->f.s.size = (*e)->CallLongMethod(e, blocks, size);
    p->f.s.read = far_read;
    /* Each time that it asks takes a while, and most of the times a little is enough. */
    p->f.s.first = 1 << 15;
    p->f.s.most = SOME;
    return (*e)->ExceptionCheck(e) ? NULL : &p->f.s;
  }
}

/* ---- What is asked ------------------------------------------------------------------------------------------------------ */

F(void, room)(JNIEnv *e, jclass k, jstring folder) {
  const char *s = (*e)->GetStringUTFChars(e, folder, NULL);
  if (s) pack_room(s);
  if (s) (*e)->ReleaseStringUTFChars(e, folder, s);
}

F(jstring, said)(JNIEnv *e, jclass k) {
  /* In small letters of the first alphabet: a name inside a message could be of any other. */
  char b[256];
  size_t i;
  strncpy(b, pack_said(), sizeof b - 1);
  b[sizeof b - 1] = 0;
  for (i = 0; b[i]; i++) if (b[i] < 32 || b[i] > 126) b[i] = '?';
  return (*e)->NewStringUTF(e, b);
}

typedef struct {
  JNIEnv *e;
  jobject to;
  jmethodID add;
} told;

static int tell(void *of, int i, const char *name, int64_t size) {
  told *t = of;
  JNIEnv *e = t->e;
  jsize n = (jsize)strlen(name);
  jbyteArray b;
  jboolean more = JNI_FALSE;
  if ((*e)->ExceptionCheck(e)) return 0;
  b = (*e)->NewByteArray(e, n);
  if (!b) return 0;
  (*e)->SetByteArrayRegion(e, b, 0, n, (const jbyte *)name);
  more = (*e)->CallBooleanMethod(e, t->to, t->add, b, (jlong)size);
  (*e)->DeleteLocalRef(e, b);
  return more && !(*e)->ExceptionCheck(e);
}

F(jint, list)(JNIEnv *e, jclass k, jobjectArray paths, jobject blocks, jobject to) {
  place p;
  told t = {e, to, NULL};
  pack_source *s = from(e, &p, paths, blocks);
  jint why = PACK_FAR;
  if (s) t.add = (*e)->GetMethodID(e, (*e)->GetObjectClass(e, to), "add", "([BJ)Z");
  if (s && t.add) why = pack_list(s, tell, &t);
  pack_close(p.files);
  return why;
}

F(jint, head)(JNIEnv *e, jclass k, jobjectArray paths, jobject blocks, jint at, jbyteArray to) {
  place p;
  pack_source *s = from(e, &p, paths, blocks);
  jsize most = (*e)->GetArrayLength(e, to);
  char *b = malloc((size_t)most + 1);
  int64_t n = -PACK_FAR;
  if (s && b) n = pack_head(s, at, b, (size_t)most);
  if (n > 0 && !(*e)->ExceptionCheck(e)) (*e)->SetByteArrayRegion(e, to, 0, (jsize)n, (const jbyte *)b);
  free(b);
  pack_close(p.files);
  return (jint)n;
}

typedef struct {
  JNIEnv *e;
  jobjectArray to;
  jint n, left;
  char path[1024];
  jobject going;
  jmethodID out;
  jlong all;
} carried;

static const char *where(void *of, int i, int64_t size, int *enough) {
  carried *c = of;
  JNIEnv *e = c->e;
  jstring s;
  const char *p;
  (void)size;
  if (i >= c->n || c->left == 0) {
    *enough = 1;
    return NULL;
  }
  s = (*e)->GetObjectArrayElement(e, c->to, i);
  if (!s) return NULL;
  p = (*e)->GetStringUTFChars(e, s, NULL);
  c->path[0] = 0;
  if (p && strlen(p) < sizeof c->path) strcpy(c->path, p);
  if (p) (*e)->ReleaseStringUTFChars(e, s, p);
  (*e)->DeleteLocalRef(e, s);
  if (--c->left == 0) *enough = 1;
  return c->path;
}

static int goes(void *of, int64_t done) {
  carried *c = of;
  JNIEnv *e = c->e;
  if ((*e)->ExceptionCheck(e)) return 0;
  return !c->going || ((*e)->CallBooleanMethod(e, c->going, c->out, (jlong)done, c->all) && !(*e)->ExceptionCheck(e));
}

static void listens(JNIEnv *e, carried *c, jobject going, jlong all) {
  c->e = e;
  c->going = going;
  c->all = all;
  if (going) c->out = (*e)->GetMethodID(e, (*e)->GetObjectClass(e, going), "out", "(JJ)Z");
}

/* ---- One after the other: Java says where each one goes when its turn comes ---------------------------------------------- */

typedef struct {
  JNIEnv *e;
  jobject to;
  jmethodID where, out;
  char path[1024];
} followed;

static const char *follow(void *of, int i, int64_t size, int *enough) {
  followed *f = of;
  JNIEnv *e = f->e;
  jstring s;
  const char *p;
  f->path[0] = 0;
  *enough = 1;
  if ((*e)->ExceptionCheck(e)) return NULL;
  s = (*e)->CallObjectMethod(e, f->to, f->where, (jint)i, (jlong)size);
  if ((*e)->ExceptionCheck(e)) return NULL;
  *enough = 0;
  if (!s) return NULL;
  p = (*e)->GetStringUTFChars(e, s, NULL);
  if (p && strlen(p) < sizeof f->path) strcpy(f->path, p);
  if (p) (*e)->ReleaseStringUTFChars(e, s, p);
  (*e)->DeleteLocalRef(e, s);
  /* No name at all: that was enough. */
  if (!f->path[0]) *enough = 1;
  return f->path[0] ? f->path : NULL;
}

static int follows(void *of, int64_t done) {
  followed *f = of;
  JNIEnv *e = f->e;
  return !(*e)->ExceptionCheck(e) && (*e)->CallBooleanMethod(e, f->to, f->out, (jlong)done) && !(*e)->ExceptionCheck(e);
}

F(jint, each)(JNIEnv *e, jclass k, jobjectArray paths, jobject blocks, jobject to) {
  place p;
  followed f = {e, to, NULL, NULL, {0}};
  pack_source *s = from(e, &p, paths, blocks);
  jint why = PACK_FAR;
  if (s) {
    jclass t = (*e)->GetObjectClass(e, to);
    f.where = (*e)->GetMethodID(e, t, "where", "(IJ)Ljava/lang/String;");
    f.out = f.where ? (*e)->GetMethodID(e, t, "out", "(J)Z") : NULL;
  }
  if (f.out) why = pack_out(s, follow, follows, &f);
  pack_close(p.files);
  return why;
}

F(jint, out)(JNIEnv *e, jclass k, jobjectArray paths, jobjectArray to, jobject going, jlong all) {
  place p;
  carried c;
  jint i, why = PACK_FAR;
  pack_source *s = from(e, &p, paths, NULL);
  memset(&c, 0, sizeof c);
  c.to = to;
  c.n = (*e)->GetArrayLength(e, to);
  for (i = 0; i < c.n; i++) {
    jobject o = (*e)->GetObjectArrayElement(e, to, i);
    c.left += o != NULL;
    if (o) (*e)->DeleteLocalRef(e, o);
  }
  listens(e, &c, going, all);
  if (s && (!going || c.out)) why = pack_out(s, where, goes, &c);
  pack_close(p.files);
  return why;
}
