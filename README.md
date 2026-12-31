# CLOUDE OS

App para o Galaxy Tab 3 7.0 (SM-T211, Android 4.4.2, ARMv7, 1 GB de memória, tela de 600 × 1024). O tablet liga nele e tem cinco portas: **quadrinhos** (HQs do MEGA, do tablet ou do cartão, com a cara e os recursos do CloudPanels), **livros** (EPUB, MOBI, AZW3, PDF e TXT, com a letra, o fundo e as margens de quem lê), **desenhar** (a Brisa, um estúdio com pincéis, camadas e animação), **escrever** (agenda, cadernos à mão e listas) e **jogar** (Super Nintendo, Mega Drive e Game Boy Advance, com o controle de cada um como era). Desenhar, escrever e jogar funcionam sem internet.

Ele não troca o Android: é um app que ocupa a tela inteira e pode ser a tela inicial. Não mexe no sistema, e dá para voltar ao início da Samsung nos Ajustes.

O pacote continua `os.cloudpanels.duo.lite`, para atualizar por cima do Duo Lite sem perder nada. Não altera o CloudPanels do iPad: só usa a mesma conta de sincronização, e só depois que o dono entra.

<p><img src="telas/01-Inicio.png" width="195"> <img src="telas/02-Tutorial.png" width="195"> <img src="telas/03-Biblioteca.png" width="195"> <img src="telas/04-Estante.png" width="195"></p>
<p><img src="telas/05-Leitor.png" width="195"> <img src="telas/06-Balao.png" width="195"> <img src="telas/07-Colecoes.png" width="195"> <img src="telas/08-Desenhar.png" width="195"></p>
<p><img src="telas/26-Livros.png" width="195"> <img src="telas/27-Letras.png" width="195"> <img src="telas/28-Grifos.png" width="195"> <img src="telas/29-Dicionario.png" width="195"></p>
<p><img src="telas/09-Pinceis.png" width="195"> <img src="telas/10-Camadas.png" width="195"> <img src="telas/11-Agenda.png" width="195"> <img src="telas/12-Caderno.png" width="195"></p>
<p><img src="telas/13-Adicionar.png" width="195"> <img src="telas/14-Entrar-no-MEGA.png" width="195"> <img src="telas/15-Pastas-do-MEGA.png" width="195"> <img src="telas/16-Da-conta.png" width="195"></p>
<p><img src="telas/17-Jogar.png" width="195"> <img src="telas/18-Super-Nintendo.png" width="195"> <img src="telas/19-Mega-Drive.png" width="195"> <img src="telas/23-Game-Boy-Advance.png" width="195"></p>
<p><img src="telas/20-Deitado.png" width="396"></p>
<p><img src="telas/24-Deslize.png" width="195"> <img src="telas/25-Ajustar-o-deslize.png" width="195"></p>
<p><img src="telas/22-Controle-com-IA.png" width="195"> <img src="telas/21-Flutuantes.png" width="568"></p>

*Telas do Android 4.4 simulado, com HQs de teste.*

## Instalar

1. No celular, baixe `CloudPanels_Duo_Lite_Bluetooth.zip` em [Releases](../../releases/latest).
2. Mande para o tablet: segure o arquivo, **Compartilhar → Bluetooth**, escolha o tablet e aceite nele.
3. No tablet, em **Meus Arquivos → Bluetooth**, abra o ZIP, toque no APK e em **Instalar**. Se o Android pedir, permita fontes desconhecidas.

As versões seguintes o próprio app busca: **Ajustes → Atualizar o CLOUDE OS**.

## Usar

