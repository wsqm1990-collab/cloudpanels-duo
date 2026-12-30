#!/usr/bin/env bash
# Monta o que abre as páginas das HQs: a libjpeg-turbo, só a parte que lê, e a ponte dela.
# Uso: CPU="opções da máquina" fontes.sh "<compilador>" <saída> [mais fontes e opções]
set -euo pipefail
cd "$(dirname "$0")"
CC="$1"; TO="$2"; shift 2
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
F="jcomapi jdapimin jdapistd jdatasrc jdcoefct jdcolor jddctmgr jdhuff jdinput jdmainct jdmarker jdmaster jdmerge jdphuff jdpostct jdsample jerror jidctflt jidctfst jidctint jidctred jmemmgr jmemnobs jquant1 jquant2 jutils jdarith jaricom"
SIMD=""
# No ARM do tablet, as contas mais pesadas são feitas de oito em oito.
if echo | $CC ${CPU:-} -dM -E - | grep -q '__ARM_NEON__'; then SIMD="jdcolor-neon jdmerge-neon jdsample-neon jidctfst-neon jidctint-neon jidctred-neon jccolor-neon jcgray-neon jcsample-neon jfdctfst-neon jfdctint-neon jquanti-neon jcphuff-neon aarch32/jsimd aarch32/jchuff-neon"; else F="$F jsimd_none"; fi
O="-O3 -fPIC -fvisibility=hidden -ffunction-sections -fdata-sections -w -Ijpeg"
n=0
for f in $F; do $CC ${CPU:-} $O -c "jpeg/$f.c" -o "$T/$f.o" & n=$((n + 1)); [ $((n % 4)) -ne 0 ] || wait; done
for f in $SIMD; do $CC ${CPU:-} $O -Ijpeg/simd/arm -Ijpeg/simd -c "jpeg/simd/arm/$f.c" -o "$T/s-$(basename "$f").o" & n=$((n + 1)); [ $((n % 4)) -ne 0 ] || wait; done
wait
$CC ${CPU:-} -std=gnu11 -O3 -fPIC -fvisibility=hidden -ffunction-sections -Wall -Wno-unused-parameter -Wno-parentheses -I. -c plate.c -o "$T/plate.o"
$CC ${CPU:-} -std=gnu11 -O2 -fPIC -I. -Wall -Wno-unused-parameter -Wno-parentheses -o "$TO" "$T"/*.o "$@" -lm
