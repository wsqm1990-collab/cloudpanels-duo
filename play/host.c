#include "host.h"
#include "libretro.h"
#include <dlfcn.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#ifdef __ANDROID__
#include <android/log.h>
#endif

#define MOSTW 1024
#define MOSTH 512

Facts facts;
uint16_t *picture;
volatile unsigned picture_no;
volatile uint32_t pads[4], point, leaning;

static struct {
  void *lib;
  int loaded, open;
  void (*set_environment)(retro_environment_t);
  void (*set_video_refresh)(retro_video_refresh_t);
  void (*set_audio_sample)(retro_audio_sample_t);
  void (*set_audio_sample_batch)(retro_audio_sample_batch_t);
  void (*set_input_poll)(retro_input_poll_t);
  void (*set_input_state)(retro_input_state_t);
  void (*init)(void);
  void (*deinit)(void);
  void (*get_system_info)(struct retro_system_info *);
  void (*get_system_av_info)(struct retro_system_av_info *);
  void (*set_controller_port_device)(unsigned, unsigned);
  void (*reset)(void);
  void (*run)(void);
  size_t (*serialize_size)(void);
  bool (*serialize)(void *, size_t);
  bool (*unserialize)(const void *, size_t);
  bool (*load_game)(const struct retro_game_info *);
  void (*unload_game)(void);
  void *(*get_memory_data)(unsigned);
  size_t (*get_memory_size)(unsigned);
  int (*cloude_analog)(int); /* Only the PlayStation: see motores/pcsx.patch. */
} core;

typedef struct {
  char *key, *value;
  int mine;
} Option;

static Option *options;
static int many, room, changed;
static char sys_dir[1024], save_dir[1024], name[80];
static int kind = RETRO_PIXEL_FORMAT_0RGB1555, drawing = 1, hush;
static retro_audio_buffer_status_callback_t late;
static void *rom;
static uint32_t pressed[4];
/* The drawer of the discs, when the console has one; and the disc to begin with. */
static struct retro_disk_control_ext_callback drawer;
static unsigned first;
static char first_path[1024];
/* How much the game shakes the controller now, of each of its two motors; whether the PlayStation has the one that shakes, that also has two
   sticks; and whether the cross moves the left one. */
static uint16_t motor[2];
static int dual, stick;

/* The choices of an engine: what the app wants comes before what the engine suggests. */
static void option(const char *key, const char *value, int mine) {
  if (!key || !value) return;
  for (int i = 0; i < many; i++)
    if (!strcmp(options[i].key, key)) {
      if (options[i].mine && !mine) return;
      if (!strcmp(options[i].value, value)) return;
      free(options[i].value);
      options[i].value = strdup(value);
      options[i].mine = mine;
      changed = 1;
      return;
    }
  if (many == room) options = realloc(options, (size_t) (room = room ? room * 2 : 64) * sizeof *options);
  options[many++] = (Option) {strdup(key), strdup(value), mine};
  changed = 1;
}

/* The controller of the first player. */
static void hand(void) { core.set_controller_port_device(0, dual ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_ANALOG, 1) : RETRO_DEVICE_JOYPAD); }

void host_option(const char *key, const char *value) {
  int yes = !strcmp(value, "enabled");
  /* These two are not of the engine. */
  if (!strcmp(key, "host_stick")) {
    stick = yes;
    return;
  }
  if (strcmp(key, "host_dualshock")) {
    option(key, value, 1);
    return;
  }
  if (yes == dual) return;
  dual = yes;
  motor[0] = motor[1] = 0;
  if (core.open) hand();
}

/* The oldest way: "What it is; first|second|third", where the first is the usual one. */
static void old_option(const char *key, const char *text) {
  const char *a = text ? strstr(text, "; ") : NULL;
  if (!a) return;
  a += 2;
  size_t n = strcspn(a, "|");
  char v[256];
  if (n >= sizeof v) return;
  memcpy(v, a, n);
  v[n] = 0;
  option(key, v, 0);
}

