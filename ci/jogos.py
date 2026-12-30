#!/usr/bin/env python3
"""Jogar: a estante, os jogos livres nos seis motores, os botões na tela e o controle de verdade, o menu, salvar, voltar no
tempo, girar, o que vem do cartão e do MEGA, a tranca, e o que acontece quando um motor cai."""
from PIL import Image, ImageChops
import mao
from mao import *
from tranca import digita, acesa

LIVRES = ['2048 2600', 'Data Storm', "Dragon's Castle", 'Horizontal Shooter', 'Miniplanets', 'Old Towers', 'Ralph 4', 'Renegade Rush', 'Shock Lobster', 'Super Tilt Bro', 'The Hat Chooses the Wizard', 'Tobu Tobu Girl Deluxe']
CASA = f'/data/data/{PKG}/files/jogos'
SD = '/sdcard'


def estante():
    """Na estante, no alto, com todos."""
    fecha()
    sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:0')
    abre()
    espera('Desenhar', exato=True)
    toca('Todos os jogos', exato=True, depois=1.2)
    espera('Adicionar jogos')


def topo():
    for _ in range(4):
        sh('input swipe 300 330 300 900 160')
        time.sleep(.25)
    time.sleep(.5)


def processo(fim=':jogo'):
    return [l.split()[1] for l in sh('ps').split('\n') if l.split() and l.split()[-1] == PKG + fim]


def agora():
    """Uma foto que não fica guardada."""
    sh('screencap -p /data/local/tmp/g.png')
    adb('pull', '/data/local/tmp/g.png', '/tmp/agora.png')
    return Image.open('/tmp/agora.png').convert('RGB').copy()


