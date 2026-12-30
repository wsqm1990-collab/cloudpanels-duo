#!/usr/bin/env bash
# As páginas das HQs, com a memória vigiada, e com arquivos estragados.
set -euo pipefail
cd "$(dirname "$0")/../.."
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
CPU="-g -O1 -fsanitize=address,undefined -fno-sanitize-recover=undefined" bash plate/fontes.sh "${CC:-gcc}" "$T/folha" ../tests/folha/folha.c
"$T/folha" tests/folha "${1:-3000}"
