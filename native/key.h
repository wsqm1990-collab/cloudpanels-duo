/* From a password to a key, the way MEGA does it. */
#ifndef KEY_H
#define KEY_H
#include <stddef.h>
#include <stdint.h>

/* PBKDF2 with HMAC-SHA-512, the first 64 bytes. */
void key_stretch(const uint8_t *password, size_t n, const uint8_t *salt, size_t m, int turns, uint8_t out[64]);

#endif
