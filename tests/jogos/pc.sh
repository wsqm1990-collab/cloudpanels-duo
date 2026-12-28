#!/usr/bin/env bash
# Cada motor com um jogo livre. Uso: pc.sh <programa> <pasta dos motores> <pasta dos jogos> <saída> [final dos nomes]
# Serve aqui, com os motores montados para este computador, e dentro do Android, pelo adb shell.
P="$1"; M="$2"; J="$3"; O="$4"; FIM="$5"; R=0; mkdir -p "$O"
while read -r motor jogo quadros botoes; do
  case "$motor" in ''|'#'*) continue ;; esac
  echo "== $motor $jogo"
  "$P" "$M/lib$motor$FIM.so" "$J/$jogo" "$O/$motor-${jogo%.*}" "$quadros" "$botoes" < /dev/null 2>&1 | grep -v -E 'ym2413 state|FM polyphase' || true
  [ -f "$O/$motor-${jogo%.*}/bom" ] || { echo "FALHOU: $motor $jogo"; R=1; }
done < "${LISTA:-$(dirname "$0")/lista.txt}"
exit $R
