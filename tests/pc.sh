#!/usr/bin/env bash
# Ensaios que não precisam de Android: ordem das páginas, RAR, MEGA e sincronização.
set -euo pipefail
cd "$(dirname "$0")/.."
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
LIB=lib/j6.0.0.jar:lib/slf.jar:lib/slfnop.jar
python3 celular/selar.py --conferir
R=src/os/cloudpanels/reader
javac -encoding UTF-8 -nowarn -d "$T" -cp "$LIB" $(find tests/shim -name '*.java') tests/RarCheck.java tests/sync/Tab3.java $R/{ArchiveIndex,Names,Unrar,Rar,Cloud,Hashcash,Meter,Sync}.java
java -cp "$T:$LIB" os.cloudpanels.reader.RarCheck tests/rar
mkdir "$T/qr"; javac -encoding UTF-8 -nowarn -d "$T/qr" -cp lib/zxing-3.3.3.jar $R/QREye.java tests/QRCheck.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/qr:lib/zxing-3.3.3.jar" os.cloudpanels.reader.QRCheck
node tests/ordem.mjs "$T:$LIB"
node tests/e2e/mega.mjs "$T:$LIB"
if [ -n "${CLOUDPANELS:-}" ]; then node tests/sync/ensaio.mjs "$CLOUDPANELS" "$T:$LIB"; else echo "(sincronização: informe CLOUDPANELS com uma cópia do original para ensaiar os dois juntos)"; fi
