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
arm="-O3 -marm -mfpu=neon -mtune=cortex-a9 -fomit-frame-pointer -ffunction-sections -w"
x86="-O3 -mstackrealign -fomit-frame-pointer -ffunction-sections -w"
monta() { # nome de saída, motor, pasta da receita, processadores, opções a mais
  local saida="$1" motor="$2" receita="$3" para="$4"; shift 4
  [ -z "$SO" ] || [ "$SO" = "$saida" ] || return 0
  for abi in $para; do
    case " $ABIS " in *" $abi "*) ;; *) continue ;; esac
    local op="$x86" t=$SECONDS; [ "$abi" = x86 ] || op="$arm"
    mkdir -p "$OUT/$abi"
    timeout 900 "$NDK/ndk-build" -C "$F/$motor" -s -j"$(nproc)" NDK_PROJECT_PATH="$F/$motor" APP_BUILD_SCRIPT="$F/$motor/$receita/Android.mk" NDK_APPLICATION_MK="$PWD/motores/Application.mk" \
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
# O Mega Drive do tablet tem os dois processadores escritos direto na língua do ARM, do tempo dos videogames de mão:
# é o dobro da velocidade. Essa parte só o montador do GNU entende. O do emulador é o de C, que serve para ensaiar.
mkdir -p "$OUT/gnu"; ln -sf "$(command -v arm-linux-gnueabi-as || echo /usr/bin/arm-linux-gnueabi-as)" "$OUT/gnu/as"
monta picodrive picodrive jni armeabi-v7a CYCLONE_CC=gcc CYCLONE_CXX=g++ HAVE_ARMv6=1 use_cyclone=1 use_fame=0 use_drz80=1 use_cz80=0 use_svpdrc=1 asm_memory=1 asm_render=1 asm_ym2612=1 \
  asm_misc=1 asm_cdmemory=1 asm_mix=1 asm_32xdraw=1 asm_32xmemory=1 APP_ASFLAGS="-fno-integrated-as -B$OUT/gnu" || R=1
x86="${x86/-O3/-O1}" # Com mais que isso, o compilador leva horas num dos arquivos.
monta picodrive picodrive jni x86 || R=1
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
  "$B" $alvo -std=gnu11 -O2 -w -fPIE -pie play/{host,mix,rewind}.c tests/jogos/pc.c -o "$OUT/ensaio/$abi/pc" -ldl -lz -lm || R=1
  "$B" $alvo -std=gnu11 -O2 -w -fPIE -pie play/{host,mix,rewind,pace}.c tests/jogos/ritmo.c -o "$OUT/ensaio/$abi/ritmo" -ldl -lz -lm || R=1
done
ls -l "$OUT/licencas"
[ "$R" = 0 ] || exit 1