static void said(enum retro_log_level level, const char *fmt, ...) {
#if defined(__ANDROID__) && defined(LOUD)
  va_list a;
  va_start(a, fmt);
  __android_log_vprint(level >= RETRO_LOG_ERROR ? ANDROID_LOG_ERROR : ANDROID_LOG_INFO, "Jogar", fmt, a);
  va_end(a);
#elif !defined(__ANDROID__)
  if (!getenv("LOUD")) return;
  va_list a;
  va_start(a, fmt);
  vfprintf(stderr, fmt, a);
  va_end(a);
#endif
}

static retro_time_t now(void) {
  struct timespec t;
  clock_gettime(CLOCK_MONOTONIC, &t);
  return (retro_time_t) t.tv_sec * 1000000 + t.tv_nsec / 1000;
}

static uint64_t powers(void) {
#if defined(__ARM_NEON) || defined(__ARM_NEON__)
  return RETRO_SIMD_NEON | RETRO_SIMD_VFPV3;
#else
  return 0;
#endif
}

static retro_perf_tick_t ticks(void) { return (retro_perf_tick_t) now(); }
static void nothing(struct retro_perf_counter *c) { (void) c; }
static void nothing2(void) {}

static void measure(const struct retro_game_geometry *g) {
  facts.aspect = g->aspect_ratio > 0 ? g->aspect_ratio : g->base_height ? (float) g->base_width / g->base_height : 4 / 3.f;
}

/* Two motors: a heavy one, and a light one. The one of the tablet does for both. */
static bool shakes(unsigned port, enum retro_rumble_effect which, uint16_t strength) {
  if (port || which > RETRO_RUMBLE_WEAK) return false;
  motor[which] = strength;
  return true;
}

static bool world(unsigned cmd, void *d) {
  switch (cmd) {
    case RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE: ((struct retro_rumble_interface *) d)->set_rumble_state = shakes; return true;
    case RETRO_ENVIRONMENT_GET_CAN_DUPE: *(bool *) d = true; return true;
    case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS: return true;
    case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
      kind = *(const enum retro_pixel_format *) d;
      return kind == RETRO_PIXEL_FORMAT_0RGB1555 || kind == RETRO_PIXEL_FORMAT_XRGB8888 || kind == RETRO_PIXEL_FORMAT_RGB565;
    case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY: *(const char **) d = sys_dir; return true;
    case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY: *(const char **) d = save_dir; return true;
    case RETRO_ENVIRONMENT_GET_LOG_INTERFACE: ((struct retro_log_callback *) d)->log = said; return true;
    case RETRO_ENVIRONMENT_GET_LANGUAGE: *(unsigned *) d = RETRO_LANGUAGE_ENGLISH; return true;
    case RETRO_ENVIRONMENT_GET_PERF_INTERFACE:
      *(struct retro_perf_callback *) d = (struct retro_perf_callback) {now, powers, ticks, nothing, nothing, nothing, nothing2};
      return true;
    case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION: *(unsigned *) d = 2; return true;
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
      for (const struct retro_core_option_v2_definition *o = ((const struct retro_core_options_v2 *) d)->definitions; o && o->key; o++) option(o->key, o->default_value ? o->default_value : o->values[0].value, 0);
      return true;
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL: return world(RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2, ((const struct retro_core_options_v2_intl *) d)->us);
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
      for (const struct retro_core_option_definition *o = d; o && o->key; o++) option(o->key, o->default_value ? o->default_value : o->values[0].value, 0);
      return true;
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL: return world(RETRO_ENVIRONMENT_SET_CORE_OPTIONS, (void *) ((const struct retro_core_options_intl *) d)->us);
    case RETRO_ENVIRONMENT_SET_VARIABLES:
      for (const struct retro_variable *v = d; v && v->key; v++) old_option(v->key, v->value);
      return true;
    case RETRO_ENVIRONMENT_SET_VARIABLE:
      if (d) option(((const struct retro_variable *) d)->key, ((const struct retro_variable *) d)->value, 0);
      return true;
    case RETRO_ENVIRONMENT_GET_VARIABLE: {
      struct retro_variable *v = d;
      v->value = NULL;
      for (int i = 0; i < many; i++) if (v->key && !strcmp(options[i].key, v->key)) v->value = options[i].value;
      return v->value != NULL;
    }
    case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: *(bool *) d = changed; changed = 0; return true;
    case RETRO_ENVIRONMENT_SET_GEOMETRY: measure(d); return true;
    case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO: {
      const struct retro_system_av_info *a = d;
      measure(&a->geometry);
      facts.fps = a->timing.fps;
      facts.rate = a->timing.sample_rate;
      return true;
    }
    case RETRO_ENVIRONMENT_GET_DISK_CONTROL_INTERFACE_VERSION: *(unsigned *) d = 1; return true;
    case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
      memset(&drawer, 0, sizeof drawer);
      if (d) memcpy(&drawer, d, sizeof(struct retro_disk_control_callback));
      return true;
    case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
      if (d) drawer = *(const struct retro_disk_control_ext_callback *) d;
      return true;
    case RETRO_ENVIRONMENT_SET_AUDIO_BUFFER_STATUS_CALLBACK: late = d ? ((const struct retro_audio_buffer_status_callback *) d)->callback : NULL; return true;
    case RETRO_ENVIRONMENT_GET_AUDIO_VIDEO_ENABLE: *(int *) d = (drawing ? 1 : 0) | (hush ? 0 : 2); return true;
    case RETRO_ENVIRONMENT_SET_MINIMUM_AUDIO_LATENCY:
    case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
    case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
    case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:
    case RETRO_ENVIRONMENT_SET_PERFORMANCE_LEVEL:
    case RETRO_ENVIRONMENT_SET_SERIALIZATION_QUIRKS:
    case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
    case RETRO_ENVIRONMENT_SET_SUPPORT_ACHIEVEMENTS:
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
    case RETRO_ENVIRONMENT_SET_MESSAGE:
    case RETRO_ENVIRONMENT_SET_MESSAGE_EXT: return true;
    default: return false;
  }
}

