#!/usr/bin/env bash
# O mesmo ensaio do motor e dos sons, agora com o código que vai para o tablet: ARM de 32 bits, nas duas
# versões (com e sem NEON), com as opções de build.sh, num processador como o dele (Cortex-A9) simulado.
set -euo pipefail
cd "$(dirname "$0")/.."
NDK="${DUO_NDK:-${ANDROID_SDK_ROOT:-$ANDROID_HOME}/ndk/25.2.9519653}/toolchains/llvm/prebuilt/linux-x86_64/bin"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
Q=$(command -v qemu-arm-static || command -v qemu-arm || true); [ -n "$Q" ] || { echo "falta o qemu-user"; exit 1; }
"$Q" --version | head -1
# O alvo é o 29 só para o programa de ensaio poder ser um arquivo solto; as opções da máquina são as mesmas.
W="-std=gnu99 -O3 -ffast-math -fomit-frame-pointer -marm -mfloat-abi=softfp -w -static"
for v in "brisa vfpv3-d16" "brisaneon neon"; do
  read -r nome fpu <<< "$v"
  "$NDK/clang" --target=armv7a-linux-androideabi29 $W -mfpu="$fpu" native/{core,brush,tools,png,film}.c tests/motor/motor.c -o "$T/motor" -lz -lm
  "$NDK/clang" --target=armv7a-linux-androideabi29 $W -mfpu="$fpu" native/sound.c tests/motor/som.c -o "$T/som" -lm
  "$NDK/clang" --target=armv7a-linux-androideabi29 $W -mfpu="$fpu" native/{key,cash}.c tests/motor/chave.c -o "$T/chave"
  mkdir -p "$T/$nome"
  echo "== $nome ($fpu)"
  time "$Q" -cpu cortex-a9 "$T/motor" "$T/$nome" assets/pinceis.txt
  time "$Q" -cpu cortex-a9 "$T/som"
  time "$Q" -cpu cortex-a9 "$T/chave"
done
# As páginas das HQs: o que sai no processador do tablet é o mesmo que sai no computador, ponto por ponto.
echo "== folha (neon)"
CPU="-marm -mfloat-abi=softfp -mfpu=neon" bash plate/fontes.sh "$NDK/clang --target=armv7a-linux-androideabi29" "$T/folha" ../tests/folha/folha.c -static
bash plate/fontes.sh gcc "$T/folha-pc" ../tests/folha/folha.c
"$T/folha-pc" tests/folha 300 > "$T/pc.txt"
time "$Q" -cpu cortex-a9 "$T/folha" tests/folha 300 > "$T/arm.txt" || { cat "$T/arm.txt"; exit 1; }
tail -2 "$T/arm.txt"
diff "$T/pc.txt" "$T/arm.txt" && echo "iguais no computador e no tablet"
# A versão para processadores sem NEON não pode ter nenhuma instrução dele: lá ela pararia o app. O programa
# solto não serve para conferir, porque o resto dele, que vem do NDK, usa NEON.
SO=out-motor/armeabi-v7a/libbrisa.so
if [ -f "$SO" ]; then
  "$NDK/llvm-objdump" -d --no-show-raw-insn "$SO" > "$T/instrucoes.txt"
  # Os números guardados no meio do código também aparecem como instruções: quase sempre com uma condição.
  neon() { sed -E 's/^\s*[0-9a-f]+:\s*//' "$1" | grep -E '^v' | grep -E '\bq(1[0-5]|[0-9])\b|\bd(1[6-9]|2[0-9]|3[01])\b|^v(ld|st)[1-4]\.|\.[ius](8|16|32|64)\s+(d|\{)' | grep -v -E 'vcvt|^v[a-z0-9]+(eq|ne|hs|lo|mi|pl|vs|vc|hi|ls|ge|lt|gt|le)(\.|\s)' || true; }
  "$NDK/llvm-objdump" -d --no-show-raw-insn out-motor/armeabi-v7a/libbrisaneon.so > "$T/com.txt"
  n=$(neon "$T/instrucoes.txt" | wc -l); m=$(neon "$T/com.txt" | wc -l)
  echo "instruções NEON: $n em libbrisa.so (de $(wc -l < "$T/instrucoes.txt")), $m em libbrisaneon.so"
  [ "$n" = 0 ] || { neon "$T/instrucoes.txt" | head -40; exit 1; }
  [ "$m" -gt 100 ] || { echo "a versão rápida saiu sem NEON"; exit 1; }
fi
