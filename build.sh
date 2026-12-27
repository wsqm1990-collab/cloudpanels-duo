#!/usr/bin/env bash
# Monta o app. Sem opções: a versão do tablet, só para ARM. ENSAIO=1: a versão do emulador, que fala
# com os servidores de mentira de tests/e2e e nunca é distribuída.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Informe ANDROID_SDK_ROOT}}"
TOOLS="${BUILD_TOOLS:-$SDK/build-tools/34.0.0}"
API="${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}"
ENSAIO="${ENSAIO:-}"
ABIS="armeabi-v7a"; OUT="$PWD/out"; NAME="CloudPanels_Duo_Lite"
if [ -n "$ENSAIO" ]; then ABIS="armeabi-v7a x86"; OUT="$PWD/out-ensaio"; NAME="Duo_Ensaio"; fi
rm -rf "$OUT"; mkdir -p "$OUT"/{classes,gen,stage/lib,src}
cp -r src/. "$OUT/src/"
if [ -n "$ENSAIO" ]; then cp tests/android/Net.java "$OUT/src/os/cloudpanels/reader/Net.java"; fi
unzip -op lib/pdfium.aar classes.jar > "$OUT/pdfium.jar"
unzip -op lib/conscrypt-android-2.5.3.aar classes.jar > "$OUT/cons.jar"
for abi in $ABIS; do
  mkdir -p "$OUT/stage/lib/$abi"
  unzip -joq lib/pdfium.aar "jni/$abi/*.so" -d "$OUT/stage/lib/$abi/"
  unzip -joq lib/conscrypt-android-2.5.3.aar "jni/$abi/*.so" -d "$OUT/stage/lib/$abi/"
done
"$TOOLS/aapt2" compile --dir res -o "$OUT/res.zip"
"$TOOLS/aapt2" link -I "$API" --manifest AndroidManifest.xml --java "$OUT/gen" -A assets -0 cbz -0 jpg \
  ${BUILD_NUMBER:+--version-code "$BUILD_NUMBER"} -o "$OUT/app.apk" "$OUT/res.zip"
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