- **Idioma**: o app é em inglês e, na primeira vez, pergunta se deve ser em português, espanhol, francês, italiano ou alemão. Depois, em **Ajustes → Idioma · Language**. Os nomes dos botões, aqui, são os do português.
- **Início**: tocar na HQ ou no desenho continua de onde parou. **Biblioteca** e **Galeria** mostram o resto. Embaixo ficam Wi-Fi, brilho, som e Ajustes; a tecla Menu abre o painel rápido.
- **Economia de bateria**: em **Ajustes → Bateria** e no painel rápido. Vem desligada; pode ficar ligada ou ligar sozinha com pouca carga. Baixa a luz, apaga a tela mais cedo, põe o Wi-Fi para dormir com a tela, desliga o Bluetooth sem nada conectado e deixa para a tomada o que ninguém pediu. Não mexe no processador. Cada parte tem a sua chave, e tudo volta como estava. Um medidor diz quanto o tablet gasta por hora, com e sem ela.
- **Tela de bloqueio**: em **Ajustes**. O tablet tranca quando a tela apaga e quando liga, e abre deslizando, com um código de 4 a 8 números ou com um padrão de desenho. A imagem é o Guardião, a das nuvens (com um céu para cada hora) ou uma do dono: na galeria, segure um desenho e toque em **Usar na tela de bloqueio**. Quem esquece usa o código de reserva, fotografado na criação, ou pede e espera 24 horas. É um app que tranca a própria janela, não o Android: com o CLOUDE OS como sistema do tablet, cobre também os outros apps, mas o modo seguro do Android continua existindo. Serve para a casa, não para um cofre.
- **Entrar no MEGA**: **Biblioteca → Adicionar → Entrar no MEGA**, com o e-mail e a senha da conta e, para quem usa, o código das duas etapas. O tablet mostra as pastas, com quantas HQs há em cada uma; **Usar esta pasta** guarda a escolhida. Na entrada, o MEGA pede uma conta demorada, que o tablet faz sozinho em um ou dois minutos. Depois ele entra sozinho e, a cada vez que a biblioteca abre, pergunta só o que mudou. A senha serve para aquela entrada e não é guardada: fica a sessão, trancada no cofre do Android. **Sair da conta neste tablet** acaba com ela aqui e no MEGA. Se o tablet se perder, a sessão dele pode ser encerrada na página do MEGA, nas sessões da conta.
- **Uma pasta por link**: no celular, copie o link da pasta e abra `CloudPanels_QR.html` (vem junto na release, funciona sem internet). Ele mostra um QR Code para a câmera do tablet: segure a uns 30 cm, porque a câmera do Tab 3 não tem foco. Também dá para colar o link ou receber um `MEGA.txt` por Bluetooth. Quem tem o link completo pode abrir a pasta: guarde em particular.
- **Ler**: toque nos lados ou deslize para virar; no meio aparecem os controles; deitado, aparecem duas páginas; um toque num balão o traz para perto; dois toques ou dois dedos aproximam. Volume também vira página. Em **Balões** estão o **Balão por balão**, os **Balões legíveis** (lendo por quadro, os balões de letra pequena chegam mais perto sozinhos, depois do quadro inteiro) o **Traduzir balões** e o **Quem é?** (segurar o dedo num balão mostra o que ele diz no idioma do app, por escrito, e quem são os nomes que estão nele).
- **Livros**: separados dos quadrinhos, com estante, busca e **Continuar lendo** próprios. Os da conta do MEGA aparecem sozinhos, de qualquer pasta, com a mesma entrada dos quadrinhos; os do cartão e do tablet também. Um EPUB ou um MOBI aparece de onde estiver; um PDF ou um TXT, quando a pasta dele é de livros, e os outros ficam em **+ → PDFs e textos de outras pastas**, para escolher um a um ou a pasta inteira. Tocar num livro que está só no MEGA o traz inteiro para o tablet, e daí em diante ele abre sem internet. Na página, o lado direito avança, o esquerdo volta e o meio mostra os botões: letra (cinco tipos, um para quem tem dislexia), tamanho, espaço entre as linhas, margens, fundo, luz, sumário e marcas. O texto é ajustado parágrafo por parágrafo, com as palavras divididas em sílabas no idioma do livro. Embaixo aparece a página, a porcentagem, ou quanto falta do capítulo e do livro, no ritmo de quem lê. De um PDF o tablet tira as palavras, uma vez só, para a letra poder crescer; **Página original** mostra o arquivo como ele é. Segurar uma palavra a põe na mão, com duas pontas para puxar: grifos em quatro cores, anotações à mão ou com o teclado, copiar, procurar no livro, traduzir e o significado, que num livro em português vem de um dicionário de 110 mil palavras, sem internet. O que ela quer dizer naquela frase, a tradução e **Quem é?**, só pelo que já foi lido, são do assistente, com a chave de quem lê. **Ouvir o livro** lê em voz alta com a voz do Android, a frase acesa e a página junto, também com a tela apagada. Os livros protegidos pela loja em que foram comprados não abrem, e o app não tira a proteção.
- **Desenhar**: a **Galeria** guarda as folhas; escolhendo algumas, dá para juntar numa pilha ou fazer delas uma HQ. Dois dedos desfazem, três refazem, e a pinça aproxima; esperar no fim do traço acerta a forma; arrastar a cor para a folha preenche; segurar o conta-gotas abre um menu rápido, com seis botões à sua escolha. **Ações** tem texto e balões, guias, animação, o filme do desenho e as saídas em PNG, JPG, PSD, PDF, GIF e MP4. O que sai fica em `Pictures`, `Download` ou `Movies`, na pasta `CLOUDE OS`. Um PSD que chega por Bluetooth abre com as camadas; pincéis (`.brush`, `.brushset`) e paletas (`.swatches`) do Procreate também entram, com o traço parecido, não igual. **Pincel → +** faz um carimbo de qualquer imagem.
- **Escrever**: a agenda por dia, semana e mês, com compromissos, tarefas e aniversários que se repetem e avisam; a página do dia, para escrever à mão; cadernos com vários papéis; e listas. A caneta, a mão apoiada e a pinça funcionam como no desenho.
- **Jogar**: Super Nintendo, Mega Drive e Game Boy Advance. A sala dos videogames tem cada um em foto, com os jogos dele na prateleira logo embaixo. Em pé, o jogo fica numa TV de tubo e o controle de verdade embaixo dela, com cada botão no lugar e na cor certa; no Game Boy Advance é o próprio aparelho. Deitado, cada mão segura uma ponta do controle. O botão com os quatro cantos tira tudo e deixa só o jogo. No menu (o botão das três linhas, ou Voltar): salvar em oito lugares, o jeito da imagem, a velocidade, a foto e o **Controle**, com três estilos: **Como era**; **Do CLOUDE OS**, em seis materiais, onde cada botão muda de lugar e de tamanho, some ou aparece; e **Só o jogo**, com os botões por cima da imagem. Em todos se cria um botão que aperta vários (juntos, em sequência ou sem parar, com nome e cor, na tela ou num botão do controle Bluetooth) e se ensina um controle Bluetooth. **Montar o meu controle** põe em cada botão do jogo um desenho do que ele faz, no lugar e do tamanho que o dono quiser. O **Controle por deslize**, em **Controle → Modo de toque**, liga jogo por jogo e vem desligado: o polegar segura um botão e, sem soltar, desliza para cima ou para a esquerda para apertar outro junto; os botões, a sensibilidade e um atalho que aperta dois são escolhidos numa página com um lugar para experimentar. **Criar controle com IA** faz isso sozinho, em volta de onde os polegares descansam; vão para a Anthropic só o nome do jogo e uma foto da tela dele, com a chave do dono e só quando ele toca. Os botões se sentem: cada um empurra o dedo ao descer e ao voltar, com a força dele e do videogame, avisa quando o dedo escapa pela borda e afunda na tela. A força, o clique e o resto estão em **Toque dos botões**, também nos três pontinhos da sala. Segurar ⏪ volta no tempo; ⏩ acelera. O jogo se salva ao sair. Os jogos são os do dono: da pasta `Jogos` do cartão, do MEGA ou por Bluetooth, soltos ou dentro de um `.zip`, `.7z` ou `.rar`. A lista do MEGA procura na conta inteira, olha por dentro dos arquivos em dúvida sem baixar, e diz por que um não abre. Cinco jogos livres vêm junto. Cada jogo ganha a capa verdadeira da caixa dele, que vem uma vez só da coleção pública libretro-thumbnails; dá para trocar por outra dela, por uma imagem do tablet ou pela tela de abertura.
- **Traduzir**: um botão na barra do leitor. Segurar o dedo num balão mostra a tradução por escrito, com o texto original embaixo, sem voz. A IA lê cada página uma vez, com a chave do dono, e o que veio dela fica no tablet.
- **Ler em voz alta**: à parte do tradutor, em **Mais**. O assistente lê os balões e o Android fala, no idioma do app. Dá para ligar música de fundo e efeitos, feitos na hora pelo tablet. Em **⋯ → Continuar com a tela apagada**, a leitura segue sem ninguém olhar, e o narrador conta o que cada quadro mostra; os botões de pausar e de mudar de página ficam na tela de bloqueio, na notificação e no fone.
- **Quem é?**: desligado até o dono ligar. Segurar um balão mostra os nomes dele, e um toque num nome abre um cartão: quem ou o que é, de onde vem e o que aconteceu antes desta história. Nunca o que acontece na HQ que está sendo lida, nem depois dela. Quem escreve é a IA, com a chave do dono, a partir do que a Wikipédia diz; cada nome é perguntado uma vez e fica no tablet.
- **Dica detalhada**: nas coleções, os detalhes de um volume grande têm um botão que lê o volume inteiro uma vez, descobre em que página cada edição começa e escreve quais páginas ler. Primeiro ele olha o que o próprio arquivo diz (marcadores, pastas, nomes); só quando não diz nada, folhas com as páginas pequenas vão para a IA. Dá para parar e continuar depois. A dica fica só neste tablet: a coleção do iPad não muda.
- **Sem internet**: salve uma HQ ou uma pasta no cartão, ou ligue a **Leitura offline automática**.
- **Ler junto com o iPad**: entre com o e-mail e a senha da sincronização do CloudPanels. Você escolhe se o que lê aqui também vai para o iPad.
- **Assistente**: usa a API da Anthropic com a chave do dono. A chave entra por QR ou digitada, fica trancada no cofre do Android e só vai para a própria Anthropic.
- **Virar texto**: na agenda, a caneta azul abre uma folha, e o que se escreve nela vira um compromisso com o dia e a hora; nos cadernos e na página do dia, a letra dá lugar ao texto digitado, a página toda ou só o que está no laço. Quem lê é a IA, com a mesma chave. Só sai do tablet o que o dono escreveu ali, e só quando ele toca.
- **Se algo der errado**: **Ajustes → Manutenção**. Lá estão as medidas, o teste das conexões e, se o app fechou sozinho, o ponto do código onde parou (nunca títulos, pastas ou links).