static void seen(const void *d, unsigned w, unsigned h, size_t pitch) {
  if (!d || !drawing || !w || !h || w > MOSTW || h > MOSTH) return;
  uint16_t *o = picture;
  const uint8_t *s = d;
  if (kind == RETRO_PIXEL_FORMAT_RGB565) {
    for (unsigned y = 0; y < h; y++, s += pitch, o += w) memcpy(o, s, w * 2);
  } else if (kind == RETRO_PIXEL_FORMAT_XRGB8888) {
    for (unsigned y = 0; y < h; y++, s += pitch, o += w) {
      const uint32_t *p = (const uint32_t *) s;
      for (unsigned x = 0; x < w; x++) o[x] = (uint16_t) ((p[x] >> 8 & 0xf800) | (p[x] >> 5 & 0x07e0) | (p[x] >> 3 & 0x1f));
    }
  } else {
    for (unsigned y = 0; y < h; y++, s += pitch, o += w) {
      const uint16_t *p = (const uint16_t *) s;
      for (unsigned x = 0; x < w; x++) o[x] = (uint16_t) ((p[x] << 1 & 0xffc0) | (p[x] & 0x1f));
    }
  }
  facts.w = (int) w;
  facts.h = (int) h;
  picture_no++;
}

static void sound(int16_t l, int16_t r) {
  int16_t v[2] = {l, r};
  if (!hush) mix_push(v, 1);
}

static size_t sounds(const int16_t *d, size_t n) {
  if (!hush) mix_push(d, n);
  return n;
}

static void poll(void) {}

