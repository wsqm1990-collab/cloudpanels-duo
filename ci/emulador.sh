#!/usr/bin/env bash
# Roda dentro do emulador do GitHub: instala a versão de ensaio e segue o roteiro, com fotos das telas.
set -euo pipefail
mkdir -p test-out
node tests/e2e/mesa.mjs 8765 > test-out/servidor.log 2>&1 &
SERVER=$!
python3 -m pip install --quiet --disable-pip-version-check --break-system-packages pillow || true
adb wait-for-device
# A memória de um Galaxy Tab 3 7.0: 64 MB para cada app, 128 MB para quem pede mais.
adb root >/dev/null 2>&1 || true; sleep 3; adb wait-for-device
adb shell setprop dalvik.vm.heapgrowthlimit 64m; adb shell setprop dalvik.vm.heapsize 128m
# A câmera de mentira do emulador às vezes não aparece se este aviso chega tarde.
adb shell setprop qemu.sf.fake_camera back
adb shell setprop sys.boot_completed 0; adb shell stop; sleep 2; adb shell start
for i in $(seq 1 90); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 2; done
sleep 4; adb shell input keyevent 82; adb shell input keyevent 4
{ for p in ro.build.version.release dalvik.vm.heapgrowthlimit dalvik.vm.heapsize ro.sf.lcd_density; do echo "$p = $(adb shell getprop $p | tr -d '\r')"; done; adb shell wm size 2>/dev/null | tail -1; } | tee test-out/android.txt
adb logcat -c || true
adb logcat -v time > test-out/logcat.txt 2>/dev/null &
LOG=$!
trap 'kill $SERVER $LOG 2>/dev/null || true' EXIT
python3 -u ci/roteiro.py apk test-out 2>&1 | tee test-out/saida.log
