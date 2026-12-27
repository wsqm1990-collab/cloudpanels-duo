#!/usr/bin/env bash
# Roda dentro do emulador do GitHub: instala a versão de ensaio e segue o roteiro, com fotos das telas.
set -euo pipefail
mkdir -p test-out
adb wait-for-device
adb shell getprop ro.build.version.release | tee test-out/android.txt
adb shell wm size 2>/dev/null | tee -a test-out/android.txt || true
adb shell getprop ro.sf.lcd_density | tee -a test-out/android.txt
adb shell getprop dalvik.vm.heapsize | tee -a test-out/android.txt
node tests/e2e/mesa.mjs 8765 > test-out/servidor.log 2>&1 &
SERVER=$!
trap 'kill $SERVER 2>/dev/null || true; adb logcat -d -v time > test-out/logcat.txt 2>/dev/null || true' EXIT
python3 ci/roteiro.py "$(ls apk/Duo_Ensaio*.apk)" test-out
