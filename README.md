# CloudPanels Duo Lite

App para o Galaxy Tab 3 7.0 (SM-T211, Android 4.4.2, ARMv7, 1 GB de memória, tela de 600 × 1024). O tablet vira duas portas: **Ler** (HQs do MEGA ou do próprio tablet) e **Desenhar** (camadas, sem internet).

O pacote é `os.cloudpanels.duo.lite`. Ele fica ao lado do Duo 0.3.0 (`os.cloudpanels.duo`), sem substituir nem apagar nada. Não altera o CloudPanels do iPad: só usa a mesma conta de sincronização dele, e só depois que o dono entra.

<p><img src="telas/01-Inicio.png" width="195"> <img src="telas/02-Tutorial.png" width="195"> <img src="telas/06-Continuar-de-onde-parou.png" width="195"> <img src="telas/05-Leitor.png" width="195"></p>
<p><img src="telas/04-Pasta-do-MEGA.png" width="195"> <img src="telas/07-Colecoes-do-iPad.png" width="195"> <img src="telas/09-Salvas-no-cartao.png" width="195"> <img src="telas/10-Desenhar.png" width="195"></p>

*Telas do Android 4.4 simulado, com HQs de teste.*

## Instalar

1. No celular, baixe `CloudPanels_Duo_Lite_Bluetooth.zip` em [Releases](../../releases/latest).
2. Mande para o tablet: segure o arquivo, **Compartilhar → Bluetooth**, escolha o tablet e aceite nele.
3. No tablet, em **Meus Arquivos → Bluetooth**, abra o ZIP, toque no APK e em **Instalar**. Se o Android pedir, permita fontes desconhecidas.

As versões seguintes o próprio app busca: segure o logotipo no alto da tela e toque em **Procurar versão nova do Duo Lite**.

## Usar

- **Tocar** em Ler ou Desenhar continua de onde parou. **Segurar** abre a biblioteca ou a galeria. Segurar o logotipo abre os ajustes, onde também está o tutorial.
- **Pasta do MEGA**: no celular, copie o link da pasta e abra `CloudPanels_QR.html` (vem junto na release, funciona sem internet). Ele mostra um QR Code para a câmera do tablet: segure a uns 30 cm, porque a câmera do Tab 3 não tem foco. Também dá para colar o link ou receber um `MEGA.txt` por Bluetooth. Senha do MEGA não é usada. Quem tem o link completo pode abrir a pasta: guarde em particular.
- **Ler**: toque nos lados ou deslize para virar; no meio aparecem os controles; dois toques ou dois dedos aproximam. Volume também vira página.
- **Salvar no tablet**: segure uma HQ, ou uma pasta inteira, na biblioteca do MEGA. As cópias vão para o cartão de memória e abrem sem internet, na mesma página da HQ do MEGA.
- **Ler junto com o iPad**: entre com o e-mail e a senha da sincronização do CloudPanels. Você escolhe se o que lê aqui também vai para o iPad. Antes da primeira gravação, a lista que estava na conta é guardada no tablet.
- **Trazer do Duo 0.3.0**: nele, exporte o backup de leitura (Ajustes da biblioteca) e os desenhos (`.cpstudio`); no Duo Lite, importe. Os formatos são os mesmos.

- **Se algo der errado**: segure o logotipo e abra **Manutenção**. Lá estão as medidas, o teste das conexões e, se o app fechou sozinho, o ponto do código onde parou (nunca títulos, pastas ou links).

## O que abre

CBZ, ZIP, CBR, RAR, CBT, TAR, PDF, JPG, PNG e WebP. CBR e CBZ do MEGA abrem página por página, de qualquer tamanho: RAR 4 e 5, sem compressão ou comprimidos. Não abrem: RAR sólido, com senha ou dividido em partes, e CB7. PDF precisa ser baixado inteiro antes.

## Como é feito

Java 8, sem Gradle nem bibliotecas de interface. `build.sh` usa aapt2, javac (JDK 17), d8 e apksigner.

| Onde | O quê |
|---|---|
| `src/.../studio` | Tela inicial, tutorial, galeria e desenho (`Studio`, `Tour`, `Board`, `Sheet`) |
| `src/.../reader/Pages`, `Reader` | Páginas prontas antes de virar, numa linha de trabalho própria |
| `src/.../reader/Rar`, `Unrar`, `ArchiveIndex` | CBR e CBZ lidos por trechos, no arquivo ou na rede |
| `src/.../reader/Cloud`, `Hashcash` | Pasta compartilhada do MEGA e a verificação que ele às vezes pede |
| `src/.../reader/Sync`, `Together` | A lista de leitura dividida com o iPad |
| `src/.../reader/Saver` | HQs salvas no cartão |
| `src/.../reader/Shelves`, `Stash`, `Vault` | O que fica guardado no tablet, e a chave de tudo no AndroidKeyStore |

```bash
export ANDROID_HOME=...          # plataforma 34 e build-tools 34.0.0
bash build.sh                    # out/CloudPanels_Duo_Lite_teste.apk, com chave descartável
bash tests/pc.sh                 # ensaios sem Android
```

Cada envio ao GitHub monta o app, roda os ensaios, usa o app inteiro num Android 4.4.2 simulado com a memória do Tab 3 (`ci/roteiro.py`) e deixa as telas no ramo `resultados-…`. No `main`, publica o instalador, assinado com a chave que sai do segredo `DUO_KEY_PASS`. Os servidores dos ensaios são de mentira (`tests/e2e`): nenhuma pasta, conta ou HQ de verdade é usada.

## Regras

- Nada é escrito no MEGA. Do iPad, só as posições de leitura mudam, e só com permissão.
- Título, pasta, link e senha não aparecem na tela de manutenção nem são enviados a ninguém. A senha da conta não é guardada.
- Mínimo: Android 4.4. O formato dos desenhos (`CPS/1`) e o do backup não mudam.
