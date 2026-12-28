/* The two long sums of entering in MEGA. */
#ifndef KEY_H
#define KEY_H
#include <stddef.h>
#include <stdint.h>

/* PBKDF2 with HMAC-SHA-512, the first 64 bytes. */
void key_stretch(const uint8_t *password, size_t n, const uint8_t *salt, size_t m, int turns, uint8_t out[64]);

/* One try at the answer MEGA waits for: the first 32 bits of what comes out. */
uint32_t key_cash(const uint8_t token[48], uint32_t n);

#endif