def cores(im, caixa):
    im = im.crop(caixa)
    return len(im.resize((im.width // 4, im.height // 4), Image.NEAREST).getcolors(1 << 20) or [])


def muda(a, b, caixa=(16, 34, 584, 440)):
    """Quanto uma foto do jogo difere da outra, de 0 a 1."""
    d = ImageChops.difference(a.crop(caixa), b.crop(caixa)).convert('L')
    h = d.histogram()
    return sum(h[24:]) / (d.width * d.height)


VIDRO = {'deitado': (260, 60, 760, 540)}


def jogando(s=40, caixa=(40, 60, 560, 420)):
    """O jogo abriu: os botões estão na tela, e a imagem apareceu."""
    fim = time.time() + s * LENTO
    t = []
    while time.time() < fim:
        t = textos_ja()
        assert 'Este jogo não abriu' not in t, 'o motor recusou o jogo'
        if any(JOGO.match(x) for x in t) and processo() and not any('Sair do jogo' == x for x in t):
            im = agora()
            if cores(im, caixa) > 3:
                return im
        time.sleep(.5)
    raise AssertionError(f'o jogo não apareceu: {t[:20]}')


def na_estante(nome, vezes=10):
    """Devagar, para a estante não correr sozinha e passar pelo cartucho sem ele ser visto."""
    for i in range(vezes + 1):
        p = acha(nome, exato=True)
        if p and p[1] < 940:
            return p
        sh('input swipe 300 820 300 400 900')
        time.sleep(.5)
    raise AssertionError(f'não está na estante: {nome!r}. Na tela: {textos()[:30]}')


def abre_jogo(nome):
    p = na_estante(nome)
    if p[3] < 130:  # O cartucho está, no todo ou em parte, debaixo do alto da tela.
        sh('input swipe 300 400 300 700 500')
        time.sleep(1)
        p = espera(nome, exato=True)
    ponto(p[0], (p[3] + p[5]) // 2 if p[5] - p[3] > 100 else p[1] - 80, .4)
    return jogando()


def segura_em(x, y, ms, largura=16):
    dedos((0, 'D', 0, [(0, x, y, largura)]), (ms, 'U', 0, [(0, x, y, largura)]))


def pausa():
    tecla(4, .9)
    espera('Sair do jogo', exato=True)


def continua():
    toca('Continuar', exato=True, depois=.7)
    jogando()


def sai():
    if not acha('Sair do jogo', exato=True):
        tecla(4, .9)
    toca('Sair do jogo', exato=True, depois=1.5)
    espera('Adicionar jogos')
    time.sleep(1.2)
    assert not processo(), 'o processo do jogo continuou'


def lugar(nome, jogo='gb'):
    """Onde está, na tela, o combo com este nome (ou o que não tem nome): o app guarda o lugar quando o botão nasce."""
    import html
    p = {k: html.unescape(v) for k, v in re.findall(r'<string name="([^"]+)">([^<]*)</string>', sh(f'cat /data/data/{PKG}/shared_prefs/controles.xml'))}
    combos = [c for k, v in p.items() if k.startswith(f'combos-{jogo}') for c in json.loads(v)]
    onde = json.loads(p[f'botoes-{jogo}-pe'])
    x, y = onde[[c['id'] for c in combos if c['nome'] == nome][0]][:2]
    larga, alta = agora().size
    return round(x * larga), round(y * alta)


class Fisico:
    """Um controle de verdade, para o Android simulado: tests/android/controle.c. Se este Android não deixa ligar um, as
    teclas dele chegam direto à janela que está por cima, com o nome de outro aparelho."""
    A, B, X, Y, L1, R1, L2, R2, SELECT, START, MODE = 304, 305, 307, 308, 310, 311, 312, 313, 314, 315, 316
    NOMES = {304: 96, 305: 97, 307: 99, 308: 100, 310: 102, 311: 103, 312: 104, 313: 105, 314: 109, 315: 108, 316: 110}

    def __init__(self):
        adb('push', f'{PASTA}/controle', '/data/local/tmp/controle')
        sh('chmod 755 /data/local/tmp/controle; rm -f /data/local/tmp/ordens; touch /data/local/tmp/ordens')
        self.p = subprocess.Popen(['adb', 'shell', '/data/local/tmp/controle /data/local/tmp/ordens > /data/local/tmp/controle.log 2>&1'], stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        time.sleep(3)
        visto = sh('dumpsys input')
        self.ligado = 'Controle de ensaio' in visto
        open(f'{OUT}/controle.txt', 'w').write(sh('cat /data/local/tmp/controle.log; ls -l /dev/uinput /dev/input /data/local/tmp') + '\n' + visto)

    def manda(self, *ordens):
        sh(' ; '.join(f"echo '{o}' >> /data/local/tmp/ordens" for o in ordens))

    def teclas(self, l, ms):
        """Todas juntas, por este tempo."""
        sh("am broadcast -a duo.tecla --es p '" + ';'.join([f'{10 * i},{k},1' for i, k in enumerate(l)] + [f'{ms + 10 * i},{k},0' for i, k in enumerate(l)]) + "'")

    def aperta(self, b, ms=120):
        self.juntos(b, ms=ms)

    def juntos(self, *l, ms=120):
        if self.ligado:
            self.manda(*[f'k {b} 1' for b in l], f'z {ms}', *[f'k {b} 0' for b in l])
        else:
            self.teclas([self.NOMES[b] for b in l], ms)
        time.sleep(ms / 1000 + .5)

    def direcao(self, x, y, ms):
        if self.ligado:
            self.manda(f'e 16 {x}', f'e 17 {y}', f'z {ms}', 'e 16 0', 'e 17 0')
        else:
            self.teclas([k for k, sim in ((21, x < 0), (22, x > 0), (19, y < 0), (20, y > 0)) if sim], ms)
        time.sleep(ms / 1000 + .5)

    def desliga(self):
        if self.ligado:
            self.manda('fim')
        time.sleep(1)


fisico = [None]


def arquivos(pasta):
    return [x for x in sh(f'ls {pasta}').split('\n') if x and 'No such' not in x]


def aberturas():
    """As telas de abertura guardadas, sem as capas das caixas."""
    return [x for x in arquivos(f'{CASA}/capas') if not x.endswith('-caixa.jpg')]


def quadrado():
    """Onde está, de lado a lado, o quadrado amarelo do disco de ensaio, que obedece ao controle."""
    im = agora().crop((16, 320, 584, 440))
    p = im.load()
    xs = [x for y in range(0, im.height, 3) for x in range(0, im.width, 3) if p[x, y][0] > 200 and p[x, y][1] > 200 and p[x, y][2] < 90]
    assert xs, 'o quadrado não está na tela'
    return sum(xs) // len(xs)


def discos():
    """O disco de PlayStation que é feito aqui."""
    subprocess.run([sys.executable, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tests', 'jogos', 'ps1.py'), '/tmp/ps1'], check=True, stdout=subprocess.DEVNULL)


def no_disco(im=None):
    """No disco que ouve o analógico (tests/jogos/ps1.py, anda): onde estão o quadrado azul, que é o analógico, e o amarelo, que é o
    direcional, nos pontos do videogame; e se a luz do ANALOG está acesa. O tablet está em pé."""
    im = (agora() if im is None else im).crop((16, 34, 584, 460)).resize((320, 240), Image.NEAREST)
    p = im.load()

    def meio(cor, onde=(0, 0, 320, 240)):
        q = [(x, y) for y in range(onde[1], onde[3]) for x in range(onde[0], onde[2]) if cor(*p[x, y])]
        # O triângulo passa por estas cores num ponto ou noutro: só vale onde há muitos juntos.
        q = [(x, y) for x, y in q if all(cor(*p[min(319, max(0, x + a)), min(239, max(0, y + b))]) for a, b in ((-3, 0), (3, 0), (0, -3), (0, 3)))]
        return (sum(x for x, _ in q) // len(q), sum(y for _, y in q) // len(q)) if q else None

    return meio(lambda r, g, b: r < 70 and g > 190 and b > 190), meio(lambda r, g, b: r > 190 and g > 190 and b < 70), bool(meio(lambda r, g, b: r > 170 and g < 90 and b < 90, (292, 0, 320, 24)))


def anda_no_disco(analogico, raio, direcional, metade):
    """O analógico em (x, y), com este raio, e o direcional: pouco é pouco, tudo é tudo, e um não mexe no que é do outro."""
    def empurrando(de, para):
        dedos((0, 'D', 0, [(0, *de, 16)]), (60, 'M', 0, [(0, *para, 16)]))
        time.sleep(.5)
        im = agora()
        r = no_disco(im)
        dedos((0, 'U', 0, [(0, *para, 16)]))
        return r

    (ax, ay), (dx, dy) = analogico, direcional
    time.sleep(6.5)  # O aviso de que este jogo usa o analógico, uma vez só, fica por cima da luz.
    solto = no_disco()
    pouco = empurrando(analogico, (ax + round(raio * .25), ay))
    foto('disco-analogico-pouco')
    muito = empurrando(analogico, (ax + round(raio * .45), ay))
    tudo = empurrando(analogico, (ax + raio, ay))
    baixo = empurrando(analogico, (ax, ay + raio))
    volta = no_disco()
    segura_em(dx + round(metade * .6), dy, 300)
    andou = no_disco()
    r = f'azul: solto {solto[0]}, pouco {pouco[0]}, muito {muito[0]}, tudo {tudo[0]}, para baixo {baixo[0]}; amarelo {solto[1]}, e com o direcional {andou[1]}'
    assert solto[2] and pouco[2], 'a luz do ANALOG não acendeu: ' + r
    assert abs(solto[0][0] - 167) < 4 and abs(solto[0][1] - 122) < 4 and abs(volta[0][0] - 167) < 4, 'solto, é no meio: ' + r
    assert solto[0][0] + 25 < pouco[0][0] < muito[0][0] - 25 and muito[0][0] < tudo[0][0] - 10 and tudo[0][0] > 285, 'pouco é pouco, tudo é tudo: ' + r
    assert baixo[0][1] > 205 and abs(baixo[0][0] - 167) < 6, 'para baixo: ' + r
    assert solto[1] == muito[1] == tudo[1] == volta[1], 'o analógico mexeu no que é do direcional: ' + r
    assert andou[1] != solto[1] and abs(andou[0][0] - 167) < 4, 'o direcional: ' + r
    return r


def passos(passo):
    @passo('jogar: na primeira vez, a lição em cinco páginas', 'jogos')
    def _():
        espera('Desenhar', exato=True)
        time.sleep(2)
        foto('inicio-com-jogar')
        toca('Jogar', exato=True, depois=1.5)
        espera('Os videogames da sua infância')
        time.sleep(2)
        for i in range(5):
            foto(f'jogar-licao-{i + 1}')
            if i < 4:
                toca('Avançar', exato=True, depois=2.2)
        toca('Jogar', exato=True, depois=1.5)
        espera('Escolha um cartucho')
        time.sleep(1.5)
        foto('jogar-estante')
        t = textos()
        rola()
        t += textos()
        falta = [x for x in LIVRES if x not in t]
        assert not falta, f'faltam na estante: {falta}'
        assert len(aberturas()) == 12, arquivos(f'{CASA}/capas')
        foto('jogar-estante-embaixo')

    @passo('jogar: um cartucho de Mega Drive abre, e os botões da tela mandam nele', 'jogos')
    def _():
        estante()
        abre_jogo('Miniplanets')
        time.sleep(3)
        a = agora()
        foto('jogo-mega-em-pe')
        segura_em(300, 938, 200)
        time.sleep(1)
        assert muda(a, agora()) > .1, 'o START não fez nada'
        time.sleep(4)
        a = agora()
        segura_em(195, 752, 900)  # O lado direito do direcional.
        b = agora()
        foto('jogo-mega-andando')
        assert muda(a, b) > .02, 'o direcional não fez nada'
        # Dois dedos: o direcional e um botão ao mesmo tempo, e o dedo que escorrega de um botão para o outro.
        dedos((0, 'D', 0, [(0, 195, 752, 16)]), (120, 'P', 1, [(0, 195, 752, 16), (1, 360, 790, 16)]), (400, 'M', 0, [(0, 195, 752, 16), (1, 448, 754, 16)]), (800, 'L', 1, [(0, 195, 752, 16), (1, 448, 754, 16)]), (900, 'U', 0, [(0, 195, 752, 16)]))

    @passo('jogar: o menu de pausa e as páginas dele', 'jogos')
    def _():
        pausa()
        foto('menu-primeiro')
        for nome, ver in (('Imagem', 'O jeito da imagem'), ('Controle', 'Estilo dos botões'), ('Velocidade', 'Voltar no tempo'), ('Ajuda', 'Ele se salva sozinho'), ('Salvar', 'Lugar 1')):
            toca(nome, exato=True, depois=.8)
            espera(ver)
            foto('menu-' + nome.lower())
            tecla(4, .6)
            espera('Sair do jogo', exato=True)

    @passo('jogar: salvar num lugar, seguir, e voltar a ele', 'jogos')
    def _():
        a = agora()
        toca('Salvar', exato=True, depois=.8)
        toca('Lugar 1', depois=1.5)
        espera('Lugar 1')
        foto('menu-salvo')
        assert '1.mom' in ' '.join(sh(f'ls {CASA}/guardado/*').split()), sh(f'ls {CASA}/guardado/*')
        tecla(4, .6)
        continua()
        segura_em(105, 752, 1500)
        time.sleep(1)
        pausa()
        b = agora()
        assert muda(a, b) > .02, 'o jogo não andou'
        toca('Carregar', exato=True, depois=.8)
        espera('Lugar 1')
        foto('menu-carregar')
        toca('Lugar 1', depois=.25)
        tecla(4, .9)
        c = agora()
        foto('menu-carregado')
        assert muda(a, c) < muda(a, b), f'não voltou: {muda(a, c):.3f} e {muda(a, b):.3f}'
        return f'diferença ao voltar {muda(a, c):.3f}, antes {muda(a, b):.3f}'

    @passo('jogar: segurar ⏪ volta no tempo, e segurar ⏩ acelera', 'jogos')
    def _():
        continua()
        a = agora()
        segura_em(105, 752, 2000)  # Para a esquerda, onde há chão.
        b = agora()
        assert muda(a, b) > .02, f'o jogo não andou: {muda(a, b):.3f}'
        dedos((0, 'D', 0, [(0, 238, 550, 16)]))
        time.sleep(1.2)
        assert 'Voltando no tempo' in textos_ja(), textos_ja()[:12]
        foto('jogo-voltando-no-tempo')
        time.sleep(1.6)
        dedos((0, 'U', 0, [(0, 238, 550, 16)]))
        c = agora()
        assert muda(b, c) > .02, f'o tempo não voltou: {muda(a, b):.3f} {muda(a, c):.3f} {muda(b, c):.3f}'
        assert 'Voltando no tempo' not in textos_ja()
        dedos((0, 'D', 0, [(0, 362, 550, 16)]))
        time.sleep(.8)
        assert any('vezes mais rápido' in x for x in textos_ja()), textos_ja()[:12]
        foto('jogo-acelerado')
        dedos((0, 'U', 0, [(0, 362, 550, 16)]))
        return f'{muda(a, b):.3f} {muda(a, c):.3f}'

    @passo('jogar: deitado, o jogo ocupa a tela, e em pé ele volta a ter corpo', 'jogos')
    def _():
        gira(1)
        time.sleep(1)
        foto('jogo-mega-deitado')
        tecla(4, 1)
        espera('Sair do jogo', exato=True)
        foto('menu-deitado')
        toca('Controle', exato=True, depois=.8)
        foto('menu-deitado-controle')
        tecla(4, .6)
        tecla(4, .8)
        gira(0)
        jogando()

    @passo('jogar: os botões mudam de lugar e de tamanho, somem e voltam', 'jogos')
    def _():
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca('Mudar o lugar e o tamanho dos botões', depois=1)
        espera('Toque num botão e arraste')
        foto('bancada')
        # O C, que está em (536, 720), vai para (470, 640).
        dedos((0, 'D', 0, [(0, 536, 720, 16)]), (60, 'M', 0, [(0, 520, 700, 16)]), (160, 'M', 0, [(0, 490, 660, 16)]), (300, 'M', 0, [(0, 470, 640, 16)]), (420, 'U', 0, [(0, 470, 640, 16)]))
        time.sleep(.5)
        foto('bancada-c-mudou')
        espera('C', exato=True)
        # Pinça: maior.
        dedos((0, 'D', 0, [(0, 470, 640, 16)]), (30, 'P', 1, [(0, 470, 640, 16), (1, 500, 640, 16)]), (120, 'M', 0, [(0, 455, 640, 16), (1, 515, 640, 16)]), (240, 'M', 0, [(0, 440, 640, 16), (1, 530, 640, 16)]), (330, 'L', 1, [(0, 440, 640, 16), (1, 530, 640, 16)]), (380, 'U', 0, [(0, 440, 640, 16)]))
        foto('bancada-c-maior')
        ponto(360, 792, .6)
        espera('A', exato=True)
        toca('Esconder', exato=True, depois=.5)
        espera('Mostrar', exato=True)
        foto('bancada-a-escondido')
        toca('Pronto', exato=True, depois=1)
        espera('Estilo dos botões')
        for m in ('Gibi', 'Cristal', 'Rubi', 'Marfim', 'Cobalto'):
            toca_rolando(m, exato=True, depois=.7)
            tecla(4, .5)
            continua()
            foto('material-' + m.lower())
            pausa()
            toca('Controle', exato=True, depois=.8)
        toca('Mudar o lugar e o tamanho dos botões', depois=1)
        toca('Como veio', exato=True, depois=.8)
        toca('Voltar ao lugar', exato=True, depois=.8)
        foto('bancada-como-veio')
        toca('Pronto', exato=True, depois=1)
        toca_rolando('Gibi', exato=True, depois=.7)

    @passo('jogar: imagem nítida, suave, de TV e de bolso', 'jogos')
    def _():
        tecla(4, .6)
        toca('Imagem', exato=True, depois=.8)
        fotos = []
        for m in ('Suave', 'TV antiga', 'De bolso', 'Nítida'):
            toca(m, exato=True, depois=.8)
            foto('filtro-' + m.lower().replace(' ', '-'))
            fotos.append(agora())
        assert all(muda(a, b) > .001 for a, b in zip(fotos, fotos[1:])), [round(muda(a, b), 4) for a, b in zip(fotos, fotos[1:])]
        for m in ('Pontos exatos', 'Tela inteira', 'Como no original'):
            toca(m, exato=True, depois=.8)
            foto('forma-' + m.lower().replace(' ', '-'))
        toca_rolando('Mostrar a velocidade', depois=.5)
        tecla(4, .6)
        toca('Continuar', exato=True, depois=6)
        t = [x for x in textos_ja() if 'por segundo' in x]
        foto('jogo-com-medidor')
        assert t, textos_ja()[:12]
        return t[0]

    @passo('jogar: um controle de verdade manda no jogo, abre o menu e pode ser ensinado', 'jogos')
    def _():
        c = fisico[0] = Fisico()
        gira(1)
        a = agora()
        c.direcao(1, 0, 900)
        b = agora()
        foto('controle-sem-botoes-na-tela')
        assert muda(a, b, VIDRO['deitado']) > .02, 'o direcional do controle não fez nada'
        # Com o controle na mão, os botões saem de cima do jogo; o primeiro toque só os traz de volta.
        ponto(60, 300, .8)
        d = agora()
        assert muda(b, d, (70, 30, 290, 230)) > .05, 'os botões da tela não voltaram'  # O direcional, na foto que sai de lado.
        c.juntos(c.SELECT, c.START)
        espera('Sair do jogo', exato=True)
        foto('controle-abre-o-menu')
        c.aperta(c.A)  # Continuar é o que está escolhido.
        jogando()
        c.aperta(c.MODE)
        espera('Sair do jogo', exato=True)
        gira(0)
        toca('Controle', exato=True, depois=.8)
        toca_rolando('Ensinar os botões', vezes=8, exato=True, depois=.8)
        espera('No seu controle, aperte o botão que vai ser:')
        foto('ensinar')
        for _ in range(4):
            toca('Pular este', exato=True, depois=.4)
        for q in (c.X, c.A, c.B, c.START):
            c.aperta(q)
        foto('ensinar-meio')
        while acha('Pular este', exato=True):
            toca('Pular este', exato=True, depois=.4)
        time.sleep(.5)
        foto('ensinar-fim')
        assert 'mapa-' in sh(f'cat /data/data/{PKG}/shared_prefs/controles.xml'), 'o que foi ensinado não ficou guardado'
        return 'ligado ao Android' if c.ligado else 'só as teclas'

    @passo('jogar: um botão que aperta vários: um pronto, um montado em sequência, com nome e cor', 'jogos')
    def _():
        estante()
        abre_jogo('Renegade Rush')
        time.sleep(2)
        a = agora()
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca('Novo botão de combo', exato=True, depois=1)
        espera('Um botão que aperta vários de uma vez')
        foto('combo-prontos')
        toca('SELECT + START', exato=True, depois=1)
        espera('Combo SELECT + START')
        foto('combo-na-bancada')
        # Para o meio, embaixo da tela do jogo.
        x, y = lugar('')
        dedos((0, 'D', 0, [(0, x, y, 16)]), (80, 'M', 0, [(0, x - 40, y + 20, 16)]), (200, 'M', 0, [(0, 420, 720, 16)]), (320, 'M', 0, [(0, 330, 690, 16)]), (420, 'U', 0, [(0, 330, 690, 16)]))
        toca('Novo botão de combo', exato=True, depois=1)
        toca_rolando('Montar outro', exato=True, depois=1)
        espera('Toque nos botões que vão juntos')
        foto('combo-montar-vazio')
        toca('↓', exato=True, depois=.4)
        toca('Depois  ›', exato=True, depois=.4)
        toca('↓', exato=True, depois=.4)
        foto('combo-montar')
        espera('↓   ↓', exato=True)
        toca_rolando('Dar um nome', exato=True, depois=1)
        escreve('Dois')
        toca('Salvar', exato=True, depois=.8)
        toca_rolando('Cor 5', exato=True, depois=.5)
        foto('combo-montar-embaixo')
        toca('Criar o botão', exato=True, depois=1)
        espera('Combo Dois')
        foto('combo-dois')
        toca('Pronto', exato=True, depois=1)
        tecla(4, .6)
        continua()
        foto('combo-no-jogo')
        # O pronto abre o menu do jogo, porque nele há um START.
        segura_em(330, 690, 120)
        time.sleep(1.5)
        b = agora()
        assert muda(a, b) > .02, 'SELECT + START não fez nada'
        # O montado desce duas linhas de uma vez, como dois toques no direcional.
        segura_em(*lugar('Dois'), 60)
        time.sleep(.6)
        d = agora()
        assert muda(b, d) > .01, 'o combo em sequência não fez nada'
        for _ in range(2):
            segura_em(150, 850, 70)
        time.sleep(.5)
        e = agora()
        foto('combo-depois')
        assert muda(d, e) > .01
        return f'{muda(a, b):.3f} {muda(b, d):.3f} {muda(d, e):.3f}'

    @passo('jogar: o combo num botão do controle de verdade, mudar e apagar', 'jogos')
    def _():
        c = fisico[0]
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca('Mudar o lugar e o tamanho dos botões', depois=1)
        ponto(*lugar('Dois'), .6)
        espera('Combo Dois')
        toca('Mudar o combo', exato=True, depois=1)
        toca_rolando('Também num botão do controle Bluetooth', exato=True, depois=1)
        espera('Aperte o botão do controle que vai fazer este combo')
        foto('combo-no-controle')
        c.aperta(c.R1)
        espera('No controle Bluetooth: R1', 8)
        toca_rolando('Comprido', exato=True, depois=.5)
        foto('combo-mudado')
        toca('Pronto', exato=True, depois=1)
        foto('combo-comprido')
        toca('Pronto', exato=True, depois=1)
        tecla(4, .6)
        continua()
        for _ in range(3):  # O menu do jogo está na última linha: volta para a primeira.
            segura_em(150, 700, 70)
        time.sleep(.5)
        a = agora()
        c.aperta(c.R1, 70)
        time.sleep(.5)
        b = agora()
        assert muda(a, b) > .01, 'o combo do controle não fez nada'
        # Continua lá quando o jogo abre outra vez, e vale para os outros do mesmo videogame só se ele pedir.
        sai()
        abre_jogo('Renegade Rush')
        foto('combo-de-volta')
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca('Mudar o lugar e o tamanho dos botões', depois=1)
        ponto(*lugar('Dois'), .6)
        espera('Combo Dois')
        toca('Mudar o combo', exato=True, depois=1)
        toca('Apagar este combo', exato=True, depois=1)
        assert not acha('Combo Dois'), textos()[:12]
        toca('Pronto', exato=True, depois=1)
        c.desliga()
        x = sh(f'cat /data/data/{PKG}/shared_prefs/controles.xml')
        assert 'combos-gb-' in x and 'Dois' not in x, x[:1500]
        antes = lugar('')
        sai()
        # Noutro jogo do mesmo videogame ele não aparece, e mexer nos botões de lá não tira o lugar dele aqui.
        abre_jogo('Shock Lobster')
        foto('combo-so-no-outro')
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca('Mudar o lugar e o tamanho dos botões', depois=1)
        ponto(*antes, .6)
        assert acha('Toque num botão e arraste', exato=True), textos()[:12]  # Nenhum combo ali.
        toca('Pronto', exato=True, depois=1)
        assert lugar('') == antes, (lugar(''), antes)
        sai()

    @passo('jogar: sair, e continuar do mesmo ponto pela tela inicial', 'jogos')
    def _():
        fecha()
        estante()
        abre_jogo("Dragon's Castle")
        time.sleep(2)
        segura_em(300, 938, 200)
        time.sleep(3)
        segura_em(195, 752, 1200)
        a = agora()
        sai()
        espera('CONTINUE JOGANDO')
        foto('jogar-estante-continue')
        tecla(4, 1)
        espera('Desenhar', exato=True)
        time.sleep(2)
        espera("Dragon's Castle")
        foto('inicio-com-jogo')
        toca('Jogar', exato=True, depois=2)
        b = jogando()
        foto('jogo-retomado')
        assert muda(a, b) < .2, f'não é o mesmo ponto: {muda(a, b):.3f}'
        # A tecla de início, e a volta: o jogo parou, e espera no menu.
        tecla(3, 2)
        abre()
        time.sleep(1.5)
        foto('jogo-depois-do-inicio')
        return f'{muda(a, b):.3f}'

    @passo('jogar: cada motor abre o seu jogo, na velocidade certa', 'jogos')
    def _():
        r = []
        for nome in ('Ralph 4', 'Super Tilt Bro', 'Horizontal Shooter', 'Old Towers', 'Data Storm', 'Renegade Rush', 'Shock Lobster', 'Tobu Tobu Girl Deluxe', 'The Hat Chooses the Wizard', '2048 2600'):
            estante()
            a = abre_jogo(nome)
            time.sleep(2.5)
            segura_em(368 if nome != '2048 2600' else 300, 938, 160)
            time.sleep(4)
            t = [x for x in textos_ja() if 'por segundo' in x]
            r.append(f'{nome}: {t[0] if t else "?"}')
            foto('jogo-' + re.sub(r'\W+', '-', nome.lower()))
            if nome in ('Renegade Rush', 'The Hat Chooses the Wizard'):
                gira(1)
                foto('deitado-' + re.sub(r'\W+', '-', nome.lower()))
                gira(0)
            sai()
        open(f'{OUT}/velocidades.txt', 'w').write('\n'.join(r) + '\n')
        topo()
        foto('jogar-estante-depois')
        toca('Mais opções', exato=True, depois=.8)
        foto('jogar-opcoes')
        toca('Velocidade neste tablet', exato=True, depois=.8)
        foto('jogar-velocidade')
        assert len([x for x in textos() if re.fullmatch(r'\d+ por segundo', x)]) > 6, textos()
        tecla(4, .6)
        toca('Mais opções', exato=True, depois=.8)
        toca('Quem fez os motores e os jogos livres', exato=True, depois=.8)
        foto('jogar-creditos')
        toca_rolando('Ler as licenças', depois=1)
        foto('jogar-licencas')
        toca('Games - Miniplanets', exato=True, depois=1)
        espera('Javier Degirolmo')
        foto('jogar-licenca')

    @passo('jogar: os jogos do cartão entram na estante, também de dentro de um ZIP, e ganham capa', 'jogos')
    def _():
        import zipfile
        J = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'jogos')
        sh(f'mkdir -p {SD}/Jogos/Mega {SD}/Documentos')
        with zipfile.ZipFile('/tmp/z.zip', 'w', zipfile.ZIP_DEFLATED) as z:
            z.write(f'{J}/tobu-tobu-girl-deluxe.gbc', 'Garota Voadora (World) (Rev 1).gbc')
        open('/tmp/leia.md', 'w').write('# Um texto\n' * 9000)
        for de, para in ((f'{J}/old-towers.md', 'Jogos/Mega/Torres Antigas, As (Brazil).bin'), ('/tmp/z.zip', 'Jogos/garota.zip'), ('/tmp/leia.md', 'Documentos/leia-me.md'), (f'{J}/ralph-4.nes', 'Jogos/ralph_quatro.nes')):
            adb('push', de, f'{SD}/{para}')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        foto('jogar-adicionar')
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        espera('Garota Voadora', 40)
        topo()
        foto('jogar-estante-com-os-meus')
        t = textos()
        rola()
        t += textos()
        for x in ('Garota Voadora', 'As Torres Antigas', 'Ralph Quatro'):
            assert x in t, (x, t)
        assert not any('leia' in x.lower() for x in t), t
        topo()
        fim = time.time() + 150 * LENTO
        while len(aberturas()) < 14:  # O Ralph começa numa tela quase vazia: fica com um rótulo com o nome.
            assert time.time() < fim, arquivos(f'{CASA}/capas')
            rola()
            time.sleep(4)
            topo()
            time.sleep(4)
        time.sleep(1)
        foto('jogar-capas-achadas')
        abre_jogo('Garota Voadora')
        time.sleep(2)
        foto('jogo-do-zip')
        sai()

    @passo('jogar: segurar um cartucho: favorito, outro nome, tirar da estante', 'jogos')
    def _():
        estante()
        p = acha_rolando("Dragon's Castle", exato=True)
        sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
        time.sleep(.8)
        espera('Mudar o nome', exato=True)
        foto('jogar-um-jogo')
        toca('Favoritar', exato=True, depois=.8)
        topo()
        espera('Favoritos')
        toca('Favoritos', depois=.8)
        foto('jogar-favoritos')
        t = textos()
        assert "Dragon's Castle" in t and 'Data Storm' not in t, t
        toca('Todos', depois=.8)
        p = acha_rolando('Data Storm', exato=True)
        sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
        time.sleep(.8)
        toca_rolando('Tirar da estante', exato=True, depois=.8)
        foto('jogar-tirar')
        toca('Tirar, com o que eu salvei', exato=True, depois=1)
        topo()
        assert 'Data Storm' not in textos()
        toca('Mais opções', exato=True, depois=.8)
        toca('Trazer de volta os jogos livres', exato=True, depois=1.5)
        espera('Data Storm', exato=True)
        toca('Procurar', exato=True, depois=.8)
        escreve('torre')
        tecla(66, 1)
        espera('Procurando por “torre”')
        foto('jogar-procura')
        tecla(4, .8)

    @passo('jogar: os discos de PlayStation: soltos, em dois discos, dentro de um ZIP', 'jogos')
    def _():
        import zipfile
        discos()
        P = f'{SD}/Jogos/PS1'
        sh(f"mkdir -p '{P}'")
        cue = open('/tmp/ps1/ensaio.cue').read()
        for n in (1, 2):
            open(f'/tmp/ps1/d{n}.cue', 'w').write(cue.replace('ensaio.bin', f'Viagem Longa (Brazil) (Disc {n}).bin'))
            adb('push', '/tmp/ps1/ensaio.bin', f'{P}/Viagem Longa (Brazil) (Disc {n}).bin')
            adb('push', f'/tmp/ps1/d{n}.cue', f'{P}/Viagem Longa (Brazil) (Disc {n}).cue')
        with zipfile.ZipFile('/tmp/z.zip', 'w', zipfile.ZIP_DEFLATED) as z:
            z.write('/tmp/ps1/ensaio.bin', 'Volta Rapida (Europe)/Volta Rapida (Europe).bin')
            z.writestr('Volta Rapida (Europe)/Volta Rapida (Europe).cue', cue.replace('ensaio.bin', 'Volta Rapida (Europe).bin'))
        adb('push', '/tmp/z.zip', f'{P}/volta.zip')
        # Um jogo em dois discos, cada um no seu ZIP, e outro com os dois no mesmo.
        for zips in ((('Saga CD1.zip', 1),), (('Saga CD2.zip', 2),), (('dupla.zip', 1), ('dupla.zip', 2))):
            with zipfile.ZipFile('/tmp/z.zip', 'w', zipfile.ZIP_DEFLATED) as z:
                for zip_, n in zips:
                    nome = 'faixa' if 'Saga' in zip_ else f'Dupla (Disc {n})'
                    z.write('/tmp/ps1/ensaio.bin', nome + '.bin')
                    z.writestr(nome + '.cue', cue.replace('ensaio.bin', nome + '.bin'))
            adb('push', '/tmp/z.zip', f'{P}/{zips[0][0]}')
        adb('push', '/tmp/ps1/ensaio.pbp', f'{P}/Aventura.pbp')
        adb('push', '/tmp/ps1/ensaio.iso', f'{P}/Dados.iso')
        adb('push', '/tmp/ps1/ensaio.bin', f'{P}/sozinho.img')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        time.sleep(4)
        espera('Adicionar jogos', 60)
        t = []
        for _ in range(4):
            t += textos()
            rola()
        fora = lambda: sh(f'ls {SD}/Android/data/{PKG}/files/Jogos/ps1') + sh(f'ls /storage/*/Android/data/{PKG}/files/Jogos/ps1')
        assert 'zip-' not in fora(), 'um disco saiu do ZIP sem ninguém pedir'
        for x in ('Aventura', 'Dados', 'Dupla', 'Saga', 'Viagem Longa', 'Volta Rapida', 'Sozinho'):
            assert x in t, (x, t)
        assert not any('Disc' in x for x in t), t
        topo()
        abre_jogo('Viagem Longa')
        time.sleep(2)
        foto('ps1-em-pe')
        a = quadrado()
        segura_em(215, 793, 300)  # O lado direito do direcional.
        b = quadrado()
        assert b > a + 30, f'o direcional não fez nada: {a} {b}'
        pausa()
        foto('ps1-menu')
        toca('Disco 1 de 2: trocar', exato=True, depois=.8)
        foto('ps1-discos')
        toca('Disco 2', exato=True, depois=2)
        jogando()
        pausa()
        espera('Disco 2 de 2: trocar', exato=True)
        toca('Velocidade', exato=True, depois=.8)
        foto('ps1-velocidade')
        tecla(4, .6)
        toca('Controle', exato=True, depois=.8)
        toca('Novo botão de combo', exato=True, depois=1)
        foto('ps1-combos')
        toca('L1 + R1', exato=True, depois=1)
        toca('Pronto', exato=True, depois=1)
        tecla(4, .6)
        continua()
        gira(1)
        foto('ps1-deitado')
        gira(0)
        sai()
        # Ele volta com o mesmo disco dentro, e do mesmo ponto.
        abre_jogo('Viagem Longa')
        pausa()
        espera('Disco 2 de 2: trocar', exato=True)
        sai()
        topo()
        abre_jogo('Volta Rapida')
        foto('ps1-do-zip')
        sai()
        # Dois discos num arquivo só. Um momento guardado com o segundo disco dentro volta com ele.
        topo()
        abre_jogo('Aventura')
        pausa()
        toca('Disco 1 de 2: trocar', exato=True, depois=.8)
        toca('Disco 2', exato=True, depois=2)
        jogando()
        pausa()
        toca('Salvar', exato=True, depois=.8)
        toca('Lugar 1', depois=2)
        tecla(4, .6)
        toca('Disco 2 de 2: trocar', exato=True, depois=.8)
        toca('Disco 1', exato=True, depois=2)
        jogando()
        pausa()
        espera('Disco 1 de 2: trocar', exato=True)
        toca('Carregar', exato=True, depois=.8)
        toca('Lugar 1', depois=2)
        jogando()
        pausa()
        espera('Disco 2 de 2: trocar', exato=True)
        sai()
        topo()
        abre_jogo('Dados')
        foto('ps1-iso')
        sai()
        for nome in ('Saga', 'Dupla'):
            topo()
            abre_jogo(nome)
            pausa()
            toca('Disco 1 de 2: trocar', exato=True, depois=.8)
            toca('Disco 2', exato=True, depois=2)
            jogando()
            pausa()
            espera('Disco 2 de 2: trocar', exato=True)
            sai()
        assert 'pronto.txt' in sh(f'ls {SD}/Android/data/{PKG}/files/Jogos/ps1/*') + sh(f'ls /storage/*/Android/data/{PKG}/files/Jogos/ps1/*'), 'o disco não saiu do ZIP'
        rola(4)
        time.sleep(20)  # As capas dos discos são achadas sem pressa.
        foto('ps1-estante')

    @passo('jogar: o PlayStation usa os dois processadores, o resto espera, e o Android que o fecha não é um defeito', 'jogos')
    def _():
        sh(f'rm -f {CASA}/queda.txt')
        topo()
        abre_jogo('Viagem Longa')
        time.sleep(4)
        pid = processo()[0]
        fios = [x.strip() for x in sh(f'cat /proc/{pid}/task/*/comm').split('\n') if x.strip()]
        print('      linhas do jogo:', ', '.join(sorted(set(fios))), flush=True)
        segura = lambda: 'jogando' in sh(f'ls -l /proc/{pid}/fd')
        assert segura(), 'o jogo não avisou os outros de que está rodando'
        pausa()
        time.sleep(.8)
        assert not segura(), 'pausado, o jogo ainda faz os outros esperarem'
        toca('Velocidade', exato=True, depois=.8)
        espera('Como está indo')
        t = textos()
        foto('ps1-como-vai')
        tecla(4, .6)
        continua()
        time.sleep(3)
        assert segura(), 'de volta, o jogo não avisou os outros'
        # A tela inicial passa por cima, o Android precisa da memória e fecha o jogo.
        sh(f'kill -9 {pid}')
        time.sleep(2.5)
        espera('O jogo fechou sozinho')
        foto('ps1-o-android-fechou')
        assert not acha('Tentar do modo seguro', exato=True), 'o Android o fechou, e o app pôs a culpa no motor'
        toca('Continuar', exato=True, depois=1)
        jogando()
        sai()
        return ' · '.join(x for x in t if 'ms' in x or 'engasg' in x)[:300]

    @passo('jogar: os jogos do MEGA: entrar, escolher, trazer e jogar sem internet', 'jogos')
    def _():
        discos()
        mesa(conta={'jogos': 1, 'codigo': None})
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Do meu MEGA', exato=True, depois=1)
        espera('Primeiro entre no seu MEGA', 30)
        foto('jogar-mega-entrar')
        toca('Entrar no MEGA', exato=True, depois=1.5)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve('senha-do-mega')
        tecla(66, 1)
        espera('Os seus jogos no MEGA', 90)
        espera('Trazer todos', 60)
        foto('jogar-mega-lista')
        t = textos()
        assert any('Corrida Renegada' in x for x in t) and any('Castelo' in x for x in t) and not any('leia' in x for x in t), t
        assert t.count('Nave do MEGA') in (1, 2) and not any('instalador' in x or 'Track' in x for x in t), t
        toca('Trazer todos', depois=1)
        espera('Corrida Renegada', 60, exato=True)
        time.sleep(3)
        topo()
        foto('jogar-mega-veio')
        t = textos()
        rola()
        t += textos()
        for x in ('Corrida Renegada', 'O Castelo', 'Bro Voador'):
            assert x in t, (x, t)
        assert acha_rolando('Nave do MEGA', 8, exato=True)
        mesa(set={'down': True})
        try:
            topo()
            abre_jogo('Corrida Renegada')
            time.sleep(1.5)
            foto('jogo-do-mega')
            sai()
        finally:
            mesa(set={'down': False})

    @passo('jogar: com o código na tela de bloqueio, a tela apaga, e o jogo volta depois do código', 'jogos')
    def _():
        fecha()
        abre()
        espera('Desenhar', exato=True)
        toca('Ajustes', exato=True)
        espera('Tela e som')
        toca_rolando('Imagem, código ou padrão', depois=1.2)
        toca('Código', exato=True, depois=1)
        espera('Crie um código')
        digita('2580')
        toca('Continuar', exato=True, depois=.8)
        digita('2580')
        espera('Fotografe este código')
        toca('Já tirei a foto', exato=True, depois=1.5)
        tecla(4)
        tecla(4)
        espera('Desenhar', exato=True)
        toca('Todos os jogos', exato=True, depois=1.2)
        abre_jogo('Miniplanets')
        time.sleep(2)
        a = agora()
        sh('am broadcast -a duo.vigia')
        tecla(26, 2.5)
        assert not acesa(), 'a tela não apagou'
        assert not processo(), 'o jogo continuou aberto com a tela apagada'
        tecla(26, 2.5)
        espera('Deslize para abrir', 15, exato=True)
        foto('jogar-trancado')
        assert not acha('Sair do jogo'), 'o jogo aparece com o tablet trancado'
        sh('input swipe 300 760 300 330 220')
        time.sleep(.9)
        espera('Digite o seu código', exato=True)
        digita('2580')
        b = jogando()
        foto('jogar-de-volta')
        assert muda(a, b) < .25, f'{muda(a, b):.3f}'
        sai()
        fecha()
        sh(f'rm /data/data/{PKG}/shared_prefs/tranca.xml')

    @passo('jogar: o motor cai, só o jogo fecha, e a Manutenção diz onde', 'jogos')
    def _():
        fecha()
        sh(f'rm -f {CASA}/queda.txt')
        estante()
        abre_jogo('Ralph 4')
        time.sleep(1)
        sh('kill -6 ' + processo()[0])
        time.sleep(2.5)
        espera('O jogo fechou sozinho')
        foto('jogar-caiu')
        toca('Tentar do modo seguro', exato=True, depois=1)
        jogando()
        sai()
        x = sh(f'cat {CASA}/queda.txt')
        assert 'sinal 6' in x and 'Ralph' not in x, x
        tecla(4, 1)
        toca('Ajustes', exato=True)
        toca_rolando('Manutenção', exato=True, depois=1.5)
        espera('Velocidade do')
        foto('manutencao-com-jogos')
        toca_rolando('Ver por que um jogo fechou sozinho', exato=True, depois=1)
        foto('manutencao-queda-do-jogo')
        espera('sinal 6')

    @passo('jogar: quanta memória um jogo usa', 'jogos')
    def _():
        fecha()
        estante()
        r = []
        for jogo, partes in (('Old Towers', ((':jogo', 'um cartucho'), ('', 'o resto do app'))), ('Viagem Longa', ((':jogo', 'um disco'),))):
            topo()
            abre_jogo(jogo)
            time.sleep(3)
            for fim, nome in partes:
                for q in processo(fim):
                    m = sh(f'dumpsys meminfo {q}')
                    open(f'{OUT}/memoria-{nome.replace(" ", "-")}.txt', 'w').write(m)
                    t = re.search(r'TOTAL\s+(\d+)', m)
                    r.append(f'{nome}: {int(t.group(1)) // 1024} MB' if t else nome)
            sai()
        return ', '.join(r)
