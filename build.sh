#!/usr/bin/env bash
# Monta o app. Sem opções: a versão do tablet, só para ARM. ENSAIO=mesa: a versão do emulador, que fala
# com os servidores de mentira de tests/e2e. ENSAIO=rede: a do emulador com as conexões de verdade.
# As duas de ensaio nunca são distribuídas. LIBS=x86: a mesma versão do tablet, só que para o emulador,
# para conferir num Android 4.4 a assinatura de verdade e a atualização pelo próprio app.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Informe ANDROID_SDK_ROOT}}"
TOOLS="${BUILD_TOOLS:-$SDK/build-tools/34.0.0}"
API="${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}"
ENSAIO="${ENSAIO:-}"
LIBS="${LIBS:-}"; ABIS="${LIBS:-armeabi-v7a}"; OUT="$PWD/out${LIBS:+-$LIBS}"; NAME="CloudPanels_Duo_Lite${LIBS:+_$LIBS}"
if [ -n "$ENSAIO" ]; then ABIS="x86"; OUT="$PWD/out-$ENSAIO"; NAME="Duo_Ensaio"; fi
rm -rf "$OUT"; mkdir -p "$OUT"/{classes,gen,stage/lib,src}
cp -r src/. "$OUT/src/"
MANIFEST=AndroidManifest.xml
if [ -n "$ENSAIO" ]; then
  mkdir -p "$OUT/src/os/cloudpanels/ensaio"
  cp tests/android/App.java "$OUT/src/os/cloudpanels/ensaio/App.java"
  MANIFEST="$OUT/AndroidManifest.xml"
  sed 's/<application /<application android:name="os.cloudpanels.ensaio.App" /' AndroidManifest.xml > "$MANIFEST"
  # ENSAIO=rede: as conexões de verdade, para conferir a segurança do MEGA e da conta num Android 4.4.
  if [ "$ENSAIO" = rede ]; then NAME="Duo_Rede"; else
    cp tests/android/Net.java "$OUT/src/os/cloudpanels/reader/Net.java"
    cp tests/android/Radio.java "$OUT/src/os/cloudpanels/cloude/Radio.java"
  fi
fi
unzip -op lib/pdfium.aar classes.jar > "$OUT/pdfium.jar"
unzip -op lib/conscrypt-android-2.5.3.aar classes.jar > "$OUT/cons.jar"
for abi in $ABIS; do
  mkdir -p "$OUT/stage/lib/$abi"
  unzip -joq lib/pdfium.aar "jni/$abi/*.so" -d "$OUT/stage/lib/$abi/"
  unzip -joq lib/conscrypt-android-2.5.3.aar "jni/$abi/*.so" -d "$OUT/stage/lib/$abi/"
  # Na versão da rede, falta de propósito a biblioteca de segurança do app: a do Android 4.4 tem de assumir.
  if [ "$ENSAIO" = rede ]; then rm "$OUT/stage/lib/$abi/libconscrypt_jni.so"; fi
done
"$TOOLS/aapt2" compile --dir res -o "$OUT/res.zip"
"$TOOLS/aapt2" link -I "$API" --manifest "$MANIFEST" --java "$OUT/gen" -A assets -0 cbz -0 jpg -0 otf \
  ${BUILD_NUMBER:+--replace-version --version-code "$BUILD_NUMBER"} -o "$OUT/app.apk" "$OUT/res.zip"
CP="$API:$OUT/cons.jar:$OUT/pdfium.jar:lib/j6.0.0.jar:lib/slf.jar:lib/slfnop.jar:lib/zxing-3.3.3.jar"
find "$OUT/src" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 -d "$OUT/classes" -cp "$CP" @"$OUT/sources.txt"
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
