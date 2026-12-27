# CLOUDE OS

App para o Galaxy Tab 3 7.0 (SM-T211, Android 4.4.2, ARMv7, 1 GB de memória, tela de 600 × 1024). O tablet liga nele e tem duas portas: **ler** (HQs do MEGA, do tablet ou do cartão, com a cara e os recursos do CloudPanels) e **desenhar** (camadas, sem internet).

Ele não troca o Android: é um app que ocupa a tela inteira e pode ser a tela inicial. Não mexe no sistema, e dá para voltar ao início da Samsung nos Ajustes.

O pacote continua `os.cloudpanels.duo.lite`, para atualizar por cima do Duo Lite sem perder nada. Não altera o CloudPanels do iPad: só usa a mesma conta de sincronização, e só depois que o dono entra.

<p><img src="telas/01-Inicio.png" width="195"> <img src="telas/02-Tutorial.png" width="195"> <img src="telas/03-Biblioteca.png" width="195"> <img src="telas/04-Estante.png" width="195"></p>
<p><img src="telas/05-Leitor.png" width="195"> <img src="telas/06-Balao.png" width="195"> <img src="telas/07-Colecoes.png" width="195"> <img src="telas/08-Desenhar.png" width="195"></p>

*Telas do Android 4.4 simulado, com HQs de teste.*

## Instalar

1. No celular, baixe `CloudPanels_Duo_Lite_Bluetooth.zip` em [Releases](../../releases/latest).
2. Mande para o tablet: segure o arquivo, **Compartilhar → Bluetooth**, escolha o tablet e aceite nele.
3. No tablet, em **Meus Arquivos → Bluetooth**, abra o ZIP, toque no APK e em **Instalar**. Se o Android pedir, permita fontes desconhecidas.

As versões seguintes o próprio app busca: **Ajustes → Atualizar o CLOUDE OS**.

## Usar

- **Início**: tocar na HQ ou no desenho continua de onde parou. **Biblioteca** e **Galeria** mostram o resto. Embaixo ficam Wi-Fi, brilho, som e Ajustes; a tecla Menu abre o painel rápido.
- **Pasta do MEGA**: no celular, copie o link da pasta e abra `CloudPanels_QR.html` (vem junto na release, funciona sem internet). Ele mostra um QR Code para a câmera do tablet: segure a uns 30 cm, porque a câmera do Tab 3 não tem foco. Também dá para colar o link ou receber um `MEGA.txt` por Bluetooth. Senha do MEGA não é usada. Quem tem o link completo pode abrir a pasta: guarde em particular.
- **Ler**: toque nos lados ou deslize para virar; no meio aparecem os controles; um toque num balão o traz para perto; dois toques ou dois dedos aproximam. Volume também vira página.
- **Sem internet**: salve uma HQ ou uma pasta no cartão, ou ligue a **Leitura offline automática**.
- **Ler junto com o iPad**: entre com o e-mail e a senha da sincronização do CloudPanels. Você escolhe se o que lê aqui também vai para o iPad.
- **Assistente**: usa a API da Anthropic com a chave do dono. A chave entra por QR ou digitada, fica trancada no cofre do Android e só vai para a própria Anthropic.
- **Se algo der errado**: **Ajustes → Manutenção**. Lá estão as medidas, o teste das conexões e, se o app fechou sozinho, o ponto do código onde parou (nunca títulos, pastas ou links).

## O que abre

CBZ, ZIP, CBR, RAR, CBT, TAR, PDF, JPG, PNG e WebP. CBR e CBZ do MEGA abrem página por página, de qualquer tamanho: RAR 4 e 5, sem compressão ou comprimidos. Não abrem: RAR sólido, com senha ou dividido em partes, e CB7. PDF precisa ser baixado inteiro antes.

## Como é feito

Java 8, sem Gradle nem bibliotecas de interface. `build.sh` usa aapt2, javac (JDK 17), d8 e apksigner.

| Onde | O quê |
|---|---|
| `src/.../cloude` | O sistema: tela inicial (`Desk`), painel rápido e Wi-Fi (`Quick`, `Radio`), luz (`Light`), peças de tela (`Kit`, `Ink`), tutorial (`Tour`, `Films`) |
| `src/.../reader/Hall`, `Library`, `Facts` | A biblioteca: pastas do MEGA e do tablet juntas, filtros, coleções e estantes |
| `src/.../reader/Pages`, `Reader` | Páginas prontas antes de virar, numa linha de trabalho própria |
| `src/.../reader/Speech`, `Balloon`, `Panels` | Balões e quadros achados no próprio tablet |
| `src/.../reader/Oracle`, `Muse`, `Voice` | O assistente, com a chave do dono |
| `src/.../reader/Rar`, `Unrar`, `ArchiveIndex` | CBR e CBZ lidos por trechos, no arquivo ou na rede |
| `src/.../reader/Cloud`, `Hashcash` | Pasta compartilhada do MEGA e a verificação que ele às vezes pede |
| `src/.../reader/Sync`, `Together` | A lista de leitura dividida com o iPad |
| `src/.../reader/Saver` | HQs salvas no cartão |
| `src/.../reader/Shelves`, `Stash`, `Vault` | O que fica guardado no tablet, e a chave de tudo no AndroidKeyStore |
| `src/.../studio` | Galeria e desenho |

```bash
export ANDROID_HOME=...          # plataforma 34 e build-tools 34.0.0
bash build.sh                    # out/CloudPanels_Duo_Lite_teste.apk, com chave descartável
bash tests/pc.sh                 # ensaios sem Android
```

Cada envio ao GitHub monta o app, roda os ensaios, usa o app inteiro num Android 4.4.2 simulado com a memória do Tab 3 (`ci/roteiro.py`) e deixa as telas no ramo `resultados-…`. O ramo `vistas` é o caminho curto: só fotografa as telas. No `main`, publica o instalador, assinado com a chave que sai do segredo `DUO_KEY_PASS`. Os servidores dos ensaios são de mentira (`tests/e2e`): nenhuma pasta, conta, chave ou HQ de verdade é usada.

## Regras

- Nada é escrito no MEGA. Do iPad, só as posições de leitura mudam, e só com permissão.
- Título, pasta, link e senha não aparecem na tela de manutenção nem são enviados a ninguém. A senha da conta não é guardada.
- Mínimo: Android 4.4. O formato dos desenhos (`CPS/1`) e o do backup não mudam.
