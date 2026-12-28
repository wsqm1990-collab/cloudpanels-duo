/* PBKDF2 with HMAC-SHA-512. MEGA wants a hundred thousand turns: here they take a second or two of this processor, and
   from Java they would take many more. */
#include "key.h"
#include <string.h>

static const uint64_t K[80] = {
  0x428a2f98d728ae22ull, 0x7137449123ef65cdull, 0xb5c0fbcfec4d3b2full, 0xe9b5dba58189dbbcull,
  0x3956c25bf348b538ull, 0x59f111f1b605d019ull, 0x923f82a4af194f9bull, 0xab1c5ed5da6d8118ull,
  0xd807aa98a3030242ull, 0x12835b0145706fbeull, 0x243185be4ee4b28cull, 0x550c7dc3d5ffb4e2ull,
  0x72be5d74f27b896full, 0x80deb1fe3b1696b1ull, 0x9bdc06a725c71235ull, 0xc19bf174cf692694ull,
  0xe49b69c19ef14ad2ull, 0xefbe4786384f25e3ull, 0x0fc19dc68b8cd5b5ull, 0x240ca1cc77ac9c65ull,
  0x2de92c6f592b0275ull, 0x4a7484aa6ea6e483ull, 0x5cb0a9dcbd41fbd4ull, 0x76f988da831153b5ull,
  0x983e5152ee66dfabull, 0xa831c66d2db43210ull, 0xb00327c898fb213full, 0xbf597fc7beef0ee4ull,
  0xc6e00bf33da88fc2ull, 0xd5a79147930aa725ull, 0x06ca6351e003826full, 0x142929670a0e6e70ull,
  0x27b70a8546d22ffcull, 0x2e1b21385c26c926ull, 0x4d2c6dfc5ac42aedull, 0x53380d139d95b3dfull,
  0x650a73548baf63deull, 0x766a0abb3c77b2a8ull, 0x81c2c92e47edaee6ull, 0x92722c851482353bull,
  0xa2bfe8a14cf10364ull, 0xa81a664bbc423001ull, 0xc24b8b70d0f89791ull, 0xc76c51a30654be30ull,
  0xd192e819d6ef5218ull, 0xd69906245565a910ull, 0xf40e35855771202aull, 0x106aa07032bbd1b8ull,
  0x19a4c116b8d2d0c8ull, 0x1e376c085141ab53ull, 0x2748774cdf8eeb99ull, 0x34b0bcb5e19b48a8ull,
  0x391c0cb3c5c95a63ull, 0x4ed8aa4ae3418acbull, 0x5b9cca4f7763e373ull, 0x682e6ff3d6b2b8a3ull,
  0x748f82ee5defb2fcull, 0x78a5636f43172f60ull, 0x84c87814a1f0ab72ull, 0x8cc702081a6439ecull,
  0x90befffa23631e28ull, 0xa4506cebde82bde9ull, 0xbef9a3f7b2c67915ull, 0xc67178f2e372532bull,
  0xca273eceea26619cull, 0xd186b8c721c0c207ull, 0xeada7dd6cde0eb1eull, 0xf57d4f7fee6ed178ull,
  0x06f067aa72176fbaull, 0x0a637dc5a2c898a6ull, 0x113f9804bef90daeull, 0x1b710b35131c471bull,
  0x28db77f523047d84ull, 0x32caab7b40c72493ull, 0x3c9ebe0a15c9bebcull, 0x431d67c49c100d4cull,
  0x4cc5d4becb3e42b6ull, 0x597f299cfc657e2aull, 0x5fcb6fab3ad6faecull, 0x6c44198c4a475817ull,
};

static const uint64_t START[8] = {
  0x6a09e667f3bcc908ull, 0xbb67ae8584caa73bull, 0x3c6ef372fe94f82bull, 0xa54ff53a5f1d36f1ull,
  0x510e527fade682d1ull, 0x9b05688c2b3e6c1full, 0x1f83d9abfb41bd6bull, 0x5be0cd19137e2179ull,
};

static uint64_t right(uint64_t x, int n) {
  return x >> n | x << (64 - n);
}

