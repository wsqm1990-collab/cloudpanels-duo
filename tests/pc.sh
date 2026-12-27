#!/usr/bin/env bash
# Ensaios que não precisam de Android: ordem das páginas, RAR, MEGA e sincronização.
set -euo pipefail
cd "$(dirname "$0")/.."
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
LIB=lib/j6.0.0.jar:lib/slf.jar:lib/slfnop.jar
R=src/os/cloudpanels/reader
javac -encoding UTF-8 -nowarn -d "$T" -cp "$LIB" $(find tests/shim -name '*.java') tests/RarCheck.java tests/sync/Tab3.java $R/{ArchiveIndex,Names,Unrar,Rar,Cloud,Hashcash,Meter,Sync}.java
java -cp "$T:$LIB" os.cloudpanels.reader.RarCheck tests/rar
node tests/ordem.mjs "$T:$LIB"
node tests/e2e/mega.mjs "$T:$LIB"
if [ -n "${CLOUDPANELS:-}" ]; then node tests/sync/ensaio.mjs "$CLOUDPANELS" "$T:$LIB"; else echo "(sincronização: informe CLOUDPANELS com uma cópia do original para ensaiar os dois juntos)"; fi
