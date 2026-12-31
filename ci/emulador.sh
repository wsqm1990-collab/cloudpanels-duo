#!/usr/bin/env bash
# Roda dentro do emulador do GitHub: instala a versão de ensaio e segue o roteiro, com fotos das telas.
set -euo pipefail
mkdir -p test-out
# As HQs em CB7 do ensaio do leitor: uma vai para o tablet, a outra fica no MEGA de mentira.
if [[ "${SO_TELAS:-}" == *leitor* || "${SO_TELAS:-}" == *ponte* ]]; then python3 ci/fechadas.py /tmp/fechadas; export EXTRA=/tmp/fechadas/mega; fi
node tests/e2e/mesa.mjs 8765 > test-out/servidor.log 2>&1 &
SERVER=$!
python3 -m pip install --quiet --disable-pip-version-check --break-system-packages pillow || true
adb wait-for-device
# A memória de um Galaxy Tab 3 7.0: 64 MB para cada app, 128 MB para quem pede mais.
adb root >/dev/null 2>&1 || true; sleep 3; adb wait-for-device
adb shell setprop dalvik.vm.heapgrowthlimit 64m; adb shell setprop dalvik.vm.heapsize 128m
# Quem cuida da câmera só olha este aviso ao começar, e às vezes começa antes dele: começa outra vez.
adb shell setprop qemu.sf.fake_camera back
# Com a tela apagada, este Android simulado dorme de verdade e nunca mais responde. Num tablet, o relógio o acorda.
adb shell "chmod 000 /sys/power/state /sys/power/wakeup_count /sys/power/autosleep" > /dev/null 2>&1 || true
adb shell ls -l /sys/power 2>/dev/null | tr -d '\r' > test-out/energia.txt || true
adb shell setprop sys.boot_completed 0; adb shell stop; adb shell stop media; sleep 2; adb shell start media; sleep 1; adb shell start
for i in $(seq 1 90); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 2; done
sleep 4; adb shell input keyevent 82; adb shell input keyevent 4
{ for p in ro.build.version.release dalvik.vm.heapgrowthlimit dalvik.vm.heapsize ro.sf.lcd_density; do echo "$p = $(adb shell getprop $p | tr -d '\r')"; done; adb shell wm size 2>/dev/null | tail -1; adb shell dumpsys media.camera | grep -i -m1 "number of camera"; } | tee test-out/android.txt || true
# O idioma em que o app abre no ensaio. Sem dizer nada, português.
[ -z "${IDIOMA:-}" ] || adb shell "echo $IDIOMA > /data/local/tmp/idioma; chmod 644 /data/local/tmp/idioma"
adb logcat -c || true
adb logcat -v time > test-out/logcat.txt 2>/dev/null &
LOG=$!
trap 'kill $SERVER $LOG 2>/dev/null || true' EXIT
case "${SO_TELAS:-}" in
  "") python3 -u ci/roteiro.py apk test-out 2>&1 | tee test-out/saida.log ;;
  1) python3 -u ci/vistas.py apk test-out 2>&1 | tee test-out/saida.log ;;
  macaco) python3 -u ci/macaco.py apk test-out 2 estudio,caderno,texto,selecao,transforma,animado,galeria,agenda,listas,biblioteca,leitor,inicio 2>&1 | tee test-out/saida.log ;;
  macacolivros) python3 -u ci/macaco.py apk test-out 2 estante,livro,palavra,ouvindo,pdf 2>&1 | tee test-out/saida.log ;;
  macacojogos) python3 -u ci/macaco.py apk test-out 3 sala,jogo,menu 2>&1 | tee test-out/saida.log ;;
  *) python3 -u ci/partes.py apk test-out "$SO_TELAS" 2>&1 | tee test-out/saida.log ;;
esac
