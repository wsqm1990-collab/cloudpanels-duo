/* CLOUDE OS: written by hand, as cmake would: only the part that reads. */
#define JPEG_LIB_VERSION 62
#define LIBJPEG_TURBO_VERSION 2.1.5.1
#define LIBJPEG_TURBO_VERSION_NUMBER 2001005
#define D_ARITH_CODING_SUPPORTED 1
#define MEM_SRCDST_SUPPORTED 1
#if defined(__arm__) && defined(__ARM_NEON__)
#define WITH_SIMD 1
#endif
#define BITS_IN_JSAMPLE 8
