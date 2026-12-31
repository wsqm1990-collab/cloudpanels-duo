#!/usr/bin/env bash
# Os jogos dentro de .7z, .rar e .zip, no computador: tests/pack/pc.sh PASTA (com as classes já compiladas dos outros ensaios no caminho).
set -euo pipefail
cd "$(dirname "$0")/../.."
T="$1"; LIB=lib/j6.0.0.jar:lib/slf.jar:lib/slfnop.jar; mkdir -p "$T"/{c,s}
J="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
bash pack/fontes.sh "gcc -Wno-unused-parameter -I$J/include -I$J/include/linux" "$T/libcaixa.so" pack/jni.c -shared -lz -lpthread
# A mesma biblioteca com a memória vigiada, sozinha.
CPU="-g -fsanitize=address,undefined -fno-sanitize-recover=undefined" bash pack/fontes.sh gcc "$T/pc" tests/pack/pc.c -lz -lpthread
P=src/os/cloudpanels/play R=src/os/cloudpanels/reader
javac -encoding UTF-8 -nowarn -d "$T/c" -cp "$LIB" $(find tests/shim tests/pack/shim -name '*.java') $P/{Box,Blocks,Crate,Older,Sack,Going,Peek,Hint,Zips,Finder,Carrier,Machine,Covers,Game}.java $R/{ArchiveIndex,Names,Unrar,Rar,Cloud,Account,Peel,Hashcash,Meter,Sync,Depot,Trouble,Bale,Flow,Stash}.java src/os/cloudpanels/books/Kind.java tests/pack/*.java
for f in tests/rar/*.rar tests/pack/solido*.rar; do ASAN_OPTIONS=detect_leaks=1 "$T/pc" lista "$f" > /dev/null || { echo "FALHA $f"; exit 1; }; done
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -Djava.library.path="$T" -Dsete=tests/pack/sete.py -Dsolido=tests/pack/solido.rar -Dxml="$(awk -F'\t' '$1 == "test-v4.rar" && $2 ~ /addon.xml/ { print $4 }' tests/rar/esperado.tsv)" -cp "$T/c:$LIB" os.cloudpanels.play.Caixas tests/rar tests/pack/nomes.txt
node tests/pack/longe.mjs "$T/c:$LIB" "$T"
node tests/pack/fardo.mjs "$T/c:$LIB" "$T"
