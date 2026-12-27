#!/usr/bin/env bash
# Roda somente em um emulador descartável, nunca no aparelho pessoal.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}"
BUILD="${BUILD_TOOLS:-$SDK/build-tools/34.0.0}"
API="${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}"
MEGA="${MEGAJS:-$ROOT/tests/node_modules/megajs/dist/main.browser-umd.js}"
SERIAL="${1:?Informe o emulador, por exemplo emulator-5554}"
[[ "$SERIAL" =~ ^emulator-[0-9]+$ ]] || exit 2
[[ -f "$MEGA" ]] || { echo 'Instale o MEGAjs de teste indicado no README.'; exit 2; }
ADB=("$SDK/platform-tools/adb" -s "$SERIAL")
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP"/{assets,work/classes,work/dex}
cp "$ROOT/tests/testqr.png" "$TMP/work/"
cp "$ROOT/assets/Lumen.cbz" "$TMP/assets/"
cd "$TMP/work"
cp ../assets/Lumen.cbz .
unzip -qo Lumen.cbz 1.png 2.png 3.png
zip -q compressed.cbz 2.png 3.png 1.png
tar -cf test.cbt 1.png 2.png 3.png
node "$ROOT/tests/fixture.cjs" "$MEGA"
if [[ -f "$SDK/ecj.jar" ]]; then
  COMPILER=(java -jar "$SDK/ecj.jar" -1.8 -warn:none -proc:none)
else
  COMPILER=(javac -source 8 -target 8)
fi
"${COMPILER[@]}" -encoding UTF-8 -d classes -cp "$API:$ROOT/out/cons.jar:$ROOT/lib/zxing-3.3.3.jar" "$ROOT"/src/os/cloudpanels/reader/{ArchiveIndex,Cloud,Panels,QRScan,RarStore,SecureNet}.java "$ROOT/tests/Check.java" "$ROOT/tests/RarStoreCheck.java"
(cd classes && zip -qr ../validate.jar .)
"$BUILD/d8" --min-api 19 --classpath "$ROOT/out/cons.jar" --lib "$API" --output dex validate.jar "$ROOT/lib/zxing-3.3.3.jar"
(cd dex && zip -q ../runtests.jar classes.dex)
for item in testqr.png Lumen.cbz compressed.cbz test.cbt localfixture.dat testfile.local runtests.jar; do
  "${ADB[@]}" push "$item" /data/local/tmp/ >/dev/null
done
"${ADB[@]}" shell 'CLASSPATH=/data/local/tmp/runtests.jar app_process /system/bin os.cloudpanels.reader.Check' | tr -d '\r' | tee result.log
grep -qx 'OK 25' result.log
grep -qx 'RarStore PASS 20' result.log