/* One block, already as sixteen numbers. It is used up. */
static void mix(uint64_t h[8], uint64_t w[16]) {
  uint64_t a = h[0], b = h[1], c = h[2], d = h[3], e = h[4], f = h[5], g = h[6], i = h[7];
  for (int t = 0; t < 80; t++) {
    if (t > 15) {
      uint64_t x = w[(t + 1) & 15], y = w[(t + 14) & 15];
      w[t & 15] += (right(x, 1) ^ right(x, 8) ^ x >> 7) + w[(t + 9) & 15] + (right(y, 19) ^ right(y, 61) ^ y >> 6);
    }
    uint64_t p = i + (right(e, 14) ^ right(e, 18) ^ right(e, 41)) + (g ^ (e & (f ^ g))) + K[t] + w[t & 15];
    uint64_t q = (right(a, 28) ^ right(a, 34) ^ right(a, 39)) + ((a & b) | (c & (a | b)));
    i = g;
    g = f;
    f = e;
    e = d + p;
    d = c;
    c = b;
    b = a;
    a = p + q;
  }
  h[0] += a;
  h[1] += b;
  h[2] += c;
  h[3] += d;
  h[4] += e;
  h[5] += f;
  h[6] += g;
  h[7] += i;
}

static void block(uint64_t h[8], const uint8_t b[128]) {
  uint64_t w[16];
  for (int i = 0; i < 16; i++) {
    w[i] = 0;
    for (int k = 0; k < 8; k++) w[i] = w[i] << 8 | b[8 * i + k];
  }
  mix(h, w);
}

/* The rest of a message, when some of it went before. */
static void finish(uint64_t h[8], size_t before, const uint8_t *m, size_t n) {
  uint8_t b[128];
  uint64_t bits = (uint64_t) (before + n) * 8;
  for (; n >= 128; m += 128, n -= 128) block(h, m);
  memset(b, 0, 128);
  if (n) memcpy(b, m, n);
  b[n] = 0x80;
  if (n >= 112) {
    block(h, b);
    memset(b, 0, 128);
  }
  for (int i = 0; i < 8; i++) b[127 - i] = (uint8_t) (bits >> 8 * i);
  block(h, b);
}

static void write(const uint64_t h[8], uint8_t out[64]) {
  for (int i = 0; i < 64; i++) out[i] = (uint8_t) (h[i / 8] >> (56 - 8 * (i & 7)));
}

/* HMAC of 64 bytes, with the two halves of the key taken in before. */
static void again(const uint64_t in[8], const uint64_t out[8], uint64_t u[8]) {
  uint64_t w[16], h[8];
  for (int half = 0; half < 2; half++) {
    memcpy(w, u, 64);
    w[8] = 1ull << 63;
    memset(w + 9, 0, 48);
    w[15] = (128 + 64) * 8;
    memcpy(h, half ? out : in, 64);
    mix(h, w);
    memcpy(u, h, 64);
  }
}

void key_stretch(const uint8_t *password, size_t n, const uint8_t *salt, size_t m, int turns, uint8_t out[64]) {
  uint8_t key[128] = {0}, b[128], first[64];
  uint64_t in[8], after[8], u[8], sum[8];
  if (n > 128) {
    memcpy(u, START, 64);
    finish(u, 0, password, n);
    write(u, key);
  } else if (n)
    memcpy(key, password, n);
  memcpy(in, START, 64);
  memcpy(after, START, 64);
  for (int i = 0; i < 128; i++) b[i] = key[i] ^ 0x36;
  block(in, b);
  for (int i = 0; i < 128; i++) b[i] = key[i] ^ 0x5c;
  block(after, b);
  /* The first turn takes the salt and the number of the piece: there is only one. */
  uint8_t head[260];
  if (m > 256) m = 256;
  memcpy(head, salt, m);
  memcpy(head + m, "\0\0\0\1", 4);
  memcpy(u, in, 64);
  finish(u, 128, head, m + 4);
  write(u, first);
  memcpy(u, after, 64);
  finish(u, 128, first, 64);
  memcpy(sum, u, 64);
  for (int i = 1; i < turns; i++) {
    again(in, after, u);
    for (int k = 0; k < 8; k++) sum[k] ^= u[k];
  }
  write(sum, out);
  volatile uint8_t *wipe = key;
  for (int i = 0; i < 128; i++) wipe[i] = b[i] = 0;
}