## O que abre

CBZ, ZIP, CBR, RAR, CB7, CBT, TAR, PDF, JPG, PNG e WebP. CBR e CBZ do MEGA abrem página por página, de qualquer tamanho: RAR 4 e 5, sem compressão ou comprimidos. Um CB7, ou um CBR compactado em bloco, abre pela primeira página enquanto as outras saem; no MEGA, também, sem esperar o arquivo inteiro. Não abrem: os que têm senha ou estão divididos em partes. Um PDF, e um CBR em bloco de antes de 2013, precisam ser baixados inteiros antes.

Livros: `.epub` (2 e 3), `.mobi`, `.azw`, `.azw3`, `.prc`, `.pdf` e `.txt`. Não abrem: os que têm a proteção de uma loja, os `.kfx` dos Kindles mais novos, os PDFs com senha e os `.acsm`, que ainda não são o livro.

Jogos: `.sfc`, `.smc` e `.fig` do Super Nintendo; `.md`, `.gen`, `.smd` e `.bin` do Mega Drive; `.gba` do Game Boy Advance; também dentro de um `.zip`, `.7z` ou `.rar`, inteiro ou em partes (`.part1.rar`, `.r00`, `.7z.001`). Não abrem: os que têm senha. Um arquivo `.srm` ou `.sav` com o mesmo nome, ao lado do jogo, traz o que outro programa tinha salvado.

