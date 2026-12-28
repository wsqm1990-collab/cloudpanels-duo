#!/usr/bin/env bash
# Guarda o resultado de um trabalho no ramo de resultados, ao lado dos outros da mesma rodada, sem esperar por eles.
# guarda.sh <ramo> <rodada> <pasta> <nome>. Precisa de GH_TOKEN.
set -uo pipefail
RAMO=$1 RODADA=$2 PASTA=$(realpath "$3") NOME=$4
U="https://x-access-token:$GH_TOKEN@github.com/$GITHUB_REPOSITORY"
export GIT_AUTHOR_NAME="CLOUDE OS" GIT_AUTHOR_EMAIL="build@users.noreply.github.com" GIT_COMMITTER_NAME="CLOUDE OS" GIT_COMMITTER_EMAIL="build@users.noreply.github.com"
for i in $(seq 1 15); do
  G=$(mktemp -d)
  antes=$(git ls-remote "$U" "refs/heads/$RAMO" | cut -f1)
  if [ -n "$antes" ] && git clone -q --depth 1 --branch "$RAMO" "$U" "$G" 2> /dev/null && [ "$(cat "$G/RODADA" 2> /dev/null)" = "$RODADA" ]; then cd "$G"
  else rm -rf "$G"; git init -q "$G"; cd "$G"; echo "$RODADA" > RODADA; fi
  rm -rf "$NOME"; cp -r "$PASTA" "$NOME"
  git add -A && git commit -qm "$NOME, rodada $RODADA"
  if git push -q --force-with-lease="refs/heads/$RAMO:$antes" "$U" "HEAD:refs/heads/$RAMO" 2> /dev/null; then echo "guardado: $RAMO/$NOME"; exit 0; fi
  cd /; sleep $((RANDOM % 7 + 2))
done
echo "não consegui guardar $NOME"; exit 1
