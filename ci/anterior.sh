#!/usr/bin/env bash
# Monta também a versão publicada antes desta, com a mesma chave de ensaio: ci/antes.py usa a antiga,
# instala a nova por cima e confere que nada se perde.
set -euo pipefail
TAG="${1:-v0.5.0-23}"; HERE="$PWD"
git fetch -q --depth 1 origin "refs/tags/$TAG:refs/tags/$TAG"
[ -d ../anterior ] || git worktree add -q ../anterior "$TAG"
(cd ../anterior && KEYSTORE="$HERE/out-mesa/teste.p12" KEY_PASS="so para teste" BUILD_NUMBER=60 LIBS= ENSAIO=mesa bash build.sh)
mkdir -p apk && cp ../anterior/out-mesa/Duo_Ensaio.apk apk/Versao_Anterior.apk
ls -l apk/Versao_Anterior.apk