Até a 0.19.1 havia também Nintendinho, Master System, Game Gear, Game Boy, Game Boy Color, Atari 2600 e PlayStation. Quem tinha jogos deles não perde nada: a lista, os arquivos e o que foi salvo continuam no tablet.

## Como é feito

Java 8, sem Gradle nem bibliotecas de interface. `build.sh` usa aapt2, javac (JDK 17), d8 e apksigner.

| Onde | O quê |
|---|---|
| `src/.../cloude` | O sistema: tela inicial (`Desk`), painel rápido e Wi-Fi (`Quick`, `Radio`), luz (`Light`), peças de tela (`Kit`, `Ink`), tutorial (`Tour`, `Films`) |
| `src/.../cloude/T`, `lingua/`, `ci/lingua.py` | Os idiomas. No código as frases estão em inglês, dentro de `T.s("…")`; cada outro idioma é um arquivo de `lingua/`, com uma frase por linha. A montagem confere se não falta nenhuma e faz os arquivos que o app lê |
| `src/.../reader/Hall`, `Library`, `Facts` | A biblioteca: pastas do MEGA e do tablet juntas, filtros, coleções e estantes |
| `src/.../reader/Pages`, `Reader`, `Plate`, `Mosaic` | Páginas prontas antes de virar, numa linha de trabalho própria; a página inteira guardada na memória, e os quadrados nítidos do que está na tela; e o dedo, que leva a página sem espera e com embalo |
| `src/.../reader/Speech`, `Balloon`, `Panels` | Balões e quadros achados no próprio tablet |
| `src/.../books/Epub`, `Mobi`, `Plain`, `Bag` | Cada tipo de livro, aberto por pedaços: um de cada vez na memória, também quando o arquivo ainda está no MEGA |
| `src/.../books/Weaver`, `Markup`, `Css`, `Part` | O que está escrito num livro vira letras, estilos e blocos, sem navegador |
| `src/.../books/Setter`, `Syllables`, `Pages`, `Ruler` | As linhas de um parágrafo escolhidas todas juntas, as palavras divididas em sílabas, e as páginas |
| `src/.../books/Pdf`, `Lines`, `Flow` + `glyph/` | As letras de um PDF, com o lugar de cada uma, viram linhas, parágrafos, títulos e notas |
| `src/.../books/Study`, `Folio`, `Words`, `Sheets`, `Fitting`, `Index` | A leitura de um livro: a página que segue o dedo, a letra, o sumário e as marcas |
| `src/.../books/Cabinet`, `Books`, `Row`, `Jackets`, `Kind` | A estante dos livros: o que é um livro e o que não é, a ordem deles mesmo quando são milhares, as capas, e o que vem do MEGA |
| `src/.../books/Grasp`, `Marks`, `Seek`, `Find`, `Says` | As palavras na mão, os grifos, as anotações, a busca, e onde cada frase começa |
| `src/.../books/Gloss`, `Lexicon`, `Roots` | O dicionário que vem no app, e o caminho de uma palavra na frase até a que o dicionário tem |
| `src/.../books/Ask`, `Aloud` | O que o assistente conta de uma palavra ou de alguém, e o livro em voz alta |
| `src/.../reader/Lender` | Os livros da conta e dos links do MEGA, sem baixar nada além do que se pede |
| `src/.../reader/Closer` | Os balões legíveis: que parte do quadro mostrar, e em que ordem, para as letras ficarem do tamanho pedido |
| `src/.../reader/Oracle`, `Muse`, `Voice`, `Band` | O assistente, com a chave do dono, e a música e os sons de quando ele lê |
| `src/.../reader/Script`, `Listen` | As páginas lidas pela IA, cada uma uma vez só; e o que mantém a leitura acesa com a tela apagada, com os botões fora do app |
| `src/.../reader/Who`, `Folk`, `Wiki`, `Match`, `Stories` | Quem é: os nomes de um balão, o que se pergunta e o que se confere da resposta, o que se tira da Wikipédia, de que balão é cada fala, e que histórias ele já tem |
| `src/.../reader/Tome`, `Tomes` | O mapa de um volume grande, e quem o faz: as folhas de páginas pequenas, as perguntas e a dica |
| `src/.../reader/Rar`, `Unrar`, `ArchiveIndex` | CBR e CBZ lidos por trechos, no arquivo ou na rede |
| `src/.../reader/Bale`, `Flow` | CB7 e CBR em bloco: as páginas saem na ordem em que estão, cada uma para um arquivo seu, enquanto as primeiras já são lidas |
| `src/.../reader/Account`, `Peel`, `Mine` | A conta do MEGA: a entrada, a sessão, a lista das pastas (lida item por item, porque inteira não caberia na memória) e o que mudou desde a última vez |
| `src/.../reader/Cloud`, `Hashcash` | As HQs do MEGA, da conta ou de um link, e a verificação que ele às vezes pede |
| `src/.../reader/Sync`, `Together` | A lista de leitura dividida com o iPad |
| `src/.../reader/Saver` | HQs salvas no cartão |
| `src/.../reader/Shelves`, `Stash`, `Vault` | O que fica guardado no tablet, e a chave de tudo no AndroidKeyStore |
| `src/.../cloude/Gate`, `Porch`, `Sky`, `Board` | A tranca: quando fecha e o que cobre, o que se vê, a imagem e o que se mexe nela, o teclado e os pontos |
| `src/.../cloude/Thrift`, `Power`, `Awake`, `Gauge`, `Nap` | A economia de bateria: o que ela muda e devolve, a página dela, a tela que apaga sem ninguém, o medidor e a soneca dos rádios |
| `src/.../cloude/Keep`, `Smith` | O código e o padrão, de que só fica o resultado de uma conta sem volta (PBKDF2, com sal), as esperas e os ajustes |
| `src/.../cloude/Hand`, `Practice` | Quem está na folha: a caneta, os dedos ou a mão que descansa; e o treino dos gestos. A folha já vai com os dois dedos enquanto ainda pode ser só um toque, e volta se era |
| `src/.../cloude/Calm` | Enquanto um jogo roda ou um dedo move a tela, o que ninguém vê espera: downloads, arquivos sendo abertos, capas |
| `src/.../notes/Quill`, `Scribe` | A folha em que a caneta vira texto, e o pedido que vai para a IA |
| `src/.../brisa` | O estúdio: a folha (`Slate`), as barras (`Atelier`), pincéis, cores, camadas, seleção, transformação, ajustes, texto, animação, PSD e exportação |
| `src/.../notes` | A agenda, os cadernos, as listas e os lembretes |
| `src/.../play` | Jogar: a sala e as prateleiras (`Arcade`, `Room`, `Place`, `Games`, `Finder`, `Carrier`), os videogames como eram (`Scene`, onde está cada coisa; `Scenery`, como ela aparece), o que há no MEGA (`Fetch`, a tela; `Hint`, o que um nome diz; `Peek`, o que se vê por dentro sem baixar), os arquivos que têm outros dentro (`Box`, `Crate`, `Older`, `Zips`), os cartuchos e as caixas (`Cart`, `Painter`, que descobre a tela de abertura de cada jogo), as capas verdadeiras (`Covers`, que diz qual é a de cada arquivo, `Faces`, que as busca e guarda, `Dresser`, onde ele troca), a tela do jogo (`Stage`, num processo só dela), os botões (`Pad`, `Layout`, `Skin`, `Workbench`), com o que se anda (`Walk`, a escolha; `Ways`, como ela aparece), os que flutuam (`Glass`, `Signs`, com os desenhos de `assets/sinais`, `Grip`), o controle que ele monta (`Dress`, o que ele escolheu para cada botão; `Meaning`, o nome de cada desenho; `Catalog`, a folha em que se escolhe; `Sticker` e `Scissors`, um desenho dele recortado) e o que cada um faz naquele jogo (`Plan`, que confere tudo o que veio de fora; `Sage`, o pedido que vai para a IA; `Maker`, as telas), o que se sente ao apertar (`Feel`, `Touch`), os combos (`Combo`, `Mixer`), o controle por deslize (`Slide`, o que ele escolheu e onde fica guardado; `Swipe`, o que cada dedo está fazendo, sem nada de Android; `Guide`, as setas e as letras em volta do botão; `Tuner`, a página de escolher e experimentar), os controles de verdade (`Keys`, `Teacher`) e o menu (`Menu`) |
| `play` | A parte em C da tela do jogo: abre um motor (`host.c`, pela interface livre libretro), aperta os combos quadro a quadro (`combo.c`), leva a imagem à tela pelo chip gráfico, ou sem ele (`view.c`), acerta o som (`mix.c`, `out.c`) e o passo (`pace.c`), guarda os últimos momentos (`rewind.c`) e anota onde um motor caiu (`fall.c`) |
| `motores` | Os motores dos videogames, que são de outros projetos: `lista.txt` diz de onde vem cada um e a versão exata, e `monta.sh` traz e monta |
| `assets/retro` | As fotos dos videogames e dos controles, de Evan-Amos (domínio público), recortadas e arrumadas para a tela do Tab 3; e a TV e a mesa, desenhadas para o CLOUDE OS. `cenas.txt` diz onde está cada botão: é o mesmo arquivo que o app e os ensaios leem |
| `pack` | O que abre `.7z`, `.rar` e `.zip`, de qualquer tamanho e também de longe (`pack.c`), com a parte que lê da libarchive (BSD) e da liblzma, da XZ Utils (0BSD). O que mudou nelas está marcado com `CLOUDE OS` |
| `plate` | O que abre as páginas das HQs: a parte que lê da libjpeg-turbo (BSD e IJG, com a leitura rápida dos processadores ARM), e `plate.c`, que guarda a página inteira em pouca memória, de qualquer tipo de JPEG e com a cor certa, e dá os pedaços que a tela pede, do tamanho que ela pede |
| `assets/jogos`, `assets/licencas` | Os cinco jogos livres, com as capas e o controle de cada um (`controles.json`), e a licença de cada um e de cada motor |
| `assets/sinais` | As 105 ilustrações dos botões, feitas para o CLOUDE OS: umas com o gerador de imagens da ElevenLabs, outras desenhadas por código, no mesmo estilo. Nenhuma vem de um jogo |
| `assets/livros`, `letras` | As letras dos livros (Literata, EB Garamond, Bitter Pro, Atkinson Hyperlegible e OpenDyslexic, todas OFL), só com o que os nossos idiomas usam e com nomes próprios, e onde cada palavra pode ser dividida (hyph-utf8); e os dois programas que fazem isso |
| `assets/livros/palavras.dic`, `letras/dicionario` | O Dicionário Aberto, de Cândido de Figueiredo (1913), CC BY-SA 2.5 PT, na grafia de hoje, e os programas que o fazem. O arquivo fica sob a mesma licença |
| `assets/capas`, `capas` | A lista de que capa é a de cada jogo, só com nomes e números, e o programa que a faz a partir da libretro-thumbnails e da libretro-database (CC BY-SA 4.0; a lista tem a mesma licença); e o que desenha os rótulos dos jogos livres sem tela de abertura |
| `native` | O motor em C que os dois usam: traço, mistura das camadas, filtros, o filme (H.264 e GIF próprios), os sons da leitura em voz alta e a conta longa que transforma a senha do MEGA em chave. Vai em duas versões, com e sem NEON |

