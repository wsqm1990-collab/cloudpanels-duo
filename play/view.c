/*
 * The picture of the game on the screen. The console drew a few hundred points a line, and the tablet has more: each
 * filter is a way of filling the ones between. Around the picture, when there is room, a light with its colours.
 */
#include "host.h"
#include "view.h"
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <stdlib.h>
#include <string.h>

#define SIDE 1024
#define ROWS 1024
#define GW 16
#define GH 12

static EGLDisplay dpy = EGL_NO_DISPLAY;
static EGLConfig config;
static EGLContext ctx = EGL_NO_CONTEXT;
static EGLSurface surf = EGL_NO_SURFACE;
static ANativeWindow *win;
static int sw, sh, px, py, pw, ph, filter, glow = 1, ready;
/* plain: the chip is not to be used, or does not want to be. */
static int plain;
/* Whether the chip counts finely enough, inside a picture, to know where each point of the game begins. */
static int fine;
static GLuint tex[3], light, prog[5];
/* Where each program has what it is told. */
static struct {
  GLint box, part, pic, all, big;
} has[5];
static int turn;
static float lit[GW * GH * 3];

static const char *VERTEX =
    "attribute vec2 at;"
    "uniform vec4 box, part;"
    "varying vec2 uv;"
    "void main() { uv = at * part.xy + part.zw; gl_Position = vec4(at * box.zw + box.xy, 0.0, 1.0); }";

#define HEAD                                                                                                  \
  "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n"      \
  "varying vec2 uv; uniform sampler2D pic; uniform vec2 all, big, out_;"

/* all: the size of the texture; big: how many points of the screen each one of the game takes. */
static const char *FRAGMENT[5] = {
    /* Crisp: every point is a clean square, and only the seam between two of them is mixed, so that all look the same size. */
    HEAD "void main() { vec2 p = uv * all, c = fract(p) - 0.5, r = 0.5 - 0.5 / big;"
         " vec2 f = (c - clamp(c, -r, r)) * big + 0.5; gl_FragColor = texture2D(pic, (floor(p) + f) / all); }",
    /* Soft. */
    HEAD "void main() { gl_FragColor = texture2D(pic, uv); }",
    /* An old television: lines, the phosphor in threes, and brighter where it is bright. With less than three rows for each line of the
     * game, the dark one would fall now here and now there, and that makes wide bands: then it is every other row of the screen. */
    HEAD "void main() { vec2 p = uv * all; float y = fract(p.y) - 0.5; vec2 q = vec2(p.x, floor(p.y) + 0.5 + y * abs(y) * 1.6);"
         " vec3 c = texture2D(pic, q / all).rgb; float b = dot(c, vec3(0.3, 0.6, 0.1));"
         " float d = big.y < 2.6 ? 0.5 * step(1.0, mod(gl_FragCoord.y, 2.0)) * step(1.5, big.y) : smoothstep(0.12, 0.5, abs(y));"
         " float s = 1.0 - (1.0 - b * 0.55) * 0.62 * d;"
         " float m = mod(gl_FragCoord.x, 3.0); vec3 t = vec3(m < 1.0 ? 1.06 : 0.9, m >= 1.0 && m < 2.0 ? 1.06 : 0.9, m >= 2.0 ? 1.06 : 0.9);"
         " gl_FragColor = vec4(c * s * t * 1.16, 1.0); }",
    /* The screen of a pocket console: a fine net between the points. */
    HEAD "void main() { vec2 p = uv * all, c = abs(fract(p) - 0.5); vec2 e = smoothstep(vec2(0.5) - 1.1 / big, vec2(0.5) - 0.1 / big, c);"
         " vec3 k = texture2D(pic, (floor(p) + 0.5) / all).rgb; float n = max(e.x, e.y) * step(2.0, big.x);"
         " gl_FragColor = vec4(mix(k, k * 0.62 + 0.05, n), 1.0); }",
    /* The light around. */
    HEAD "void main() { vec2 d = abs(uv - 0.5) * 2.0; gl_FragColor = vec4(texture2D(pic, uv).rgb * (1.0 - 0.55 * max(d.x * d.x, d.y * d.y)), 1.0); }"};

