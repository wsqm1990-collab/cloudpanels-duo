#!/usr/bin/env bash
# O mesmo ensaio dos motores dentro de um Android ligado: o do emulador ou o do tablet.
# Uso: android.sh <processador> <saída>. Precisa de out-motores e do adb.
set -uo pipefail
cd "$(dirname "$0")/../.."
ABI="$1"; O="$2"; L=/data/local/tmp/jogos; mkdir -p "$O"
adb shell "rm -r $L" > /dev/null 2>&1; adb shell mkdir -p $L/jogos
for f in out-motores/ensaio/$ABI/* out-motores/$ABI/*.so tests/jogos/pc.sh tests/jogos/lista.txt; do adb push "$f" $L/ > /dev/null 2>&1; done
for f in assets/jogos/*.* ${MAIS:+"$MAIS"/*}; do adb push "$f" $L/jogos/ > /dev/null 2>&1; done
# O disco de PlayStation 1 é feito na hora: não há um livre, pronto, que possa vir junto.
python3 tests/jogos/ps1.py /tmp/ps1 && python3 tests/jogos/treme.py /tmp/ps1 && for f in /tmp/ps1/*; do adb push "$f" $L/jogos/ > /dev/null 2>&1; done
cat tests/jogos/lista.txt tests/jogos/ps1.txt tests/jogos/treme.txt tests/jogos/anda.txt ${MAIS:+tests/jogos/mais.txt} > /tmp/lista.txt; adb push /tmp/lista.txt $L/lista.txt > /dev/null 2>&1
adb shell "chmod 755 $L $L/pc $L/ritmo"
# A versão rápida do Game Boy Advance é feita para o ARM; no emulador x86 ele vai na segura.
EXTRA=""; [ "$ABI" = x86 ] && EXTRA="gpsp_drc=disabled pcsx_rearmed_drc=disabled"
# O shell do Android 4.4 é pobre: nada de dirname nem de grep.
adb shell "cd $L && while read m j q b; do case \$m in fceumm|snes9x|snes9xleve|picodrive|gambatte|gpsp|stella|pcsx) echo == \$m \$j; mkdir -p saida/\$m-\$j; ./pc $L/lib\$m.so $L/jogos/\$j $L/saida/\$m-\$j \$q \$b $EXTRA < /dev/null; echo codigo \$?;; esac; done < lista.txt" 2>&1 | tr -d '\r' | grep -v -E 'ym2413 state|FM polyphase' | tee "$O/motores.txt"
adb pull $L/saida "$O" > /dev/null 2>&1
if [ -n "${RITMO:-}" ]; then adb shell "cd $L && ./ritmo $L/libgambatte.so $L/jogos/renegade-rush.gb $L/saida" 2>&1 | tr -d '\r' | tee "$O/ritmo.txt"; fi
n=$(grep -c '^codigo 0' "$O/motores.txt"); t=$(grep -c '^codigo' "$O/motores.txt"); v=$(grep -c 'treme com' "$O/motores.txt"); a=$(grep -c 'analógico [57]$' "$O/motores.txt"); echo "$n de $t jogos certos; tremeram $v de 12 vezes; ouviram o analógico $a de 2"
[ "$n" = "$t" ] && [ "$t" -gt 10 ] && [ "$v" = 12 ] && [ "$a" = 2 ]
