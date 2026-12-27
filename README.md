# CloudPanels Duo 0.3.0

Aplicativo independente para o Galaxy Tab 3 SM-T211, Android 4.4.2, ARMv7. A página inicial oferece **Ler** e **Desenhar**. O Android continua instalado e o TWRP fica intacto. O identificador é `os.cloudpanels.duo`. A versão 0.3.0 atualiza o Duo 0.2.0 no lugar, com a mesma assinatura. O CloudPanels original, o CloudPanels OS e o Studio avulso continuam separados. Se já usa o Duo, escolha Atualizar sem desinstalar.

## Duas opções no dia a dia

- **Toque em Ler** para retomar a última revista em andamento. Ela precisa continuar disponível na estante e o acesso à pasta online precisa estar salvo. Sem leitura em andamento, o Duo abre a área do MEGA.
- **Segure Ler** para ir direto à biblioteca do MEGA e escolher outra revista. Para os arquivos locais, toque em **No tablet**.
- **Toque em Desenhar** para continuar o último projeto salvo. Sem um projeto recente, abre a galeria. **Segure Desenhar** para abrir a galeria e criar um novo projeto.
- O botão físico central volta para a tela com as duas opções quando o Duo é o início padrão. Na tela inicial, **segure o logotipo CloudPanels** ou use o botão físico Menu para ver os ajustes. O volume pode virar páginas. Volume menos avança e volume mais volta. Esse recurso pode ser desligado nos ajustes.
- Para desfazer, segure o logotipo e selecione **Restaurar início do Android**. Os dados continuam no Duo. Em **Manutenção** ainda é possível acessar os ajustes do aparelho. A tela de bloqueio, a inicialização do Samsung, as notificações e os atalhos físicos do Android continuam existindo. Não há bloqueio total de outros aplicativos.


## Instalar sem retirar o cartão

1. No celular, procure o arquivo CloudPanels_Duo_0.3.0_Bluetooth.zip em Downloads. Ligue o Bluetooth nos dois aparelhos e deixe as configurações de Bluetooth do tablet abertas. Se necessário, marque o tablet como visível. Faça o pareamento conferindo o código nos dois aparelhos.
2. No celular, selecione o ZIP e toque em **Compartilhar → Bluetooth**. Escolha o tablet. Aceite o arquivo no Samsung.
3. No tablet, procure o ZIP em **Meus Arquivos → Bluetooth** ou nos arquivos recebidos. Extraia o conteúdo e toque no APK. Se o gerenciador não extrair ZIP, tente transferir o APK separado pelo Bluetooth se os aparelhos permitirem. Você também pode usar uma transferência de arquivos na rede local.
4. Confira o nome **CloudPanels Duo**. Se o Android pedir autorização para instalar de fora da Play Store, permita só essa instalação e restaure o ajuste anterior. Abra o app antes de configurá-lo como início. Não use o TWRP para o ZIP.
5. Na primeira abertura, toque em **Usar como tela inicial → CloudPanels Duo → Sempre**. Também há a opção de experimentar primeiro. Se a lista de telas não aparecer, pressione o botão físico central ou veja **Configurações → Aplicativos padrão → Início**. Para repetir essa escolha, segure o logotipo no topo do Duo.
6. Segure **Ler** e toque em **Testar conexão com o MEGA** se ainda não tiver uma pasta salva. Esse teste faz uma solicitação HTTPS ao serviço sem enviar link ou senha. Se falhar, verifique o Wi-Fi, o dia, o ano e a hora do tablet. Se continuar falhando, anote só a mensagem.

## Conectar uma pasta uma vez

- No MEGA do celular, escolha **uma pasta pequena de teste**, de preferência com uma edição CBZ e outra CBR. No menu da pasta, obtenha o link de compartilhamento completo, com a chave depois do sinal #. Use o link original da própria pasta. Links protegidos por senha e endereços de navegação com subcaminhos não são aceitos. O Duo não entra na conta com e-mail e senha.
- Abra **CloudPanels_QR.html** localmente em um navegador do celular que execute JavaScript. Cole o link e toque em **Gerar QR Code**. Você pode fazer isso em modo avião depois de copiar o link. Use apenas o gerador local e mantenha o código fora de fotos e mensagens. Quem tiver o link completo ou o código poderá acessar o que a pasta compartilhar, inclusive as subpastas.
- No Samsung, toque em **Ler → Ler QR Code do celular**. Com a câmera traseira, enquadre todo o quadrado branco. Comece a uns 25 cm de distância. Se preciso, aumente o brilho do celular e ajuste a distância.
- Confira a lista e toque em **Salvar acesso neste tablet → Concluir**. Volte ao início e toque em **Ler** para confirmar a reabertura. Limpe o código no celular e apague o link da área de transferência. Para a leitura seguinte basta o tablet com internet. A senha da sua conta não é usada.
- Se a câmera não focar, use a opção de baixar **MEGA.txt** no gerador do celular. Envie o arquivo por Bluetooth. No tablet use **Ler → Importar link de um TXT → Procurar MEGA.txt → Abrir no tablet**. Se houver várias cópias, prefira **Escolher arquivo**. Depois de salvar e conferir, apague as cópias do TXT nos dois aparelhos.
- Se o Android não conseguir proteger o link, o Duo avisa e mantém o acesso somente nessa sessão. Não desative verificações de segurança para contornar uma falha.

