#!/usr/bin/env bash
# Os jogos dentro de .7z, .rar, .zip e .ecm, no computador: tests/pack/pc.sh PASTA (com as classes já compiladas dos outros ensaios no caminho).
set -euo pipefail
cd "$(dirname "$0")/../.."
T="$1"; LIB=lib/j6.0.0.jar:lib/slf.jar:lib/slfnop.jar; mkdir -p "$T"/{c,s,ps1}
J="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
bash pack/fontes.sh "gcc -Wno-unused-parameter -I$J/include -I$J/include/linux" "$T/libcaixa.so" pack/jni.c -shared -lz -lpthread
# A mesma biblioteca com a memória vigiada, sozinha.
CPU="-g -fsanitize=address,undefined -fno-sanitize-recover=undefined" bash pack/fontes.sh gcc "$T/pc" tests/pack/pc.c -lz -lpthread
python3 tests/jogos/ps1.py "$T/ps1" > /dev/null
python3 tests/pack/ecm.py disco "$T/ps1/misto.bin" 6 "$T/ps1/ensaio.bin"
python3 tests/pack/ecm.py aperta "$T/ps1/misto.bin" "$T/ps1/misto.bin.ecm"
P=src/os/cloudpanels/play R=src/os/cloudpanels/reader
javac -encoding UTF-8 -nowarn -d "$T/c" -cp "$LIB" $(find tests/shim tests/pack/shim -name '*.java') $P/{Box,Blocks,Crate,Older,Going,Peek,Hint,Zips,Finder,Carrier,Disc,Machine,Covers,Game}.java $R/{ArchiveIndex,Names,Unrar,Rar,Cloud,Account,Peel,Hashcash,Meter,Sync,Depot,Trouble}.java tests/pack/*.java
for f in tests/rar/*.rar tests/pack/solido.rar; do ASAN_OPTIONS=detect_leaks=1 "$T/pc" lista "$f" > /dev/null || { echo "FALHA $f"; exit 1; }; done
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -Djava.library.path="$T" -Dsete=tests/pack/sete.py -Dmisto="$T/ps1/misto.bin" -Dsolido=tests/pack/solido.rar -Dxml="$(awk -F'\t' '$1 == "test-v4.rar" && $2 ~ /addon.xml/ { print $4 }' tests/rar/esperado.tsv)" -cp "$T/c:$LIB" os.cloudpanels.play.Caixas tests/rar "$T/ps1/ensaio.bin" tests/pack/nomes.txt
node tests/pack/longe.mjs "$T/c:$LIB" "$T" "$T/ps1"
