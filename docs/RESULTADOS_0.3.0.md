# Teste do Duo 0.3.0

O emulador ARM do Android 4.4.2 com tela de 600 × 1024 recebeu o APK 0.3.0 por cima da versão 0.2.0. O nome do pacote e o certificado de assinatura foram mantidos. As assinaturas v1, v2 e v3 foram verificadas.

- Configuração inicial, seleção do Duo como início padrão e retorno pelo botão Início.
- Criação de uma página de HQ com quatro quadros, registro de um traço e salvamento.
- Abertura da amostra Lumen e avanço para a página 2 com o botão de volume.
- Retorno ao início e reabertura da página 2 pelo botão Ler.
- Reinício do emulador com os dados preservados. O Android iniciou o Duo e o menu físico abriu os ajustes. O progresso da revista e o projeto continuaram na tela ao fechar os ajustes.
- Reabertura pelo botão Desenhar, com o traço anterior intacto.

A tela inicial é reversível e funciona sobre o Android. A configuração não bloqueia o acesso às demais funções do sistema. Acesse https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode para ver os requisitos da modalidade de quiosque do Android.

A biblioteca particular e a conexão com o MEGA real não foram testadas. O histórico de integração por HTTPS local está em ANTERIOR_0.2.0.md. A retomada de uma HQ remota, a câmera física e a transferência por Bluetooth precisam de validação no aparelho. As capturas da pasta e da primeira configuração do MEGA ilustram os testes da versão 0.2.0.

## Testes automáticos

- PASS 1 CBZ index
- PASS 2 natural sort
- PASS 3 accent folding
- PASS 4 archive filtering
- PASS 5 cloud format allowlist
- PASS 6 library format allowlist
- PASS 7 invalid domain refused
- PASS 8 compressed.cbz page 1
- PASS 9 compressed.cbz page 2
- PASS 10 compressed.cbz page 3
- PASS 11 test.cbt page 1
- PASS 12 test.cbt page 2
- PASS 13 test.cbt page 3
- PASS 14 four panels
- PASS 15 manga order
- PASS 16 MEGAjs partial range at a non-block offset
- PASS 17 MEGAjs page 1
- PASS 18 MEGAjs page 2
- PASS 19 MEGAjs page 3
- PASS 20 invalid ZIP rejected
- PASS 21 TXT with BOM
- PASS 22 classic folder
- PASS 23 file link
- PASS 24 invalid folder key length
- PASS 25 QR from HTML phone generator
- RarStore PASS 20
- OK 25