## Usar

- **Segurar Ler** reabre a pasta escolhida e consulta o MEGA para listar as edições. Use **••• → Atualizar a pasta** para verificar novidades. A busca inclui subpastas. **Continuar** recupera a última leitura em andamento. Ao terminar uma HQ, o leitor procura a seguinte na mesma pasta.
- Para trocar de biblioteca, use **••• → Pastas e links salvos**. O menu ao lado de cada acesso permite renomear, mudar a abertura automática ou esquecer o acesso. Esquecer no Duo não revoga a autorização do link no MEGA. Revogue o link no próprio MEGA caso fique exposto.
- Pressione uma edição por um instante para favoritar ou salvar uma cópia local. Para ler sem internet use **No tablet**. O exemplo **Lumen** permite testar a leitura antes de configurar a nuvem.
- Dentro de uma HQ, toque nas laterais para mudar de página e no centro para abrir as ferramentas. As posições e os favoritos ficam no aparelho. O Duo não altera, renomeia nem exclui os arquivos do MEGA.
- **Segurar Desenhar** abre a galeria. **Brisa → Testar** cria uma cópia de exemplo com camadas. Para trazer os desenhos do Studio antigo, use **Exportar projeto com camadas** nele e **segure Desenhar → Importar** no Duo. Selecione o arquivo .cpstudio. A transferência dos projetos não é automática.

## Limites da versão

- Para uma coleção grande, salve as pastas principais separadamente. Uma consulta aceita até 6.500 itens e 4 MiB de resposta. Há até 18 acessos salvos e um automático. Evite colocar outros documentos na pasta compartilhada.
- CBZ e ZIP com páginas JPG, PNG ou WebP compatíveis são lidos por trechos. Uma página individual pode ter até 12 MiB. ZIP com senha, ZIP64 e arquivos divididos não são suportados. O serviço pode impor cotas, mudar a API ou rejeitar um link.
- CBR usa uma cópia temporária de uma edição na memória interna, com limite de 300 MiB. Há suporte para RAR 4 não sólido e RAR 5 sem compressão. RAR 5 comprimido, volumes divididos, formatos sólidos ou com senha podem exigir conversão para CBZ fora do Duo. Trocar apenas a extensão não converte. PDF remoto usa cópia temporária de até 128 MiB.
- O app usa câmera para ler o QR, armazenamento para leitura, importação e exportação e internet para o MEGA. O QR é processado no aparelho. A chave do link fica no fragmento local, fora das URLs das solicitações ao MEGA. A proteção do link salvo usa AndroidKeyStore. Não confunda essa proteção com bloqueio de acesso à tela. Quem puder usar o tablet desbloqueado poderá abrir a pasta.
- Este projeto independente não é um produto oficial do MEGA. Use apenas arquivos seus ou de origem confiável. A conexão real com o serviço e o desempenho do hardware físico devem ser confirmados no aparelho.

## Compilar em Linux

As ferramentas abaixo são para desenvolvedores. O instalador pronto dispensa computador.

Use JDK 17 com javac ou ECJ, Android SDK Platform 34, Build Tools 34.0.0, bash, zip e unzip. O diretório lib inclui as dependências usadas na geração do APK. As licenças ficam em assets/licenses. O APK contém as bibliotecas nativas para armeabi-v7a. A chave de assinatura privada não acompanha o projeto. Use uma chave própria em uma instalação de teste separada. Uma assinatura diferente impede atualizar a instalação fornecida.

```bash
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
export BUILD_TOOLS="$ANDROID_SDK_ROOT/build-tools/34.0.0"
export ANDROID_JAR="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
export SIGNING_DIR="$HOME/.cloudpanels-test"
mkdir -p "$SIGNING_DIR"
chmod 700 "$SIGNING_DIR"
umask 077
openssl rand -hex 24 > "$SIGNING_DIR/pass"
keytool -genkeypair -storetype PKCS12 -keystore "$SIGNING_DIR/pilot.p12" -storepass:file "$SIGNING_DIR/pass" -alias duo -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=CloudPanels Local"
bash build.sh
```

O resultado fica em out/CloudPanels_Duo_0.3.0.apk. Para repetir os testes, use um emulador Android descartável com ADB, Node.js 22+ e MEGAjs de teste. Os dados de teste são sintéticos. Nunca use uma pasta real para as verificações automáticas.

```bash
npm install --prefix tests --ignore-scripts megajs@1.3.10
bash tests/run.sh emulator-5554
```

