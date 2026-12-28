/* The sum MEGA asks of who enters: SHA-256 of a number and of the same 48 bytes, over and over, twelve megabytes for each
   try, until one comes out small enough. After the first block there are only three different ones, so what each of them
   puts into the rounds is worked out only once: that is about a third of the work. */
#include "key.h"
#include <string.h>

#define TIMES 262144 /* the token */
#define BLOCKS (48u * TIMES / 64) /* the ones that are full; after them comes the end, with 4 bytes */

static const uint32_t K[64] = {
  0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
  0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
  0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
  0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
  0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
  0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
  0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
  0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2,
};

static uint32_t right(uint32_t x, int n) {
  return x >> n | x << (32 - n);
}

/* From the 64 bytes to what goes into each of the 64 rounds. */
static void spread(const uint8_t b[64], uint32_t kw[64]) {
  uint32_t w[64];
  for (int t = 0; t < 64; t++) {
    if (t < 16) w[t] = (uint32_t) b[4 * t] << 24 | (uint32_t) b[4 * t + 1] << 16 | (uint32_t) b[4 * t + 2] << 8 | b[4 * t + 3];
    else {
      uint32_t x = w[t - 15], y = w[t - 2];
      w[t] = w[t - 16] + (right(x, 7) ^ right(x, 18) ^ x >> 3) + w[t - 7] + (right(y, 17) ^ right(y, 19) ^ y >> 10);
    }
    kw[t] = w[t] + K[t];
  }
}

/* x holds b ^ c from the round before. */
#define ROUND(a, b, c, d, e, f, g, h, x, y, i)              \
  h += kw[i] + (g ^ (e & (f ^ g)));                         \
  h += right(e ^ right(e, 5) ^ right(e, 19), 6);            \
  d += h;                                                   \
  h += right(a ^ right(a, 11) ^ right(a, 20), 2);           \
  y = a ^ b;                                                \
  h += b ^ (x & y);

static void mix(uint32_t s[8], const uint32_t *kw) {
  uint32_t a = s[0], b = s[1], c = s[2], d = s[3], e = s[4], f = s[5], g = s[6], h = s[7], x = b ^ c, y;
  for (int t = 0; t < 64; t += 8, kw += 8) {
    ROUND(a, b, c, d, e, f, g, h, x, y, 0)
    ROUND(h, a, b, c, d, e, f, g, y, x, 1)
    ROUND(g, h, a, b, c, d, e, f, x, y, 2)
    ROUND(f, g, h, a, b, c, d, e, y, x, 3)
    ROUND(e, f, g, h, a, b, c, d, x, y, 4)
    ROUND(d, e, f, g, h, a, b, c, y, x, 5)
    ROUND(c, d, e, f, g, h, a, b, x, y, 6)
    ROUND(b, c, d, e, f, g, h, a, y, x, 7)
  }
  s[0] += a;
  s[1] += b;
  s[2] += c;
  s[3] += d;
  s[4] += e;
  s[5] += f;
  s[6] += g;
  s[7] += h;
}

uint32_t key_cash(const uint8_t token[48], uint32_t n) {
  uint32_t s[8] = {0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19};
  uint32_t kw[64], turn[3][64];
  uint8_t b[64], twice[112];
  memcpy(twice, token, 48);
  memcpy(twice + 48, token, 48);
  memcpy(twice + 96, token, 16);
  /* The number, and the first 60 bytes. From there on each block starts 16 bytes later in the token. */
  for (int i = 0; i < 4; i++) b[i] = (uint8_t) (n >> 8 * i);
  memcpy(b + 4, twice, 60);
  spread(b, kw);
  mix(s, kw);
  for (int i = 0; i < 3; i++) spread(twice + 12 + 16 * i, turn[i]);
  for (uint32_t i = 1; i < BLOCKS; i++) mix(s, turn[(i - 1) % 3]);
  uint64_t bits = (48ull * TIMES + 4) * 8;
  memset(b, 0, 64);
  memcpy(b, token + 44, 4);
  b[4] = 0x80;
  for (int i = 0; i < 8; i++) b[63 - i] = (uint8_t) (bits >> 8 * i);
  spread(b, kw);
  mix(s, kw);
  return s[0];
}
