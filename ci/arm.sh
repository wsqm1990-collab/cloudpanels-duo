#!/usr/bin/env bash
# Um Android 4.4 com processador ARM, como o do tablet, para abrir o instalador de verdade. É lento:
# cada instrução é traduzida. Precisa de um emulador antigo, dos que ainda tinham esse processador, e nem
# todo computador novo o deixa ligar: por isso tenta mais de um, e de mais de um jeito.
set -uo pipefail
S="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"; A="$HOME/.android/avd/arm.avd"; mkdir -p "$HOME/velho" test-out
export PATH="$S/platform-tools:$PATH" ANDROID_SDK_ROOT="$S" ANDROID_HOME="$S"
P=""
liga() { # versão do emulador, nome do jeito, o que mais dizer a ele
  local n="$1" jeito="$2"; shift 2
  local E="$HOME/velho/$n/emulator"
  if [ ! -d "$E" ]; then
    curl -fsSL --retry 2 -o /tmp/e.zip "https://dl.google.com/android/repository/emulator-linux-$n.zip" || { echo "sem o emulador $n"; return 1; }
    mkdir -p "$HOME/velho/$n" && unzip -q -o /tmp/e.zip -d "$HOME/velho/$n"
  fi
  [ -e "$E/emulator64-arm" ] || { echo "$n não tem ARM"; return 1; }
  [ -z "$P" ] || { kill "$P" 2>/dev/null; sleep 2; kill -9 "$P" 2>/dev/null; pkill -9 -f emulator64-arm; sleep 2; }
  [ ! -d "$A" ] || find "$A" -type f -delete
  mkdir -p "$A"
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
  "$(find "$E" -name mksdcard -type f | head -1)" 512M "$A/sdcard.img" > /dev/null || true
  chmod +x "$E"/* 2>/dev/null
  local log="test-out/emulador-$n-$jeito.log"
  echo "== $n $jeito"
  "$E/emulator" -avd arm -engine classic -no-window -no-audio -no-boot-anim -gpu off -no-snapshot -memory 512 -skin 600x1024 -sdcard "$A/sdcard.img" -show-kernel "$@" > "$log" 2>&1 < /dev/null &
  P=$!
  local B="" i
  for i in $(seq 1 240); do
    kill -0 $P 2>/dev/null || { echo "parou aos $((i * 5)) s"; tail -3 "$log"; return 1; }
    # Em um minuto e meio o Linux já tem de estar falando.
    if [ "$i" = 18 ] && [ "$(sed -n '/booting the kernel/,$p' "$log" | wc -l)" -lt 8 ]; then echo "não passou do começo"; return 1; fi
    B=$(timeout 20 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
    [ "$B" = 1 ] && { echo "ligou em $((i * 5)) s"; return 0; }
    [ $((i % 24)) = 0 ] && echo "$((i * 5)) s: $(timeout 10 adb devices | tail -n +2 | tr '\n' ' ')"
    sleep 5
  done
  echo "não ligou em 20 minutos"; return 1
}
liga 4969155 comum || liga 4266726 comum || liga 4969155 unix -qemu -clock unix || liga 5395263 unix -qemu -clock unix || { echo "nenhum ligou"; exit 1; }
adb root > /dev/null 2>&1; sleep 5; timeout 60 adb wait-for-device
adb shell getprop ro.product.cpu.abi; adb shell cat /proc/cpuinfo | head -12
# Só os motores dos videogames, sem o app.
if [ -n "${ARM_MOTORES:-}" ]; then RITMO=1 bash tests/jogos/android.sh armeabi-v7a test-out/arm; R=$?; kill $P 2>/dev/null; exit $R; fi
# Com a tela apagada, ele dormiria de verdade e não responderia mais: veja emulador.sh.
adb shell "chmod 000 /sys/power/state /sys/power/wakeup_count" > /dev/null 2>&1
adb shell setprop sys.boot_completed 0; adb shell stop; sleep 3; adb shell start
for i in $(seq 1 120); do [ "$(timeout 20 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 5; done
adb shell mount | grep -i sdcard | head -2
sleep 20; adb shell input keyevent 82; adb shell input keyevent 4
adb logcat -c; adb logcat -v time > test-out/logcat.txt 2>/dev/null &
LOG=$!
R=0
if [ -z "${ARM_SO:-}" ]; then
  python3 -u "ci/${ARM_ROTEIRO:-braco}.py" apk test-out 2>&1 | tee test-out/saida.log
  R=${PIPESTATUS[0]}
fi
# Depois, o estúdio e a escrita inteiros, com a versão de ensaio, na lentidão de um processador antigo.
if [ -n "${ARM_TUDO:-}" ]; then
  mkdir -p test-out/tudo; adb uninstall os.cloudpanels.duo.lite; kill $LOG 2>/dev/null
  adb logcat -c; adb logcat -v time > test-out/tudo/logcat.txt 2>/dev/null &
  node tests/e2e/mesa.mjs 8765 > test-out/tudo/servidor.log 2>&1 &
  LENTO=2 python3 -u ci/partes.py apk test-out/tudo "$ARM_TUDO" 2>&1 | tee test-out/tudo/saida.log
  [ "${PIPESTATUS[0]}" = 0 ] || R=1
fi
kill $P 2>/dev/null
exit "$R"
