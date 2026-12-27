# Verificação da versão 0.2.0

Testes de desenvolvimento em emulador ARM com Android 4.4.2, API 19, resolução 600 × 1024. O APK de distribuição foi instalado e abriu o menu, a área de leitura e a tela da câmera. Assinaturas v1, v2 e v3 verificadas. Versão mínima conferida com apksigner.

Em uma compilação separada de ensaio, o app aceitou um link artificial, recuperou o acesso salvo depois de reiniciar e abriu dados de teste por HTTPS com TLS 1.3. O servidor local simulou respostas de pasta e trechos de arquivo. A leitura do CBZ voltou à página 2. O CBR de teste com imagens armazenadas em RAR 4 abriu a primeira página. A cópia de teste foi removida. Também foram conferidos o menu de desenho e a escolha do Duo entre as telas de início do Android.

O gerador HTML foi validado localmente com Chromium. Foram verificados seis links válidos, dez entradas inválidas, cinco tamanhos de tela, a limpeza da página e a exportação do TXT. O teste de QR usa a imagem produzida pelo gerador, sem a lente física do aparelho.

O emulador não alcançou a API externa do MEGA nesta rede. O ambiente de teste não inclui a biblioteca do usuário. Bluetooth, leitura pela câmera física, transferência real, desempenho do Samsung e possíveis diferenças dos arquivos precisam de confirmação no aparelho. O servidor de teste e os certificados de teste não integram o produto. A compilação registrou avisos sobre adaptadores de plataforma do Conscrypt e informações de depuração do ZXing.

## Testes automatizados no Android

```
PASS 1 CBZ index
PASS 2 natural sort
PASS 3 accent folding
PASS 4 archive filtering
PASS 5 cloud format allowlist
PASS 6 library format allowlist
PASS 7 invalid domain refused
PASS 8 compressed.cbz page 1
PASS 9 compressed.cbz page 2
PASS 10 compressed.cbz page 3
PASS 11 test.cbt page 1
PASS 12 test.cbt page 2
PASS 13 test.cbt page 3
PASS 14 four panels
PASS 15 manga order
PASS 16 MEGAjs partial range at a non-block offset
PASS 17 MEGAjs page 1
PASS 18 MEGAjs page 2
PASS 19 MEGAjs page 3
PASS 20 invalid ZIP rejected
PASS 21 TXT with BOM
PASS 22 classic folder
PASS 23 file link
PASS 24 invalid folder key length
PASS 25 QR from HTML phone generator
RarStore PASS 20
OK 25
```
