/* PNG, written a row at a time: a large layer never needs a second copy of itself. */
#include "inner.h"
#include <stdio.h>
#include <zlib.h>

static void be(uint8_t *p, uint32_t v) {
  p[0] = (uint8_t) (v >> 24);
  p[1] = (uint8_t) (v >> 16);
  p[2] = (uint8_t) (v >> 8);
  p[3] = (uint8_t) v;
}

static int chunk(FILE *f, const char *name, const uint8_t *data, uint32_t n) {
  uint8_t h[8], c[4];
  be(h, n);
  memcpy(h + 4, name, 4);
  uint32_t crc = (uint32_t) crc32(0, h + 4, 4);
  if (n) crc = (uint32_t) crc32(crc, data, n);
  be(c, crc);
  return fwrite(h, 1, 8, f) == 8 && (!n || fwrite(data, 1, n, f) == n) && fwrite(c, 1, 4, f) == 4;
}

int png_write(const uint32_t *px, int w, int h, const char *path) {
  FILE *f = fopen(path, "wb");
  if (!f) return 0;
  size_t row = (size_t) w * 4 + 1, room = 65536;
  uint8_t *line = malloc(row * 2), *out = malloc(room), head[13];
  z_stream z;
  memset(&z, 0, sizeof(z));
  int ok = line && out && deflateInit(&z, 2) == Z_OK, alive = ok;
  static const uint8_t sign[8] = {137, 80, 78, 71, 13, 10, 26, 10};
  be(head, (uint32_t) w);
  be(head + 4, (uint32_t) h);
  head[8] = 8;
  head[9] = 6;
  head[10] = head[11] = head[12] = 0;
  ok = ok && fwrite(sign, 1, 8, f) == 8 && chunk(f, "IHDR", head, 13);
  if (ok) {
    z.next_out = out;
    z.avail_out = (uInt) room;
    uint8_t *raw = line + row;
    for (int y = 0; y <= h && ok; y++) {
      int last = y == h;
      if (!last) {
        const uint32_t *p = px + (size_t) y * w;
        for (int x = 0; x < w; x++) {
          uint32_t q = p[x], a = q >> 24;
          for (int i = 0; i < 3; i++) {
            uint32_t v = q >> (8 * i) & 255;
            raw[4 * x + i] = (uint8_t) (a == 255 || !a ? (a ? v : 0) : MIN(255u, (v * 255 + a / 2) / a));
          }
          raw[4 * x + 3] = (uint8_t) a;
        }
        /* Each point by its difference from the one before: flat colours shrink to nothing. */
        line[0] = 1;
        for (int i = 0; i < 4; i++) line[1 + i] = raw[i];
        for (size_t i = 4; i < (size_t) w * 4; i++) line[1 + i] = (uint8_t) (raw[i] - raw[i - 4]);
        z.next_in = line;
        z.avail_in = (uInt) row;
      }
      for (;;) {
        int r = deflate(&z, last ? Z_FINISH : Z_NO_FLUSH);
        if (r == Z_STREAM_ERROR) {
          ok = 0;
          break;
        }
        if (z.avail_out == 0 || last) {
          uint32_t n = (uint32_t) (room - z.avail_out);
          if (n) ok = chunk(f, "IDAT", out, n);
          z.next_out = out;
          z.avail_out = (uInt) room;
          if (last && r == Z_STREAM_END || !ok) break;
          continue;
        }
        if (!last && z.avail_in == 0) break;
      }
    }
    ok = ok && chunk(f, "IEND", 0, 0);
  }
  if (alive) deflateEnd(&z);
  free(line);
  free(out);
  if (fclose(f)) ok = 0;
  if (!ok) remove(path);
  return ok;
}
