#!/usr/bin/env python3
"""A tela de bloqueio: a imagem, o código, o padrão, quem esqueceu, e tudo o que não pode passar por ela."""
import mao
from PIL import Image
from mao import *
from escrita import relogio

CODIGO, PADRAO = '2580', [0, 1, 4, 6, 7, 5]
reserva, jeito, teclas = [''], ['nada'], {}


def acesa():
    return 'Awake' in sh('dumpsys power | grep mWakefulness=')


def tranca(depois=2.2):
    """Apaga a tela e acende, como com o botão de ligar."""
    sh('am broadcast -a duo.vigia')
    tecla(26, 1.6)
    assert not acesa(), 'a tela não apagou'
    tecla(26, depois)
    assert acesa(), 'a tela não acendeu'


def trancado(s=12):
    espera('Deslize para abrir', s, exato=True)
    t = textos()
    for x in ('Desenhar', 'Biblioteca', 'Camadas', 'Agenda', 'Galeria', 'Ajustes'):
        assert x not in t, f'{x} aparece com o tablet trancado: {t[:20]}'


def desliza():
    sh('input swipe 300 760 300 330 220')
    time.sleep(.9)


def digita(s):
    p = {}
    for e in tela().iter('node'):
        t = e.get('text') or ''
        if re.fullmatch(r'\d', t):
            x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
            p[t] = ((x1 + x2) // 2, (y1 + y2) // 2)
    assert len(p) == 10, p
    teclas.update(p)
    for c in s:
        sh(f'input tap {p[c][0]} {p[c][1]}')
        time.sleep(.12)
    time.sleep(1.1)


def liga(ordem, solta=True, topo=False):
    """Liga os pontos do padrão, com o dedo sempre na tela."""
    p = espera('Padrão', exato=True)
    x1, y1, x2, y2 = p[2:6]
    P = [(x1 + (x2 - x1) * (i % 3 * 2 + 1) / 6, y1 + (y2 - y1) * (i // 3 * 2 + 1) / 6) for i in ordem]
    passos, t = [(0, 'D', 0, [(0, round(P[0][0], 1), round(P[0][1], 1), 14)])], 0
    for a, b in zip(P, P[1:]):
        for k in range(1, 7):
            t += 16
            passos.append((t, 'M', 0, [(0, round(a[0] + (b[0] - a[0]) * k / 6, 1), round(a[1] + (b[1] - a[1]) * k / 6, 1), 14)]))
    fim = (0, 'U', 0, [(0, round(P[-1][0], 1), round(P[-1][1], 1), 14)])
    if solta:
        passos.append((t + 20,) + fim[1:])
    dedos(*passos, topo=topo)
    time.sleep(.5)
    return lambda: dedos(fim, topo=topo)


def abre_com_codigo():
    desliza()
    espera('Digite o seu código', exato=True)
    digita(CODIGO)
    assert not acha('Digite o seu código'), textos()[:12]


def entra():
    """Passa pela tranca, do jeito que ela estiver."""
    if not acha('Deslize para abrir', exato=True):
        return
    desliza()
    if jeito[0] == 'codigo':
        digita(CODIGO)
    elif jeito[0] == 'padrao':
        liga(PADRAO)
    time.sleep(.8)


def comeco():
    """No início do CLOUDE OS, aberto, com o que veio antes esquecido."""
    if not acesa():
        tecla(26, 2)
    gira(0)
    fecha()
    abre()
    entra()
    espera('Desenhar', exato=True)


def bloqueio():
    """A folha da tela de bloqueio, nos Ajustes."""
    comeco()
    toca('Ajustes', exato=True)
    espera('Tela e som')
    toca_rolando('Imagem, código ou padrão', depois=1.2)


def passos(passo):
    @passo('tranca: nos Ajustes, a imagem, e um código com a reserva para fotografar', 'tranca')
    def _():
        bloqueio()
        espera('Como abrir')
        time.sleep(.8)
        foto('tranca-ajustes-desligada')
        toca('Código', exato=True, depois=1)
        espera('Crie um código')
        digita('258')
        assert not [e for e in tela().iter('node') if e.get('text') == 'Continuar' and e.get('enabled') == 'true'], 'três números bastaram'
        digita('0')
        foto('tranca-crie-um-codigo')
        toca('Continuar', exato=True, depois=.8)
        espera('Digite de novo')
        digita('2581')
        espera('Não ficou igual')
        foto('tranca-nao-ficou-igual')
        digita(CODIGO)
        toca('Continuar', exato=True, depois=.8)
        digita(CODIGO)
        espera('Fotografe este código')
        time.sleep(.5)
        foto('tranca-reserva')
        reserva[0] = [x for x in textos() if x.startswith('Código de reserva ')][0].split()[-1]
        assert re.fullmatch(r'\d{8}', reserva[0]), reserva
        toca('Já tirei a foto', exato=True, depois=1.5)
        jeito[0] = 'codigo'
        espera('Só entra quem sabe o código de 4 números')
        foto('tranca-ajustes-codigo')
        tecla(4)
        espera('Com código de números')
        foto('ajustes-com-tranca')

    @passo('tranca: a tela apaga e acende, a imagem aparece, e só o código certo abre', 'tranca')
    def _():
        fecha()
        abre()
        trancado()  # Quem abre o app de novo também precisa do código.
        abre_com_codigo()
        espera('Desenhar', exato=True)
        tranca()
        foto('tranca-guardiao')
        trancado()
        ponto(300, 520, 1)  # Um toque basta para pedir o código.
        espera('Digite o seu código', exato=True)
        time.sleep(.4)
        foto('tranca-codigo')
        digita('1111')
        espera('Código errado')
        foto('tranca-codigo-errado')
        time.sleep(1)
        digita(CODIGO)
        espera('Desenhar', exato=True)
        time.sleep(.6)
        foto('tranca-abriu')

    @passo('tranca: como sistema do tablet, por cima dos ajustes do Android, e ao ligar', 'tranca')
    def _():
        comeco()
        toca('Ajustes', exato=True)
        toca_rolando('Usar como sistema do tablet')
        toca('Continuar', exato=True, depois=1.5)
        toca('CLOUDE OS', exato=True)
        if acha('Always'):
            toca('Always', exato=True)
        espera('Desenhar', exato=True)
        sh('am start -a android.settings.SETTINGS')
        time.sleep(2)
        assert PKG not in frente(), frente()
        time.sleep(5)  # Depois do botão de início, o Android segura por uns segundos o que quer aparecer.
        tranca(3.5)
        foto('tranca-sobre-o-android')
        trancado()
        for k in (3, 4):
            tecla(k, 1.5)
            trancado(6)
        entra()
        time.sleep(1.5)
        foto('tranca-de-volta-ao-android')
        volta = frente()
        tecla(3, 1.5)
        espera('Desenhar', exato=True)
        religa()
        time.sleep(4)
        foto('tranca-ao-ligar')
        trancado(40)
        entra()
        espera('Desenhar', exato=True)
        return volta.split('/')[-1].rstrip('}')

    @passo('tranca: início, voltar, menu, a barra do Android e os últimos apps não passam', 'tranca')
    def _():
        comeco()
        tranca()
        trancado()
        for k in (3, 4, 82, 84):
            tecla(k, 1.2)
            trancado(6)
        sh('service call statusbar 1')
        time.sleep(1.8)
        foto('tranca-barra-do-android')
        trancado()
        assert PKG in frente(), frente()
        sh('input keyevent --longpress 3')
        time.sleep(2.5)
        foto('tranca-ultimos-apps')
        trancado()
        assert PKG in frente(), frente()
        abre_com_codigo()
        espera('Desenhar', exato=True)

    @passo('tranca: uma janela aberta espera por baixo e volta', 'tranca')
    def _():
        comeco()
        toca('Brilho', exato=True, depois=1)
        espera('Luz quente')
        tranca()
        trancado()
        assert not acha('Luz quente'), 'a janela ficou por cima da tranca'
        abre_com_codigo()
        espera('Luz quente')
        foto('tranca-janela-de-volta')
        tecla(4)

    @passo('tranca: cinco erros fazem esperar', 'tranca')
    def _():
        comeco()
        tranca()
        desliza()
        for i in range(5):
            digita('9%03d' % i)
            time.sleep(.9)
        # A contagem muda a cada segundo, e o Android só mostra uma tela parada: quem conta é o próprio app.
        ja = lambda: ' | '.join(textos_ja())
        assert 'Muitas tentativas. Espere' in ja(), ja()
        foto('tranca-espere')
        for c in CODIGO:
            sh('input tap %d %d' % teclas[c])
        time.sleep(1.2)
        assert 'Muitas tentativas. Espere' in ja(), 'abriu enquanto devia esperar: ' + ja()
        fim = time.time() + 45 * LENTO
        while 'Muitas tentativas' in ja():
            assert time.time() < fim, 'a espera não acaba: ' + ja()
            time.sleep(1)
        digita(CODIGO)
        espera('Desenhar', exato=True)

    @passo('tranca: no desenho, volta para a mesma folha', 'tranca')
    def _():
        comeco()
        toca('Desenhar', exato=True, depois=2)
        if not acha('Camadas', exato=True):
            toca('Novo', exato=True, depois=1)
            toca('Tablet em pé', depois=2.5)
        if acha('As três ferramentas'):
            tecla(4)
        dispensa()
        espera('Camadas', 30, exato=True)
        dedos((0, 'D', 0, [(0, 180, 430, 14)]), *[(12 * j, 'M', 0, [(0, 180 + 8 * j, 430 + j, 14)]) for j in range(1, 28)], (350, 'U', 0, [(0, 396, 457, 14)]))
        antes = foto('tranca-desenho-antes')
        tranca()
        trancado()
        abre_com_codigo()
        espera('Camadas', exato=True)
        time.sleep(.8)
        depois = foto('tranca-desenho-depois')
        from PIL import Image, ImageChops
        a, b = (Image.open(f).convert('L').crop((60, 200, 540, 800)) for f in (antes, depois))
        d = sum(1 for v in ImageChops.difference(a, b).getdata() if v > 24)
        assert d < 60, f'a folha voltou diferente: {d} pontos'
        toca('Galeria', exato=True, depois=2)
        tecla(4, 1)

    @passo('tranca: um padrão no lugar do código, ligando os pontos', 'tranca')
    def _():
        bloqueio()
        espera('Digite o código de agora')
        digita(CODIGO)
        espera('Como abrir')
        toca('Padrão', exato=True, depois=1)
        espera('Crie um padrão')
        liga([0, 1, 2], topo=True)
        espera('Ficou curto')
        time.sleep(1)
        liga(PADRAO, topo=True)
        espera('Desenhe de novo')
        foto('tranca-crie-um-padrao')
        liga(PADRAO, topo=True)
        espera('Fotografe este código')
        reserva[0] = [x for x in textos() if x.startswith('Código de reserva ')][0].split()[-1]
        toca('Já tirei a foto', exato=True, depois=1.5)
        jeito[0] = 'padrao'
        espera('Só entra quem sabe o desenho')
        foto('tranca-ajustes-padrao')
        toca('Trancar agora, para ver', exato=True, depois=1.2)
        trancado()
        desliza()
        espera('Desenhe o seu padrão', exato=True)
        solta = liga(PADRAO[:4], solta=False)
        foto('tranca-padrao')
        solta()
        espera('Não é esse padrão')
        foto('tranca-padrao-errado')
        time.sleep(1)
        liga(PADRAO)
        time.sleep(1)
        espera('Tela e som')

    @passo('tranca: o código de reserva abre, e o app oferece criar outro', 'tranca')
    def _():
        comeco()
        tranca()
        desliza()
        toca('Esqueci', exato=True, depois=.8)
        foto('tranca-esqueci')
        toca('Usar o código de reserva', exato=True, depois=.8)
        espera('Os 8 números')
        foto('tranca-codigo-de-reserva')
        digita(reserva[0])
        espera('Você entrou', 10)
        foto('tranca-voce-entrou')
        toca('Agora não', exato=True)

    @passo('tranca: o despertador toca por cima, e desligar não abre o tablet', 'tranca')
    def _():
        comeco()
        toca('Escrever', exato=True, depois=1.2)
        if acha('Começar', exato=True):
            toca('Começar', exato=True)
        toca('Agenda', exato=True)
        relogio('102900')
        toca('Marcar', exato=True)
        escreve('acordar')
        toca('Dia inteiro', exato=True)
        toca('Hora 10', exato=True)
        toca('Minuto 30', exato=True)
        toca('Pronto', exato=True)
        toca('30 minutos antes', exato=True)
        toca('Na hora', exato=True)
        toca('Tocar como despertador', exato=True)
        toca('Salvar', exato=True, depois=1)
        sh('am broadcast -a duo.vigia')
        tecla(26, 2)
        relogio('102956')
        time.sleep(8)
        assert acesa(), 'a tela não acendeu'
        espera('Entendi', exato=True)
        foto('tranca-despertador')
        toca('Entendi', exato=True, depois=1.5)
        trancado()
        entra()
        assert acha('Agenda', exato=True), textos()[:12]
        tecla(4, 1)

    @passo('tranca: um minuto de folga', 'tranca')
    def _():
        bloqueio()
        liga(PADRAO, topo=True)
        espera('Como abrir')
        toca_rolando('Assim que a tela apaga', exato=True)
        toca('1 minuto depois', exato=True, depois=1)
        tecla(4, 1)
        tranca()
        espera('Tela e som')
        assert not acha('Deslize para abrir'), 'pediu antes da hora'
        bloqueio()
        liga(PADRAO, topo=True)
        espera('Como abrir')
        toca_rolando('1 minuto depois', exato=True)
        toca('Assim que a tela apaga', exato=True, depois=1)
        tecla(4, 1)

    @passo('tranca: deitado', 'tranca')
    def _():
        comeco()
        gira(1)
        tranca()
        foto('tranca-deitado')
        espera('Deslize para abrir', exato=True)
        sh('input swipe 500 500 500 150 220')
        time.sleep(1)
        espera('Desenhe o seu padrão', exato=True)
        foto('tranca-deitado-padrao')
        toca('Esqueci', exato=True, depois=.8)
        foto('tranca-deitado-esqueci')
        toca('Usar o código de reserva', exato=True, depois=.8)
        foto('tranca-deitado-codigo')
        tecla(4)
        tecla(4)
        gira(0)
        espera('Desenhe o seu padrão', exato=True)
        foto('tranca-em-pe-de-novo')
        liga(PADRAO)
        espera('Desenhar', exato=True)

    @passo('tranca: a outra imagem, com um céu para cada hora', 'tranca')
    def _():
        bloqueio()
        liga(PADRAO, topo=True)
        espera('Como abrir')
        toca('Nas nuvens', depois=1.2)
        foto('tranca-ajustes-nuvens')
        tecla(4, 1)
        # No dia seguinte: hoje, ao passar outra vez pelas 10:30, o despertador do ensaio de antes tocaria de novo.
        d = int(sh('date +%s').strip()) + 86400
        sh(f'date -s {time.strftime("%Y%m%d.%H%M%S", time.gmtime(d))}')
        ceu = {}
        for h, n in (('062000', 'manha'), ('120000', 'dia'), ('174000', 'tarde'), ('213000', 'noite')):
            relogio(h)
            tranca()
            ceu[n] = Image.open(foto(f'nuvens-{n}')).convert('RGB').getpixel((30, 420))
            trancado()
            if n == 'noite':
                desliza()
                espera('Ligue as estrelas', exato=True)
                solta = liga(PADRAO[:5], solta=False)
                foto('nuvens-padrao')
                solta()
                time.sleep(1.2)
                gira(1)
                foto('nuvens-padrao-deitado')
                tecla(4)
                time.sleep(.6)
                foto('nuvens-deitado')
                gira(0)
        iguais = [(x, y) for x in ceu for y in ceu if x < y and sum(abs(a - b) for a, b in zip(ceu[x], ceu[y])) < 45]
        entra()
        relogio('100000')
        assert not iguais, f'o céu não mudou com a hora, com a tela já trancada: {iguais} {ceu}'
        return str(ceu)

    @passo('tranca: um desenho meu como imagem', 'tranca')
    def _():
        comeco()
        toca('Galeria', exato=True, depois=2)
        t = [x for x in textos() if x.startswith('Desenho ')]
        assert t, textos()[:20]
        segura(t[0])
        foto('galeria-opcoes')
        toca_rolando('Usar na tela de bloqueio', exato=True, depois=2.5)
        tranca()
        foto('tranca-desenho-meu')
        trancado()
        desliza()
        espera('Ligue as estrelas', exato=True)
        foto('tranca-desenho-meu-padrao')
        liga(PADRAO)
        espera('Desenhos')
        tecla(4, 1)

    @passo('tranca: quem esqueceu tudo pede, e um dia depois o tablet abre sozinho', 'tranca')
    def _():
        comeco()
        tranca()
        desliza()
        toca('Esqueci', exato=True, depois=.8)
        toca('Não tenho mais esse código', exato=True, depois=.8)
        foto('tranca-abrir-sem-o-codigo')
        toca('Pedir para abrir', exato=True, depois=1)
        espera('Abre sozinho amanhã')
        foto('tranca-pedido')
        desliza()
        espera('Ligue as estrelas', exato=True)
        tecla(4)
        d = sh('date +%s').strip()
        sh(f'date -s {time.strftime("%Y%m%d.%H%M%S", time.gmtime(int(d) + 86500))}')
        time.sleep(1)
        tranca()
        espera('já pode abrir')
        foto('tranca-ja-pode')
        desliza()
        jeito[0] = 'deslizar'
        espera('Você entrou', 10)
        toca('Agora não', exato=True)
        tranca()
        trancado()
        desliza()  # Agora é só deslizar.
        time.sleep(1)
        espera('Desenhar', exato=True)

    @passo('tranca: desligada, o tablet não tranca mais, e nada caiu', 'tranca')
    def _():
        bloqueio()
        toca('Desligada', exato=True, depois=1)
        espera('O tablet não tranca')
        tecla(4, 1)
        tranca()
        espera('Tela e som')
        toca_rolando('Voltar ao início da Samsung')
        toca('Voltar', exato=True, depois=2)
        log = open(f'{OUT}/logcat.txt', errors='replace').read()
        assert 'W/duo' not in log or 'tranca' not in ''.join(l for l in log.split('\n') if 'W/duo' in l), [l for l in log.split('\n') if 'W/duo' in l][:3]
        p = re.findall(r'PAROU (\d+) ms\n(?:.*\n){0,1}?.*?: +(.*)', log)
        return 'paradas: ' + (', '.join(f'{a} ms' for a, _ in p[:8]) or 'nenhuma')
