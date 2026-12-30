#!/usr/bin/env bash
# Monta também a versão publicada antes desta, com os motores que ela tinha, e com a mesma chave de ensaio: ci/ponte.py joga
# na antiga, instala a nova por cima e confere que tudo o que era dele continua.
set -euo pipefail
TAG="${1:-v0.19.1-77}"; HERE="$PWD"
git fetch -q --depth 1 origin "refs/tags/$TAG:refs/tags/$TAG"
[ -d ../ponte ] || git worktree add -q ../ponte "$TAG"
cd ../ponte
[ -f out-motores/x86/libpcsx.so ] || ABIS=x86 bash motores/monta.sh
KEYSTORE="$HERE/out-mesa/teste.p12" KEY_PASS="so para teste" BUILD_NUMBER=177 LIBS= ENSAIO=mesa bash build.sh
mkdir -p "$HERE/apk" && cp out-mesa/Duo_Ensaio.apk "$HERE/apk/Versao_Da_Ponte.apk"
ls -l "$HERE/apk/Versao_Da_Ponte.apk"
