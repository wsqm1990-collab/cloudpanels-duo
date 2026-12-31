#!/usr/bin/env bash
# Monta o app. Sem opções: a versão do tablet, só para ARM. ENSAIO=mesa: a versão do emulador, que fala
# com os servidores de mentira de tests/e2e. ENSAIO=rede: a do emulador com as conexões de verdade.
# As duas de ensaio nunca são distribuídas; ENSAIO_ABI=armeabi-v7a faz a do emulador ARM. LIBS=x86: a mesma versão do tablet, só que para o emulador,
# para conferir num Android 4.4 a assinatura de verdade e a atualização pelo próprio app.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Informe ANDROID_SDK_ROOT}}"
TOOLS="${BUILD_TOOLS:-$SDK/build-tools/34.0.0}"
API="${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}"
ENSAIO="${ENSAIO:-}"
LIBS="${LIBS:-}"; ABIS="${LIBS:-armeabi-v7a}"; OUT="$PWD/out${LIBS:+-$LIBS}"; NAME="CloudPanels_Duo_Lite${LIBS:+_$LIBS}"
if [ -n "$ENSAIO" ]; then ABIS="${ENSAIO_ABI:-x86}"; OUT="$PWD/out-$ENSAIO"; NAME="Duo_Ensaio"; fi
rm -rf "$OUT"; mkdir -p "$OUT"/{classes,gen,stage/lib,src}
cp -r src/. "$OUT/src/"
MANIFEST=AndroidManifest.xml
if [ -n "$ENSAIO" ]; then
  mkdir -p "$OUT/src/os/cloudpanels/ensaio"
  cp tests/android/App.java "$OUT/src/os/cloudpanels/ensaio/App.java"
  cp tests/android/Motor.java "$OUT/src/os/cloudpanels/play/Motor.java"
  MANIFEST="$OUT/AndroidManifest.xml"
  sed 's/"os\.cloudpanels\.cloude\.App"/"os.cloudpanels.ensaio.App"/' AndroidManifest.xml > "$MANIFEST"
  # ENSAIO=rede: as conexões de verdade, para conferir a segurança do MEGA e da conta num Android 4.4.
  if [ "$ENSAIO" = rede ]; then NAME="Duo_Rede"; else
    cp tests/android/Net.java "$OUT/src/os/cloudpanels/reader/Net.java"
    cp tests/android/Radio.java "$OUT/src/os/cloudpanels/cloude/Radio.java"
  fi
