#!/usr/bin/env bash
# Monta a biblioteca: pack/fontes.sh COMPILADOR SAIDA opções... Cada biblioteca com a sua config.h.
set -euo pipefail
P="$(cd "$(dirname "$0")" && pwd)"; CC="$1"; TO="$2"; shift 2
O="$(mktemp -d)"; trap 'rm -rf "$O"' EXIT
op=(-std=gnu99 -O2 -fPIC -fvisibility=hidden -ffunction-sections -fdata-sections -fno-builtin-stpcpy)
for f in "$P"/lzma/*.c; do echo "$f" -DHAVE_CONFIG_H -I"$P/lzma"; done > "$O/l"
for f in "$P"/archive/*.c; do echo "$f" -DHAVE_CONFIG_H -D__LIBARCHIVE_BUILD -I"$P/archive" -I"$P/lzma"; done >> "$O/l"
xargs -P "$(nproc)" -L 1 sh -c 'cc="$1" o="$2"; shift 2; n="${3:-}"; f="$1"; shift; exec $cc -w "$@" -c "$f" -o "$o/$(echo "$f" | tr / _).o"' x "$CC ${op[*]} ${CPU:-}" "$O" < "$O/l"
$CC "${op[@]}" ${CPU:-} -Wall -I"$P/archive" "$O"/*.o "$P/pack.c" "$@" -Wl,--gc-sections -o "$TO"
