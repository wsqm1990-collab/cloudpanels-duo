#!/usr/bin/env bash
# O mesmo ensaio dos motores dentro de um Android ligado: o do emulador ou o do tablet.
# Uso: android.sh <processador> <saída>. Precisa de out-motores e do adb.
set -uo pipefail
cd "$(dirname "$0")/../.."
ABI="$1"; O="$2"; L=/data/local/tmp/jogos; mkdir -p "$O"
adb shell "rm -r $L" > /dev/null 2>&1; adb shell mkdir -p $L/jogos
for f in out-motores/ensaio/$ABI/* out-motores/$ABI/*.so tests/jogos/pc.sh tests/jogos/lista.txt; do adb push "$f" $L/ > /dev/null 2>&1; done
for f in assets/jogos/*.* ${MAIS:+"$MAIS"/*}; do adb push "$f" $L/jogos/ > /dev/null 2>&1; done
# E os que são feitos na hora.
python3 tests/jogos/treme.py /tmp/feitos && python3 tests/jogos/fliperama.py /tmp/feitos && for f in /tmp/feitos/*; do adb push "$f" $L/jogos/ > /dev/null 2>&1; done
# Só os motores que foram montados.
cat tests/jogos/lista.txt tests/jogos/feitos.txt ${MAIS:+tests/jogos/mais.txt} | while read -r m r; do [ ! -f "out-motores/$ABI/lib$m.so" ] || echo "$m $r"; done > /tmp/lista.txt; adb push /tmp/lista.txt $L/lista.txt > /dev/null 2>&1
adb shell "chmod 755 $L $L/pc $L/ritmo"
# A versão rápida do Game Boy Advance é feita para o ARM; no emulador x86 ele vai na segura.
EXTRA=""; [ "$ABI" = x86 ] && EXTRA="gpsp_drc=disabled"
# O shell do Android 4.4 é pobre: nada de dirname nem de grep.
adb shell "cd $L && while read m j q b; do case \$m in snes9x|snes9xleve|picodrive|gpsp|mame) echo == \$m \$j; mkdir -p saida/\$m-\$j; ./pc $L/lib\$m.so $L/jogos/\$j $L/saida/\$m-\$j \$q \$b $EXTRA < /dev/null; echo codigo \$?;; esac; done < lista.txt" 2>&1 | tr -d '\r' | tee "$O/motores.txt"
adb pull $L/saida "$O" > /dev/null 2>&1
if [ -n "${RITMO:-}" ] && [ -f "out-motores/$ABI/libsnes9xleve.so" ]; then adb shell "cd $L && ./ritmo $L/libsnes9xleve.so $L/jogos/horizontal-shooter.sfc $L/saida" 2>&1 | tr -d '\r' | tee "$O/ritmo.txt"; fi
q=$(wc -l < /tmp/lista.txt); n=$(grep -c '^codigo 0' "$O/motores.txt"); v=$(grep -c 'treme com' "$O/motores.txt"); echo "$n de $q jogos certos; tremeu $v vezes"
[ "$n" = "$q" ] && [ "$q" -gt 0 ] && { [ "$v" = 4 ] || [ ! -f "out-motores/$ABI/libgpsp.so" ]; }