static GLuint shader(GLenum kind, const char *text) {
  GLuint s = glCreateShader(kind);
  GLint ok = 0;
  glShaderSource(s, 1, &text, NULL);
  glCompileShader(s);
  glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
  if (ok) return s;
  glDeleteShader(s);
  return 0;
}

static GLuint program(const char *fragment) {
  GLuint v = shader(GL_VERTEX_SHADER, VERTEX), f = shader(GL_FRAGMENT_SHADER, fragment), p = 0;
  GLint ok = 0;
  if (v && f) {
    p = glCreateProgram();
    glAttachShader(p, v);
    glAttachShader(p, f);
    glBindAttribLocation(p, 0, "at");
    glLinkProgram(p);
    glGetProgramiv(p, GL_LINK_STATUS, &ok);
    if (!ok) {
      glDeleteProgram(p);
      p = 0;
    }
  }
  if (v) glDeleteShader(v);
  if (f) glDeleteShader(f);
  return p;
}

static int start(void) {
  if (dpy != EGL_NO_DISPLAY) return 1;
  dpy = eglGetDisplay(EGL_DEFAULT_DISPLAY);
  if (dpy == EGL_NO_DISPLAY || !eglInitialize(dpy, NULL, NULL)) return 0;
  EGLint n = 0;
  const EGLint deep[] = {EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL_SURFACE_TYPE, EGL_WINDOW_BIT, EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_NONE};
  const EGLint plain[] = {EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL_SURFACE_TYPE, EGL_WINDOW_BIT, EGL_RED_SIZE, 5, EGL_GREEN_SIZE, 6, EGL_BLUE_SIZE, 5, EGL_NONE};
  if ((!eglChooseConfig(dpy, deep, &config, 1, &n) || !n) && (!eglChooseConfig(dpy, plain, &config, 1, &n) || !n)) return 0;
  const EGLint two[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
  ctx = eglCreateContext(dpy, config, EGL_NO_CONTEXT, two);
  return ctx != EGL_NO_CONTEXT;
}

static void things(void) {
  for (int i = 0; i < 5; i++) prog[i] = program(FRAGMENT[i]);
  if (!prog[CRISP]) prog[CRISP] = prog[SOFT];
  for (int i = 0; i < 5; i++) {
    if (!prog[i]) prog[i] = prog[SOFT];
    has[i].box = glGetUniformLocation(prog[i], "box");
    has[i].part = glGetUniformLocation(prog[i], "part");
    has[i].pic = glGetUniformLocation(prog[i], "pic");
    has[i].all = glGetUniformLocation(prog[i], "all");
    has[i].big = glGetUniformLocation(prog[i], "big");
  }
  glGenTextures(3, tex);
  glGenTextures(1, &light);
  for (int i = 0; i < 4; i++) {
    glBindTexture(GL_TEXTURE_2D, i < 3 ? tex[i] : light);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    if (i < 3) glTexImage2D(GL_TEXTURE_2D, 0, GL_RGB, SIDE, ROWS, 0, GL_RGB, GL_UNSIGNED_SHORT_5_6_5, NULL);
  }
  GLint range[2] = {0, 0}, bits = 0;
  glGetShaderPrecisionFormat(GL_FRAGMENT_SHADER, GL_HIGH_FLOAT, range, &bits);
  fine = bits >= 16;
  glDisable(GL_DEPTH_TEST);
  glDisable(GL_BLEND);
  glEnable(GL_DITHER);
  glPixelStorei(GL_UNPACK_ALIGNMENT, 2);
  ready = 1;
}

void view_plain(int yes) { plain = yes; }

static void leave(void) {
  if (surf == EGL_NO_SURFACE) return;
  eglMakeCurrent(dpy, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
  eglDestroySurface(dpy, surf);
  surf = EGL_NO_SURFACE;
}

/* The picture as it is, with black around for it to have the shape of the window; and whoever puts the windows together makes
   it larger. */
static int bw, bh;

static int simple(void) {
  int w = facts.w, h = facts.h;
  if (!win || w <= 0 || h <= 0 || !picture) return 0;
  if (sw <= 0 || pw <= 0 || ph <= 0) return 0;
  int nw = (int) ((long long) w * sw / pw), nh = (int) ((long long) h * sh / ph);
  if (nw < w) nw = w;
  if (nh < h) nh = h;
  if (nw != bw || nh != bh) {
    if (ANativeWindow_setBuffersGeometry(win, nw, nh, WINDOW_FORMAT_RGB_565)) return 0;
    bw = nw;
    bh = nh;
  }
  ANativeWindow_Buffer b;
  if (ANativeWindow_lock(win, &b, NULL)) return 0;
  int x = (int) ((long long) px * nw / sw), y = (int) ((long long) py * nh / sh);
  if (x + w > b.width) x = b.width - w;
  if (y + h > b.height) y = b.height - h;
  for (int j = 0; j < b.height; j++) {
    uint16_t *line = (uint16_t *) b.bits + (size_t) j * b.stride;
    if (x < 0 || y < 0 || j < y || j >= y + h) memset(line, 0, (size_t) b.width * 2);
    else {
      memset(line, 0, (size_t) x * 2);
      memcpy(line + x, picture + (size_t) (j - y) * w, (size_t) w * 2);
      memset(line + x + w, 0, (size_t) (b.width - x - w) * 2);
    }
  }
  return !ANativeWindow_unlockAndPost(win);
}

int view_window(ANativeWindow *w) {
  leave();
  if (win) ANativeWindow_release(win);
  win = w;
  if (!w) return 1;
  bw = bh = 0;
  ANativeWindow_setBuffersGeometry(w, 0, 0, 0); /* first its own size again: the one of before stays in it */
  sw = ANativeWindow_getWidth(w);
  sh = ANativeWindow_getHeight(w);
  if (!plain && !start()) plain = 1;
  if (plain) return 1;
  EGLint format = 0;
  eglGetConfigAttrib(dpy, config, EGL_NATIVE_VISUAL_ID, &format);
  ANativeWindow_setBuffersGeometry(w, 0, 0, format);
  surf = eglCreateWindowSurface(dpy, config, w, NULL);
  if (surf == EGL_NO_SURFACE || !eglMakeCurrent(dpy, surf, surf, ctx)) {
    leave();
    plain = 1;
    return 1;
  }
  eglSwapInterval(dpy, 1);
  eglQuerySurface(dpy, surf, EGL_WIDTH, &sw);
  eglQuerySurface(dpy, surf, EGL_HEIGHT, &sh);
  if (!ready) things();
  if (!prog[SOFT]) {
    /* It has a chip, but the chip did not understand not even the simplest thing. */
    leave();
    plain = 1;
  }
  return 1;
}

void view_size(int *w, int *h) {
  *w = sw;
  *h = sh;
}

void view_place(int x, int y, int w, int h) {
  px = x;
  py = y;
  pw = w;
  ph = h;
}

void view_look(int f, int g) {
  filter = f < 0 || f > POCKET ? CRISP : f;
  glow = g;
}

static void quad(int i, float x, float y, float w, float h, float u, float v) {
  static const GLfloat at[] = {0, 0, 1, 0, 0, 1, 1, 1};
  glUseProgram(prog[i]);
  glUniform4f(has[i].box, x, y, w, h);
  glUniform4f(has[i].part, u, v, 0, 0);
  glUniform1i(has[i].pic, 0);
  glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 0, at);
  glEnableVertexAttribArray(0);
  glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
}

/* A few points of the picture, which come and go slowly, are enough for the light around it. */
static void shine(int w, int h) {
  uint8_t out[GW * GH * 3];
  for (int y = 0; y < GH; y++)
    for (int x = 0; x < GW; x++) {
      int r = 0, g = 0, b = 0;
      for (int k = 0; k < 6; k++) {
        const uint16_t c = picture[(y * h + h / 8 + (k / 3) * h / 2) / GH * w + (x * w + (k % 3) * w / 3) / GW];
        r += c >> 11;
        g += c >> 5 & 63;
        b += c & 31;
      }
      float *l = lit + (y * GW + x) * 3;
      l[0] += (r * 255.f / 186 - l[0]) * .12f;
      l[1] += (g * 255.f / 378 - l[1]) * .12f;
      l[2] += (b * 255.f / 186 - l[2]) * .12f;
      for (int k = 0; k < 3; k++) out[(y * GW + x) * 3 + k] = (uint8_t) (l[k] * .42f);
    }
  glBindTexture(GL_TEXTURE_2D, light);
  glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
  glTexImage2D(GL_TEXTURE_2D, 0, GL_RGB, GW, GH, 0, GL_RGB, GL_UNSIGNED_BYTE, out);
  glPixelStorei(GL_UNPACK_ALIGNMENT, 2);
}

int view_draw(void) {
  if (plain) return simple();
  if (surf == EGL_NO_SURFACE) return 0;
  int w = facts.w, h = facts.h, room = pw < sw - 8 || ph < sh - 8;
  glViewport(0, 0, sw, sh);
  if (w <= 0 || h <= 0 || h > ROWS || w > SIDE || !picture) {
    glClearColor(0, 0, 0, 1);
    glClear(GL_COLOR_BUFFER_BIT);
    return eglSwapBuffers(dpy, surf);
  }
  if (room && glow) {
    shine(w, h);
    /* Only around: under the picture nobody would see it, and the chip has little time. */
    int right = sw - px - pw, below = sh - py - ph;
    glEnable(GL_SCISSOR_TEST);
    for (int i = 0; i < 4; i++) {
      int x = i == 1 ? px + pw : 0, y = i == 2 ? sh - py : 0, wide = i == 0 ? px : i == 1 ? right : sw, high = i < 2 ? sh : i == 2 ? py : below;
      if (wide <= 0 || high <= 0) continue;
      glScissor(x, y, wide, high);
      quad(4, -1, 1, 2, -2, 1, 1);
    }
    glDisable(GL_SCISSOR_TEST);
  } else if (room) {
    glClearColor(0, 0, 0, 1);
    glClear(GL_COLOR_BUFFER_BIT);
  }
  turn = (turn + 1) % 3;
  glBindTexture(GL_TEXTURE_2D, tex[turn]);
  glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGB, GL_UNSIGNED_SHORT_5_6_5, picture);
  /* One line more at the edges, so that what is beyond the picture is not mixed into it. */
  if (h < ROWS) glTexSubImage2D(GL_TEXTURE_2D, 0, 0, h, w, 1, GL_RGB, GL_UNSIGNED_SHORT_5_6_5, picture + (h - 1) * w);
  if (w < SIDE) {
    static uint16_t edge[ROWS];
    for (int y = 0; y < h; y++) edge[y] = picture[y * w + w - 1];
    glTexSubImage2D(GL_TEXTURE_2D, 0, w, 0, 1, h, GL_RGB, GL_UNSIGNED_SHORT_5_6_5, edge);
  }
  int how = fine ? filter : SOFT;
  GLint near = !fine && (filter == CRISP || filter == POCKET) ? GL_NEAREST : GL_LINEAR;
  glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, near);
  glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, near);
  glUseProgram(prog[how]);
  glUniform2f(has[how].all, SIDE, ROWS);
  glUniform2f(has[how].big, (float) pw / w, (float) ph / h);
  quad(how, 2.f * px / sw - 1, 1 - 2.f * py / sh, 2.f * pw / sw, -2.f * ph / sh, (float) w / SIDE, (float) h / ROWS);
  return eglSwapBuffers(dpy, surf);
}
