#!/usr/bin/env bash
# Os motores dos videogames antigos: traz o código de cada um, na versão exata de lista.txt, e monta para o
# Android 4.4, para o processador do tablet e para o do emulador. Saem em out-motores/<processador>/lib*.so,
# com as licenças em out-motores/licencas e todo o código usado em out-motores/CLOUDE_OS_motores_fontes.tar.xz,
# que acompanha cada versão publicada.
set -euo pipefail
cd "$(dirname "$0")/.."
NDK="${DUO_NDK:-${ANDROID_SDK_ROOT:-$ANDROID_HOME}/ndk/25.2.9519653}"
OUT="$PWD/out-motores"; F="${FONTES:-$OUT/fontes}"; ABIS="${ABIS:-armeabi-v7a x86}"; SO="${SO_MOTOR:-}"
mkdir -p "$OUT/licencas" "$F"
grep -v '^#' motores/lista.txt | while read -r nome onde versao _; do
  d="$F/$nome"
  if [ "$(git -C "$d" rev-parse HEAD 2>/dev/null || true)" != "$versao" ]; then
    mkdir -p "$d"; git -C "$d" init -q; git -C "$d" remote add origin "https://github.com/$onde" 2>/dev/null || true
    for i in 1 2 3 4; do git -C "$d" fetch -q --depth 1 origin "$versao" && break; sleep $((i * 5)); done
    git -C "$d" -c advice.detachedHead=false checkout -q "$versao"
    [ ! -f "$d/.gitmodules" ] || git -C "$d" submodule -q update --init --depth 1
  fi
  echo "código de $nome: $(git -C "$d" rev-parse --short HEAD)"
done
# O que esta montagem muda neles: um remendo por motor, com o nome dele, sempre por cima do código limpo.
for r in "$PWD"/motores/*.patch; do
  m="$(basename "$r" .patch)"
  git -C "$F/$m" checkout -q -- .
  git -C "$F/$m" apply "$r"
  echo "remendo em $m: $(git -C "$F/$m" diff --shortstat)"
done
arm="-O3 -marm -mfpu=neon -mtune=cortex-a9 -fomit-frame-pointer -ffunction-sections -w"
x86="-O3 -mstackrealign -fomit-frame-pointer -ffunction-sections -w"
monta() { # nome de saída, motor, pasta da receita, processadores, opções a mais
  local saida="$1" motor="$2" receita="$3" para="$4"; shift 4
  [ -z "$SO" ] || [ "$SO" = "$saida" ] || return 0
  for abi in $para; do
    case " $ABIS " in *" $abi "*) ;; *) continue ;; esac
    local op="$x86" t=$SECONDS; [ "$abi" = x86 ] || op="$arm"
    mkdir -p "$OUT/$abi"
    timeout "${PRAZO:-900}" "$NDK/ndk-build" -C "$F/$motor" -s -j"$(nproc)" NDK_PROJECT_PATH="$F/$motor" APP_BUILD_SCRIPT="$F/$motor/$receita/Android.mk" NDK_APPLICATION_MK="$PWD/motores/Application.mk" \
      NDK_OUT="$OUT/obj/$saida" NDK_LIBS_OUT="$OUT/libs/$saida" APP_ABI="$abi" APP_CFLAGS="$op" "$@" > "$OUT/$saida-$abi.log" 2>&1 < /dev/null || { tail -40 "$OUT/$saida-$abi.log"; echo "FALHOU: $saida para $abi"; return 1; }
    cp "$OUT/libs/$saida/$abi/libretro.so" "$OUT/$abi/lib$saida.so"
    echo "$saida para $abi: $(stat -c %s "$OUT/$abi/lib$saida.so") bytes, em $((SECONDS - t)) s"
  done
}
R=0
monta fceumm fceumm jni "armeabi-v7a x86" || R=1
# O Super Nintendo sai de dois jeitos: com o som melhor, e com o mais leve, para os cartuchos com um chip a mais.
monta snes9x snes9x jni "armeabi-v7a x86" USE_BLARGG_APU=1 || R=1
monta snes9xleve snes9x jni "armeabi-v7a x86" || R=1
monta gambatte gambatte libgambatte/libretro/jni "armeabi-v7a x86" || R=1
monta gpsp gpsp jni "armeabi-v7a x86" || R=1
monta stella stella jni "armeabi-v7a x86" || R=1
# O PlayStation 1 já vem escrito para o processador do tablet, com o desenho feito nas instruções dele.
monta pcsx pcsx jni "armeabi-v7a x86" || R=1
# O Mega Drive do tablet tem os dois processadores escritos direto na língua do ARM, do tempo dos videogames de mão:
# é o dobro da velocidade. Essa parte só o montador do GNU entende. O do emulador é o de C, que serve para ensaiar.
rapido=(CYCLONE_CC=gcc CYCLONE_CXX=g++ HAVE_ARMv6=1 use_cyclone=1 use_fame=0 use_drz80=1 use_cz80=0 use_svpdrc=1 asm_memory=1 asm_render=1 asm_ym2612=1
  asm_misc=1 asm_cdmemory=1 asm_mix=0 asm_32xdraw=1 asm_32xmemory=1 APP_ASFLAGS="-fno-integrated-as -B$OUT/gnu")
# Essa parte precisa saber onde fica cada coisa dentro das estruturas do C. A lista que vem no motor é de outro tempo:
# aqui ela é perguntada ao próprio compilador, com as mesmas opções da montagem.
lugares() {
  local P="$F/picodrive" c
  python3 -I - "$P/tools/mkoffsets.sh" > "$OUT/lugares.c" <<'PY'
import re, sys
print('#include <stddef.h>\n#include <pico/pico_int.h>\nvoid lugares(void) {')
for l in open(sys.argv[1]):
    m = re.match(r'get_define (\w+) (\w+) ([\w ]+?)\s*;', l)
    if m: print('  __asm__ volatile("\\n@->#define %s%s %%0" :: "i"(offsetof(struct %s, %s)));' % (m[1], '_'.join(m[3].split()), m[2], '.'.join(m[3].split())))
print('}')
PY
  c="$("$NDK/ndk-build" -C "$P" -n V=1 NDK_PROJECT_PATH="$P" APP_BUILD_SCRIPT="$P/jni/Android.mk" NDK_APPLICATION_MK="$PWD/motores/Application.mk" \
    NDK_OUT="$OUT/obj/lugares" NDK_LIBS_OUT="$OUT/libs/lugares" APP_ABI=armeabi-v7a APP_CFLAGS="$arm" "${rapido[@]}" 2>/dev/null | grep -m1 -E 'clang .* -c +[^ ]*/pico/pico\.c ' | sed -E "s#-MF [^ ]+##; s#-MMD -MP##; s# -c +[^ ]+ -o +[^ ]+# -S -fno-lto $OUT/lugares.c -o $OUT/lugares.s#")"
  [ -n "$c" ] || { echo "FALHOU: não achei como o motor do Mega Drive é montado"; return 1; }
  (cd "$P" && eval "$c") || return 1
  { echo "/* Tirado do compilador por motores/monta.sh. */"; sed -n -E 's/^.*->(#define [A-Za-z0-9_]+) #?([0-9]+).*/\1 \2/p' "$OUT/lugares.s"; } > "$P/tools/offsets/generic-ilp32-offsets.h"
  echo "lugares do Mega Drive: $(grep -c '#define' "$P/tools/offsets/generic-ilp32-offsets.h")"
}
mkdir -p "$OUT/gnu"; ln -sf "$(command -v arm-linux-gnueabi-as || echo /usr/bin/arm-linux-gnueabi-as)" "$OUT/gnu/as"
# O fliperama é grande: milhares de placas. Aqui vale mais o tamanho que o último restinho de velocidade.
arm="${arm/-O3/-O2} -fdata-sections" x86="${x86/-O3/-O2} -fdata-sections" PRAZO=3000 monta mame mame jni "armeabi-v7a x86" GIT_VERSION=cloude APP_LDFLAGS=-Wl,--gc-sections APP_ASFLAGS="-fno-integrated-as -B$OUT/gnu" || R=1
lugares && monta picodrive picodrive jni armeabi-v7a "${rapido[@]}" || R=1
x86="${x86/-O3/-O1}" # Com mais que isso, o compilador leva horas num dos arquivos.
monta picodrive picodrive jni x86 || R=1
# O app pergunta ao PlayStation se o jogo ouve o analógico.
for so in "$OUT"/*/libpcsx.so; do
  "$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-nm" -D "$so" | grep -q ' T retro_cloude_analog' || { echo "FALHOU: $so sem o remendo"; R=1; }
done
# Nada pode precisar de um endereço fixo: do Android 6 em diante, uma biblioteca assim nem abre.
for so in "$OUT"/*/lib*.so; do
  ! "$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf" -d "$so" | grep -q TEXTREL || { echo "FALHOU: $so só funciona num endereço"; R=1; }
