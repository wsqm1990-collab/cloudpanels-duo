#!/usr/bin/env bash
# O mesmo ensaio do motor e dos sons, agora com o código que vai para o tablet: ARM de 32 bits, com e sem
# NEON, montado com as mesmas opções de build.sh, num processador como o dele (Cortex-A9) simulado.
set -euo pipefail
cd "$(dirname "$0")/.."
NDK="${DUO_NDK:-${ANDROID_SDK_ROOT:-$ANDROID_HOME}/ndk/25.2.9519653}/toolchains/llvm/prebuilt/linux-x86_64/bin"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
Q=$(command -v qemu-arm-static || command -v qemu-arm || true); [ -n "$Q" ] || { echo "falta o qemu-user"; exit 1; }
"$Q" --version | head -1
# O alvo é o 29 só para o programa de ensaio poder ser um arquivo solto; as opções da máquina são as mesmas.
W="-std=gnu99 -O3 -ffast-math -fomit-frame-pointer -marm -mfloat-abi=softfp -w -static"
for v in "brisa vfpv3-d16 cortex-a9,neon=off,vfp-d32=off" "brisaneon neon cortex-a9"; do
  read -r nome fpu cpu <<< "$v"
  "$NDK/clang" --target=armv7a-linux-androideabi29 $W -mfpu="$fpu" native/{core,brush,tools,png,film}.c tests/motor/motor.c -o "$T/motor" -lz -lm
  "$NDK/clang" --target=armv7a-linux-androideabi29 $W -mfpu="$fpu" native/sound.c tests/motor/som.c -o "$T/som" -lm
  mkdir -p "$T/$nome"
  echo "== $nome ($fpu, $cpu)"
  time "$Q" -cpu "$cpu" "$T/motor" "$T/$nome" assets/pinceis.txt
  time "$Q" -cpu "$cpu" "$T/som"
done
