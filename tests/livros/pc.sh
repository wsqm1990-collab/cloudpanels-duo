#!/usr/bin/env bash
# Os livros sem Android: pc.sh [pasta para compilar] [rodadas]
set -euo pipefail
cd "$(dirname "$0")/../.."
D="${1:-$(mktemp -d)}"; B=src/os/cloudpanels/books; mkdir -p "$D"
javac -encoding UTF-8 -nowarn -Xlint:none -d "$D" $B/{Bag,Css,Epub,Find,Kind,Lexicon,Lines,Markup,Mobi,Pages,Part,Plain,Reads,Roots,Row,Ruler,Says,Setter,Style,Syllables,Volume,Weaver,Where}.java src/os/cloudpanels/reader/{ArchiveIndex,Names}.java tests/livros/pc/{Livros,Ordem,Palavras}.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Xmx96m -cp "$D" os.cloudpanels.books.Livros tests/livros/prontos assets/livros "${2:-300}"
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Xmx96m -cp "$D" os.cloudpanels.books.Palavras assets/livros/palavras.dic
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Xmx96m -cp "$D" os.cloudpanels.books.Ordem
