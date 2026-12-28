#!/usr/bin/env bash
# Mais jogos feitos por gente de hoje, só para ensaiar os motores: não vão no app nem ficam no repositório.
# Uso: baixa.sh <pasta>
set -uo pipefail
D="$(mkdir -p "$1" && cd "$1" && pwd)"; T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
pega() { # repositório, versão, arquivo...
  local r="$1" v="$2" f; shift 2
  git init -q "$T/x"; cd "$T/x" || return
  git remote add origin "https://github.com/$r"; git config remote.origin.promisor true; git config remote.origin.partialclonefilter blob:none
  git fetch -q --depth 1 --filter=blob:none origin "$v" && for f in "$@"; do git show "$v:$f" > "$D/$(basename "$f")" 2>/dev/null || { rm -f "$D/$(basename "$f")"; echo "não veio: $f"; }; done
  cd / && rm -rf "$T/x"
}
pega gbadev-org/games 5959586dbc2faf0e4e60351bc5761242ebccae2d entries/meteorain-gba-jam-2021/MeteoRain.gba entries/the-purple-night/the-purple-night.gba entries/ucity-advance/ucity-advance-v1.0.1.gba entries/attack-on-voxelburg/voxelburg_jam.gba entries/grimlight/grimlight-v14.gba entries/xniq/xniq-0.4.gba entries/solar-guard/Solar_Guard_GBA_JAM_2021.gba
pega gbdev/database 85f81ef3ab6f5a66ccf4ec2c6457b48026363ef0 entries/ucity/ucity.gbc entries/wyrmhole/Wyrmhole.gb entries/libbet/libbet.gb
ls -l "$D" | awk '{print $5,$9}'