```bash
export ANDROID_HOME=...          # plataforma 34, build-tools 34.0.0 e NDK 25.2.9519653
bash motores/monta.sh            # os motores dos videogames, uma vez; pede binutils-arm-linux-gnueabi
bash build.sh                    # out/CloudPanels_Duo_Lite_teste.apk, com chave descartável
bash tests/pc.sh                 # ensaios sem Android
```

Cada envio ao GitHub monta o app, roda os ensaios, usa o app inteiro em dois Androids 4.4.2 simulados com a memória do Tab 3 (`ci/roteiro.py` para o sistema e a leitura, `ci/partes.py` para desenhar e escrever, começando por instalar por cima da versão anterior em uso) e deixa as telas no ramo `resultados-…`. O ramo `vistas` é o caminho curto: só fotografa as telas, ou só ensaia uma parte (`[desenho]`, `[escrita]`, `[tudo]`, `[conta]`, `[teclado]`, `[retro]`, `[jogos]`, `[caixas]`, `[nuvem]`, `[ia]`, `[leitor]` ou `[atualizar]` na mensagem do envio; `[macaco]` toca ao acaso em cada parte para ver se algo cai). O ramo `motores` monta só os motores dos videogames e roda cada um, com jogos livres, em Androids 4.4 de processador x86 e ARM. O ramo `braco` abre o instalador do tablet, com o código ARM dele, em Androids que rodam ARM. No `main`, publica o instalador, assinado com a chave que sai do segredo `DUO_KEY_PASS`. Os servidores dos ensaios são de mentira (`tests/e2e`): nenhuma pasta, conta, chave ou HQ de verdade é usada.

## Regras

- Nada é escrito no MEGA: o app não tem nenhuma ordem que mude, mova ou apague algo lá. Do iPad, só as posições de leitura mudam, e só com permissão.
- Título, pasta, link e senha não aparecem na tela de manutenção nem são enviados a ninguém. A senha da sincronização e a do MEGA não são guardadas.
- Mínimo: Android 4.4. O formato dos desenhos (`CPS/1`) e o do backup não mudam.
