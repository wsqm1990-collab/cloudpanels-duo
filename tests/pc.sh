#!/usr/bin/env bash
# Ensaios que não precisam de Android: motor de desenho, ordem das páginas, RAR, MEGA e sincronização.
set -euo pipefail
cd "$(dirname "$0")/.."
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
LIB=lib/j6.0.0.jar:lib/slf.jar:lib/slfnop.jar
python3 celular/selar.py --conferir
python3 ci/lingua.py
# O motor de desenho, com a memória vigiada.
mkdir "$T/motor"; gcc -std=gnu99 -g -O1 -fsanitize=address,undefined -fno-sanitize-recover=undefined -w native/{core,brush,tools,png,film}.c tests/motor/motor.c -o "$T/motor/motor" -lm -lz -lpthread
"$T/motor/motor" "$T/motor" assets/pinceis.txt
# Os balões que chegam mais perto na leitura por quadro.
mkdir "$T/perto"; javac -encoding UTF-8 -nowarn -d "$T/perto" src/os/cloudpanels/reader/Closer.java tests/PertoCheck.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/perto" os.cloudpanels.reader.PertoCheck sozinho
# Quem é quem num balão, o que se tira da enciclopédia, e o mapa de um volume grande: casos com a resposta certa.
mkdir "$T/quem"; javac -encoding UTF-8 -nowarn -d "$T/quem" $(find tests/shim/org -name '*.java') tests/shim/os/cloudpanels/cloude/T.java src/os/cloudpanels/reader/{Folk,Wiki,Match,Stories,Tome}.java tests/quem/Quem.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/quem" os.cloudpanels.reader.Quem tests/quem/casos.jsonl
# Os livros: o que cada arquivo diz de si, as linhas e as páginas sem perder uma letra, um PDF que volta a ser texto, e arquivos estragados.
bash tests/livros/pc.sh "$T/livros"
# Quem está na folha: a caneta, os dedos ou a mão, com milhares de toques sorteados.
mkdir "$T/toque"; javac -encoding UTF-8 -nowarn -d "$T/toque" tests/toque/android/view/MotionEvent.java src/os/cloudpanels/cloude/Hand.java tests/shim/os/cloudpanels/cloude/T.java tests/toque/Toque.java
java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp "$T/toque" Toque 400
# As páginas das HQs: as cores de todo tipo de JPEG, os pedaços que a tela pede, e arquivos estragados.
bash tests/folha/pc.sh 3000
# As músicas e os efeitos da leitura em voz alta.
gcc -std=gnu99 -g -O2 -fsanitize=address,undefined -fno-sanitize-recover=undefined -w native/sound.c tests/motor/som.c -o "$T/motor/som" -lm
"$T/motor/som"
# A conta da senha do MEGA.
gcc -std=gnu99 -g -O2 -fsanitize=address,undefined -fno-sanitize-recover=undefined -Wall native/{key,cash}.c tests/motor/chave.c -o "$T/motor/chave"
"$T/motor/chave"
# Os pincéis do Procreate, com arquivos feitos aqui no mesmo formato.
mkdir "$T/lista"; javac -encoding UTF-8 -nowarn -d "$T/lista" src/os/cloudpanels/brisa/Plist.java tests/ListaCheck.java
python3 tests/pincel.py - "$T/um.archive"; java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/lista" os.cloudpanels.brisa.ListaCheck "$T/um.archive"
# Quanto a bateria gasta por hora, com e sem a economia.
mkdir "$T/medidor"; javac -encoding UTF-8 -nowarn -d "$T/medidor" src/os/cloudpanels/cloude/Gauge.java tests/MedidorCheck.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/medidor" os.cloudpanels.cloude.MedidorCheck
R=src/os/cloudpanels/reader
# Os botões de combo dos videogames, quadro por quadro.
gcc -std=gnu11 -O2 -Wall -o "$T/combo" tests/jogos/combo.c play/combo.c && "$T/combo"
G=src/os/cloudpanels/play
# O controle de cada jogo: o que a IA responde, ordenado e conferido, em 8 mil arranjos; e os dedos nos botões que flutuam.
mkdir "$T/plano" "$T/botoes" "$T/figurinha"
javac -encoding UTF-8 -nowarn -d "$T/plano" $(find tests/shim/org tests/shim/android tests/shim/os/cloudpanels/cloude tests/pack/shim/android tests/plano -name '*.java') $G/{Machine,Combo,Layout,Scene,Walk,Plan,Signs,Dress,Meaning,Sage,Covers}.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/plano" os.cloudpanels.play.Planos "$T/plano/pedidos" assets/jogos/controles.json
javac -encoding UTF-8 -nowarn -d "$T/botoes" $(find tests/shim/org tests/shim/android tests/shim/os/cloudpanels/cloude tests/pack/shim/android tests/botoes -name '*.java') tests/toque/android/view/MotionEvent.java $G/{Machine,Combo,Layout,Scene,Walk,Plan,Signs,Dress,Meaning,Covers,Pad,Slide,Swipe,Guide}.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/botoes" os.cloudpanels.play.Botoes
# O controle por deslize: os casos da especificação, em cada videogame e em cada visual, e dedos ao acaso comparados com a regra.
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/botoes" os.cloudpanels.play.Deslize "$T/fitas"
# Dos dedos ao jogo: o que cada motor lê, quadro por quadro. Precisa deles montados para este computador.
if [ -n "${MOTORES:-}" ]; then gcc -std=gnu11 -O2 -o "$T/pc" tests/jogos/pc.c play/{host,mix,rewind,combo}.c -lz -ldl -lm -lpthread && python3 tests/jogos/fitas.py confere "$T/fitas" "$T/pc" "$MOTORES"; else python3 tests/jogos/fitas.py jogos "$T/fitas"; echo "(as fitas dos motores: informe MOTORES, a pasta deles; no Android simulado, ci/deslize.py)"; fi
# A tesoura que recorta os desenhos dele para os botões.
javac -encoding UTF-8 -nowarn -d "$T/figurinha" src/os/cloudpanels/play/Scissors.java tests/figurinha/Figurinha.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/figurinha" Figurinha
javac -encoding UTF-8 -nowarn -d "$T" -cp "$LIB" $(find tests/shim tests/pack/shim -name '*.java') tests/RarCheck.java tests/sync/Tab3.java src/os/cloudpanels/books/Kind.java $R/{ArchiveIndex,Names,Unrar,Rar,Cloud,Account,Peel,Hashcash,Meter,Sync,Depot,Trouble}.java $G/{Machine,Box,Blocks,Crate,Older,Sack,Going,Peek,Hint,Zips,Finder,Carrier,Covers,Game}.java
java -cp "$T:$LIB" os.cloudpanels.reader.RarCheck tests/rar
# Os jogos guardados em .7z, .rar e .zip, no cartão e no MEGA, com a biblioteca de verdade.
bash tests/pack/pc.sh "$T/pack"
# A capa de cada jogo, por nomes como os que os arquivos têm, e pelo número.
mkdir "$T/capas"; javac -encoding UTF-8 -nowarn -d "$T/capas" $(find tests/shim/os/cloudpanels/cloude tests/pack/shim/android -name '*.java') $G/{Covers,Machine}.java tests/jogos/Capas.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/capas" os.cloudpanels.play.Capas tests/jogos/capas.txt
mkdir "$T/qr"; javac -encoding UTF-8 -nowarn -d "$T/qr" -cp lib/zxing-3.3.3.jar $R/QREye.java tests/QRCheck.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$T/qr:lib/zxing-3.3.3.jar" os.cloudpanels.reader.QRCheck
node tests/ordem.mjs "$T:$LIB"
node tests/e2e/mega.mjs "$T:$LIB"
node tests/e2e/conta.mjs "$T:$LIB"
if [ -n "${CLOUDPANELS:-}" ]; then node tests/sync/ensaio.mjs "$CLOUDPANELS" "$T:$LIB"; else echo "(sincronização: informe CLOUDPANELS com uma cópia do original para ensaiar os dois juntos)"; fi