static int16_t held(unsigned port, unsigned device, unsigned index, unsigned id) {
  if (port >= 4) return 0;
  uint32_t now = pressed[port];
  switch (device & RETRO_DEVICE_MASK) {
    case RETRO_DEVICE_JOYPAD: return id == RETRO_DEVICE_ID_JOYPAD_MASK ? (int16_t) now : (int16_t) (now >> id & 1);
    case RETRO_DEVICE_ANALOG:
      /* The sticks of the first controller, on the screen or in the hands, little by little; and, if he wants it, the cross as the left one,
         all at once. */
      if (port || index > RETRO_DEVICE_INDEX_ANALOG_RIGHT || id > RETRO_DEVICE_ID_ANALOG_Y) return 0;
      int lean = (int8_t) (leaning >> (index * 2 + id) * 8);
      if (index != RETRO_DEVICE_INDEX_ANALOG_LEFT || !stick || leaning & 0xffff) return (int16_t) (lean * 258);
      if (id == RETRO_DEVICE_ID_ANALOG_X) return (int16_t) (((int) (now >> RETRO_DEVICE_ID_JOYPAD_RIGHT & 1) - (int) (now >> RETRO_DEVICE_ID_JOYPAD_LEFT & 1)) * 32767);
      return (int16_t) (((int) (now >> RETRO_DEVICE_ID_JOYPAD_DOWN & 1) - (int) (now >> RETRO_DEVICE_ID_JOYPAD_UP & 1)) * 32767);
    case RETRO_DEVICE_POINTER: {
      uint32_t p = point;
      if (index || !(p & 1)) return 0;
      if (id == RETRO_DEVICE_ID_POINTER_X) return (int16_t) ((int) (p & 0xfffe) - 32768);
      if (id == RETRO_DEVICE_ID_POINTER_Y) return (int16_t) ((int) (p >> 16) - 32768);
      return id == RETRO_DEVICE_ID_POINTER_PRESSED || id == RETRO_DEVICE_ID_POINTER_COUNT;
    }
    default: return 0;
  }
}

static int find(void *to, const char *symbol) {
  void *f = dlsym(core.lib, symbol);
  memcpy(to, &f, sizeof f);
  return f != NULL;
}

int host_open(const char *engine, const char *game, const char *sys, const char *save) {
  host_close();
  if (!picture) picture = calloc(MOSTW * MOSTH, 2);
  snprintf(sys_dir, sizeof sys_dir, "%s", sys);
  snprintf(save_dir, sizeof save_dir, "%s", save);
  core.lib = dlopen(engine, RTLD_NOW | RTLD_LOCAL);
  if (!core.lib) {
    said(RETRO_LOG_ERROR, "%s\n", dlerror());
    return 1;
  }
  int ok = 1;
#define F(x) ok &= find(&core.x, "retro_" #x)
  F(set_environment); F(set_video_refresh); F(set_audio_sample); F(set_audio_sample_batch); F(set_input_poll); F(set_input_state);
  F(init); F(deinit); F(get_system_info); F(get_system_av_info); F(set_controller_port_device); F(reset); F(run);
  F(serialize_size); F(serialize); F(unserialize); F(load_game); F(unload_game); F(get_memory_data); F(get_memory_size);
#undef F
  find(&core.cloude_analog, "retro_cloude_analog");
  if (!ok) {
    host_close();
    return 1;
  }
  kind = RETRO_PIXEL_FORMAT_0RGB1555;
  late = NULL;
  memset(&drawer, 0, sizeof drawer);
  facts = (Facts) {60, 48000, 4 / 3.f, 0, 0};
  struct retro_system_info si = {0};
  core.get_system_info(&si);
  snprintf(name, sizeof name, "%s %s", si.library_name ? si.library_name : "", si.library_version ? si.library_version : "");
  core.set_environment(world);
  core.set_video_refresh(seen);
  core.set_audio_sample(sound);
  core.set_audio_sample_batch(sounds);
  core.set_input_poll(poll);
  core.set_input_state(held);
  core.init();
  core.loaded = 1;
  if (first && drawer.set_initial_image) drawer.set_initial_image(first, first_path);
  struct retro_game_info g = {game, NULL, 0, NULL};
  FILE *f = fopen(game, "rb");
  long n = 0;
  if (f) {
    fseek(f, 0, SEEK_END);
    n = ftell(f);
    rewind(f);
  }
  if (n <= 0) {
    if (f) fclose(f);
    host_close();
    return 2;
  }
  if (!si.need_fullpath) {
    /* A Super Nintendo cartridge is made of blocks of 32 KB, and the engine forgets a last one that is not whole: when the
       empty end of the file was cut off, it is given back. */
    size_t all = (size_t) n;
    if (!strncmp(name, "Snes9x", 6) && n % 8192 && n % 8192 != 512) all = (all + 32767) & ~(size_t) 32767;
    rom = calloc(all, 1);
    if (!rom || fread(rom, 1, (size_t) n, f) != (size_t) n) {
      fclose(f);
      host_close();
      return 2;
    }
    g.data = rom;
    g.size = all;
  }
  fclose(f);
  if (!core.load_game(&g)) {
    host_close();
    return 3;
  }
  core.open = 1;
  struct retro_system_av_info a;
  memset(&a, 0, sizeof a);
  core.get_system_av_info(&a);
  measure(&a.geometry);
  if (a.timing.fps > 1) facts.fps = a.timing.fps;
  if (a.timing.sample_rate > 1000) facts.rate = a.timing.sample_rate;
  hand();
  core.set_controller_port_device(1, RETRO_DEVICE_JOYPAD);
  return 0;
}

