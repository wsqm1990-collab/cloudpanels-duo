#!/usr/bin/env bash
# Traz também a versão publicada antes desta, a última que tinha o fliperama: o app de ensaio que o GitHub guardou da corrida que a
# publicou, com os motores dela, assinado outra vez com a chave deste ensaio. ci/ponte.py joga na antiga, instala a nova por cima e
# confere que o que era dele continua.
set -euo pipefail
TAG="${1:-v0.21.0-83}"; CORRIDA="${2:-52881280247}"; T="$(mktemp -d)"
git fetch -q --depth 1 origin "refs/tags/$TAG:refs/tags/$TAG"
[ -d ../ponte ] || git worktree add -q ../ponte "$TAG"
gh run download "$CORRIDA" --repo "$GITHUB_REPOSITORY" --name apk --dir "$T"
ls -l "$T"
"$ANDROID_HOME/build-tools/34.0.0/apksigner" sign --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
  --min-sdk-version 19 --ks out-mesa/teste.p12 --ks-type PKCS12 --ks-pass "pass:so para teste" --out apk/Versao_Da_Ponte.apk "$(ls "$T"/Duo_Ensaio*.apk)"
rm -rf "$T"
ls -l apk/Versao_Da_Ponte.apk
