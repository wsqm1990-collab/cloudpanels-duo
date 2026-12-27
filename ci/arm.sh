#!/usr/bin/env bash
# Um Android 4.4 com processador ARM, como o do tablet, para abrir o instalador de verdade. É lento:
# cada instrução é traduzida. Precisa de um emulador antigo, dos que ainda tinham esse processador.
set -uo pipefail
S="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"; A="$HOME/.android/avd/arm.avd"; mkdir -p "$A" "$HOME/velho" test-out
export PATH="$S/platform-tools:$PATH"
E=""; M=""
for n in 5395263 5264690 4969155 4266726; do
  curl -fsSL --retry 2 -o /tmp/e.zip "https://dl.google.com/android/repository/emulator-linux-$n.zip" || { echo "sem o emulador $n"; continue; }
  mkdir -p "$HOME/velho/$n" && unzip -q -o /tmp/e.zip -d "$HOME/velho/$n"
  echo "emulador $n: $(cd "$HOME/velho/$n" && find . -name '*arm*' -type f | grep -v -i -E '\.(dtb|png|so)$' | head -8 | tr '\n' ' ')"
  if [ -e "$HOME/velho/$n/emulator/emulator64-arm" ]; then E="$HOME/velho/$n/emulator"; M="-engine classic"; break; fi
  if [ -z "$E" ] && ls "$HOME/velho/$n"/emulator/qemu/linux-x86_64/qemu-system-armel* >/dev/null 2>&1; then E="$HOME/velho/$n/emulator"; fi
done
[ -n "$E" ] || { echo "nenhum emulador com ARM"; exit 1; }
I="$S/system-images/android-19/default/armeabi-v7a"; ls -l "$I"
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-19\n' "$A" > "$HOME/.android/avd/arm.ini"
cat > "$A/config.ini" <<FIM
avd.ini.encoding=UTF-8
abi.type=armeabi-v7a
hw.cpu.arch=arm
hw.cpu.model=cortex-a8
hw.lcd.density=160
hw.lcd.width=600
hw.lcd.height=1024
hw.mainKeys=yes
hw.keyboard=yes
hw.ramSize=512
vm.heapSize=128
hw.sdCard=yes
sdcard.size=512M
disk.dataPartition.size=800M
hw.camera.back=none
hw.camera.front=none
hw.gpu.enabled=no
image.sysdir.1=system-images/android-19/default/armeabi-v7a/
tag.id=default
FIM
export ANDROID_SDK_ROOT="$S" ANDROID_HOME="$S"
echo "$E $M"
"$E/emulator" -avd arm $M -no-window -no-audio -no-boot-anim -gpu off -no-snapshot -memory 512 -skin 600x1024 -show-kernel -verbose > test-out/emulador.log 2>&1 < /dev/null &
P=$!
for i in $(seq 1 180); do
  kill -0 $P 2>/dev/null || { echo "o emulador parou"; tail -30 test-out/emulador.log; exit 1; }
  B=$(timeout 20 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  [ "$B" = 1 ] && break
  [ $((i % 12)) = 0 ] && echo "$((i * 5)) s: $(timeout 10 adb devices | tail -n +2 | tr '\n' ' ') $(timeout 10 adb shell getprop init.svc.bootanim 2>/dev/null)"
  sleep 5
done
[ "$B" = 1 ] || { echo "não ligou"; tail -40 test-out/emulador.log; exit 1; }
echo "ligou"
adb root > /dev/null 2>&1; sleep 5; timeout 60 adb wait-for-device
adb shell getprop ro.product.cpu.abi; adb shell cat /proc/cpuinfo | head -12
sleep 20; adb shell input keyevent 82; adb shell input keyevent 4
adb logcat -c; adb logcat -v time > test-out/logcat.txt 2>/dev/null &
python3 -u ci/braco.py apk test-out 2>&1 | tee test-out/saida.log
R=${PIPESTATUS[0]}
kill $P 2>/dev/null
exit "$R"