fi
# O motor de desenho, em C. O NDK r25 é o último que ainda faz para o Android 4.4.
NDK="${DUO_NDK:-$SDK/ndk/25.2.9519653}/toolchains/llvm/prebuilt/linux-x86_64/bin"
motor() { # alvo, pasta, nome, opções da máquina
  local to="$PWD/out-motor/$2/lib$3.so"
  if [ ! -f "$to" ] || [ -n "$(find native -newer "$to" -print -quit)" ]; then
    mkdir -p "$(dirname "$to")"
    "$NDK/clang" --target="$1" ${@:4} -std=gnu99 -O3 -ffast-math -fomit-frame-pointer -fPIC -fvisibility=hidden -ffunction-sections -Wall -Wno-misleading-indentation -Wno-parentheses -Wno-unused-value \
      -shared -Wl,-soname,"lib$3.so" -Wl,--hash-style=both -Wl,--gc-sections -Wl,--no-undefined -Wl,-s -o "$to" native/*.c -ljnigraphics -lz -lm
  fi
  cp "$to" "$OUT/stage/lib/$2/"
}
# A tela dos videogames, também em C (pasta play), e os motores deles, que motores/monta.sh deixa prontos em out-motores.
jogo() { # alvo, pasta, opções da máquina
  local to="$PWD/out-motor/$2/libjogo.so" m
  if [ ! -f "$to" ] || [ -n "$(find play -newer "$to" -print -quit)" ]; then
    mkdir -p "$(dirname "$to")"
    "$NDK/clang" --target="$1" ${@:3} -std=gnu11 -O3 -fomit-frame-pointer -fPIC -fvisibility=hidden -ffunction-sections -Wall -Wno-unused-parameter \
      -shared -Wl,-soname,libjogo.so -Wl,--hash-style=both -Wl,--gc-sections -Wl,--no-undefined -Wl,-s -o "$to" play/*.c -llog -lEGL -lGLESv2 -lOpenSLES -ljnigraphics -landroid -ldl -lz -lm
  fi
  cp "$to" "$OUT/stage/lib/$2/"
  for m in snes9x snes9xleve picodrive gpsp; do
    [ -f "out-motores/$2/lib$m.so" ] || { echo "Falta o motor $m para $2: rode antes motores/monta.sh"; exit 1; }
    cp "out-motores/$2/lib$m.so" "$OUT/stage/lib/$2/"
  done
}
# O que abre os jogos guardados em .7z e .rar (pasta pack): a libarchive e a liblzma, só a parte que lê, e a ponte delas.
caixa() { # alvo, pasta, opções da máquina
  local to="$PWD/out-motor/$2/libcaixa.so"
  if [ ! -f "$to" ] || [ -n "$(find pack -newer "$to" -print -quit)" ]; then
    mkdir -p "$(dirname "$to")"
    CPU="${*:3}" bash pack/fontes.sh "$NDK/clang --target=$1" "$to" pack/jni.c -shared -Wl,-soname,libcaixa.so -Wl,--hash-style=both -Wl,--no-undefined -Wl,-s -lz
  fi
  cp "$to" "$OUT/stage/lib/$2/"
}
# O que abre as páginas das HQs (pasta plate): a libjpeg-turbo, só a parte que lê, e os pedaços que a tela pede.
folha() { # alvo, pasta, opções da máquina
  local to="$PWD/out-motor/$2/libfolha.so"
  if [ ! -f "$to" ] || [ -n "$(find plate -newer "$to" -print -quit)" ]; then
    mkdir -p "$(dirname "$to")"
    CPU="${*:3}" bash plate/fontes.sh "$NDK/clang --target=$1" "$to" jni.c -shared -Wl,-soname,libfolha.so -Wl,--hash-style=both -Wl,--gc-sections -Wl,--no-undefined -Wl,-s -ljnigraphics
  fi
  cp "$to" "$OUT/stage/lib/$2/"
}
# O que tira as letras das páginas de um PDF (pasta glyph): pede cada uma à biblioteca que já as desenha.
letra() { # alvo, pasta, opções da máquina
  local to="$PWD/out-motor/$2/libglifo.so"
  if [ ! -f "$to" ] || [ -n "$(find glyph -newer "$to" -print -quit)" ]; then
    mkdir -p "$(dirname "$to")"
    "$NDK/clang" --target="$1" ${@:3} -std=gnu99 -O2 -fPIC -fvisibility=hidden -Wall \
      -shared -Wl,-soname,libglifo.so -Wl,--hash-style=both -Wl,--no-undefined -Wl,-s -o "$to" glyph/*.c -ldl
  fi
  cp "$to" "$OUT/stage/lib/$2/"
}
unzip -op lib/pdfium.aar classes.jar > "$OUT/pdfium.jar"
unzip -op lib/conscrypt-android-2.5.3.aar classes.jar > "$OUT/cons.jar"
for abi in $ABIS; do
  mkdir -p "$OUT/stage/lib/$abi"
  unzip -joq lib/pdfium.aar "jni/$abi/*.so" -d "$OUT/stage/lib/$abi/"
  unzip -joq lib/conscrypt-android-2.5.3.aar "jni/$abi/*.so" -d "$OUT/stage/lib/$abi/"
  case "$abi" in
    armeabi-v7a) # O segundo é para os processadores com NEON, que são quase todos; o app olha antes de escolher.
      motor armv7a-linux-androideabi19 "$abi" brisa -marm -mfloat-abi=softfp -mfpu=vfpv3-d16
      motor armv7a-linux-androideabi19 "$abi" brisaneon -marm -mfloat-abi=softfp -mfpu=neon
      folha armv7a-linux-androideabi19 "$abi" -marm -mfloat-abi=softfp -mfpu=neon
      letra armv7a-linux-androideabi19 "$abi" -marm -mfloat-abi=softfp -mfpu=vfpv3-d16
      jogo armv7a-linux-androideabi19 "$abi" -marm -mfloat-abi=softfp -mfpu=neon
      caixa armv7a-linux-androideabi19 "$abi" -marm -mfloat-abi=softfp -mfpu=vfpv3-d16 ;;
    x86) motor i686-linux-android19 "$abi" brisa -mstackrealign -msse3 -mfpmath=sse
      folha i686-linux-android19 "$abi" -mstackrealign -msse3 -mfpmath=sse
      letra i686-linux-android19 "$abi" -mstackrealign -msse3 -mfpmath=sse
      jogo i686-linux-android19 "$abi" -mstackrealign -msse3 -mfpmath=sse
      caixa i686-linux-android19 "$abi" -mstackrealign -msse3 -mfpmath=sse ;;
  esac
  # Na versão da rede, falta de propósito a biblioteca de segurança do app: a do Android 4.4 tem de assumir.
  if [ "$ENSAIO" = rede ]; then rm "$OUT/stage/lib/$abi/libconscrypt_jni.so"; fi
done
# Os idiomas: confere se nenhum tem uma frase a menos, e faz os arquivos que o app lê.
python3 ci/lingua.py "$OUT/assets"
"$TOOLS/aapt2" compile --dir res -o "$OUT/res.zip"
"$TOOLS/aapt2" link -I "$API" --manifest "$MANIFEST" --java "$OUT/gen" -A assets -A "$OUT/assets" -0 cbz -0 jpg -0 webp -0 otf -0 ttf -0 dic \
  ${BUILD_NUMBER:+--replace-version --version-code "$BUILD_NUMBER"} -o "$OUT/app.apk" "$OUT/res.zip"
CP="$API:$OUT/cons.jar:$OUT/pdfium.jar:lib/j6.0.0.jar:lib/slf.jar:lib/slfnop.jar:lib/zxing-3.3.3.jar"
find "$OUT/src" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 -d "$OUT/classes" -cp "$CP" @"$OUT/sources.txt"
# Um controle de verdade, para os ensaios: o Android o vê como se alguém o tivesse ligado.
if [ "$ENSAIO" = mesa ]; then
  case "$ABIS" in x86) ALVO="i686-linux-android19 -mstackrealign" ;; *) ALVO="armv7a-linux-androideabi19 -mfloat-abi=softfp" ;; esac
  "$NDK/clang" --target=$ALVO -O2 -Wall -fPIE -pie -o "$OUT/controle" tests/android/controle.c
fi
(cd "$OUT/classes" && zip -q -r ../app.jar .)
"$TOOLS/d8" --release --min-api 19 --lib "$API" --output "$OUT/stage" "$OUT/app.jar" "$OUT/pdfium.jar" "$OUT/cons.jar" lib/*.jar 2> "$OUT/d8.log" || { cat "$OUT/d8.log"; exit 1; }
(cd "$OUT/stage" && zip -q -r "$OUT/app.apk" classes*.dex lib)
"$TOOLS/zipalign" -f 4 "$OUT/app.apk" "$OUT/aligned.apk"
KEY="${KEYSTORE:-}"
if [ -z "$KEY" ]; then
  # Sem a chave de verdade, uma descartável: serve para testar, nunca para distribuir.
  KEY="$OUT/teste.p12"; export KEY_PASS="so para teste"
  keytool -genkeypair -storetype PKCS12 -keystore "$KEY" -storepass "$KEY_PASS" -alias duo -keyalg RSA -keysize 2048 -validity 9000 -dname "CN=Duo de teste" 2>/dev/null
  NAME="${NAME}_teste"
fi
"$TOOLS/apksigner" sign --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
  --min-sdk-version 19 --ks "$KEY" --ks-type PKCS12 --ks-pass env:KEY_PASS --key-pass env:KEY_PASS --out "$OUT/$NAME.apk" "$OUT/aligned.apk"
"$TOOLS/apksigner" verify --min-sdk-version 19 --print-certs "$OUT/$NAME.apk" | grep -i -m1 'SHA-256'
ls -l "$OUT/$NAME.apk"