done
for m in $(grep -v '^#' motores/lista.txt | awk '{print $1}'); do
  for l in "$F/$m"/COPYING "$F/$m"/Copying "$F/$m"/LICENSE "$F/$m"/copyright "$F/$m"/stella/license.txt; do [ -f "$l" ] && cp "$l" "$OUT/licencas/$m.txt"; done
done
# O ensaio de tests/jogos, para rodar dentro do Android.
B="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/clang"
for abi in $ABIS; do
  mkdir -p "$OUT/ensaio/$abi"; alvo="--target=i686-linux-android19 -mstackrealign"; [ "$abi" = x86 ] || alvo="--target=armv7a-linux-androideabi19 -marm -mfloat-abi=softfp -mfpu=neon"
  "$B" $alvo -std=gnu11 -O2 -w -fPIE -pie play/{host,combo,mix,rewind}.c tests/jogos/pc.c -o "$OUT/ensaio/$abi/pc" -ldl -lz -lm || R=1
  "$B" $alvo -std=gnu11 -O2 -w -fPIE -pie play/{host,combo,mix,rewind,pace}.c tests/jogos/ritmo.c -o "$OUT/ensaio/$abi/ritmo" -ldl -lz -lm || R=1
done
ls -l "$OUT/licencas"
[ "$R" = 0 ] || exit 1
# O código de tudo isto, para acompanhar cada versão publicada, como pedem as licenças: o dos motores, com o que esta
# montagem mudou neles, e a própria montagem.
[ -n "$SO" ] || { rm -rf "$OUT/pacote"; mkdir -p "$OUT/pacote/CLOUDE_OS_motores"; cp -r motores "$OUT/pacote/CLOUDE_OS_motores/"
  for m in $(grep -v '^#' motores/lista.txt | awk '{print $1}'); do ln -s "$F/$m" "$OUT/pacote/CLOUDE_OS_motores/$m"; done
  tar -C "$OUT/pacote" -chf - --sort=name --mtime='2026-01-01' --owner=0 --group=0 --exclude=.git --exclude='*.o' --exclude=obj CLOUDE_OS_motores | xz -T0 -6 > "$OUT/CLOUDE_OS_motores_fontes.tar.xz"
  rm -rf "$OUT/pacote"; ls -l "$OUT/CLOUDE_OS_motores_fontes.tar.xz"; }