void host_close(void) {
  motor[0] = motor[1] = 0;
  if (core.open) core.unload_game();
  if (core.loaded) core.deinit();
  if (core.lib) dlclose(core.lib);
  memset(&core, 0, sizeof core);
  free(rom);
  rom = NULL;
}

void host_first(int i, const char *path) {
  first = i > 0 ? (unsigned) i : 0;
  snprintf(first_path, sizeof first_path, "%s", path);
}

int host_discs(int *now) {
  int n = core.open && drawer.get_num_images ? (int) drawer.get_num_images() : 0;
  *now = n && drawer.get_image_index ? (int) drawer.get_image_index() : 0;
  return n;
}

int host_disc(int i) {
  if (!core.open || !drawer.set_eject_state || !drawer.set_image_index) return 0;
  int ok = drawer.set_eject_state(true) && drawer.set_image_index((unsigned) i);
  return drawer.set_eject_state(false) && ok;
}

void host_reset(void) {
  motor[0] = motor[1] = 0;
  if (core.open) core.reset();
}

int host_analog(int want) { return core.open && core.cloude_analog ? core.cloude_analog(want) : 0; }

int host_shake(void) {
  /* The light one is only on or off, and is felt less. */
  int heavy = motor[RETRO_RUMBLE_STRONG] >> 8, light = (motor[RETRO_RUMBLE_WEAK] >> 8) * 5 / 8;
  return heavy > light ? heavy : light;
}

void host_run(int draw) {
  if (!core.open) return;
  drawing = draw;
  for (int i = 0; i < 4; i++) pressed[i] = combo_beat(i, pads[i]);
  core.run();
}

void host_hush(int on) { hush = on; }

void host_late(int full) { if (late) late(full >= 0, full < 0 ? 0 : (unsigned) full, full >= 0 && full < 25); }

const char *host_name(void) { return name; }

size_t host_size(void) { return core.open ? core.serialize_size() : 0; }
int host_keep(void *to, size_t n) { return core.open && core.serialize(to, n); }
int host_back(const void *from, size_t n) {
  /* What shook then is said again only when it changes. */
  motor[0] = motor[1] = 0;
  return core.open && core.unserialize(from, n);
}

void *host_memory(int which, size_t *n) {
  unsigned id = which ? RETRO_MEMORY_RTC : RETRO_MEMORY_SAVE_RAM;
  *n = core.open ? core.get_memory_size(id) : 0;
  return *n ? core.get_memory_data(id) : NULL;
}

uint32_t host_sum(const void *p, size_t n) {
  const uint8_t *b = p;
  uint32_t s = 2166136261u;
  for (size_t i = 0; i < n; i++) s = (s ^ b[i]) * 16777619u;
  return s;
}
