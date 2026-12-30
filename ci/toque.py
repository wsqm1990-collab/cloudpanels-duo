#!/usr/bin/env python3
"""O toque dos botões: o que o motor de vibrar recebe quando um botão desce, volta ou perde o dedo pela borda, em cada
videogame; a força, o clique e o jogo que treme também; e como os botões ficam na tela quando afundam. O motor é de mentira
(tests/android/Motor.java): anota o que lhe pediram."""
import mao
from mao import *
from jogos import SD, Fisico, abre_jogo, agora, arquivos, continua, estante, estilo, jogando, muda, pausa, processo, sai, topo
from retro import CENAS, lado
from tranca import comeco

CADERNO = f'/data/data/{PKG}/files/toques.txt'
# No Super Nintendo, em pé, na tela do Tab 3: no controle de verdade, e no do CLOUDE OS.
S = CENAS['snes-pe']
Y, B, A, X, START, DIR, CIMA = S['k0'], S['k1'], S['k2'], S['k3'], S['m1'], lado('snes-pe', 'dir'), lado('snes-pe', 'cima')
L, R = (129, 575), (471, 575)  # Os de cima são curvos: o meio deles é onde está a letra.


def apaga():
    sh(f'rm -f {CADERNO}')


def caderno():
    r = []
    for l in sh(f'cat {CADERNO}').split('\n'):
        p = l.split()
        if len(p) > 1 and p[0].isdigit():
            r.append((int(p[0]), p[1], [int(x) for x in p[2:]]))
    return r


def empurra(*passos, topo=False):
    """O que o motor recebeu durante estes toques: só os empurrões, em milissegundos."""
    apaga()
    dedos(*passos, topo=topo)
    return [x[2] for x in caderno() if x[1] == 'vez']


def d(ms, acao, *onde, i=0):
    return (ms, acao, i, [(n, x, y, 16) for n, (x, y) in enumerate(onde)])


def aperta(p, ms, topo=False):
    return empurra(d(0, 'D', p), d(ms, 'U', p), topo=topo)


def perto(v, *quanto):
    """Cada empurrão com esta duração, com um milissegundo de folga por causa do arredondamento."""
    assert len(v) == len(quanto) and all(x[0] == 0 and abs(x[-1] - q) <= 1 for x, q in zip(v, quanto)), f'{v}, e era para ser {quanto}'


def tira():
    """Os botões para experimentar: o meio do direcional e o da mão direita, e o tamanho de tudo."""
    p = espera('Botões para experimentar', exato=True)
    x1, y1, x2, y2 = p[2:6]
    s = min((x2 - x1) / 552, (y2 - y1) / 216)
    return (round(x1 + 106 * s), p[1]), lambda n: (round(x2 - ((67 if n == 1 else 135 if n == 3 else 112) * .78 + 24) * s), p[1]), s * .78


def primeiro(n):
    """O meio de um botão da mão direita, em cada arrumação."""
    _, mao_, s = tira()
    x, y = mao_(n)
    dx, dy = {1: (0, 0), 2: (58, -31), 3: (0, 2), 4: (66, 0)}[n]
    return round(x + dx * s), round(y + dy * s)


def pagina():
    """A página do toque, a partir da estante."""
    estante()
    toca('Mais opções', exato=True, depois=.8)
    toca('Toque dos botões', exato=True, depois=1)
    espera('Vibração', exato=True)


def passos(passo):
    @passo('toque: a página: a força, o soltar, a borda, e nada quando está desligada', 'toque')
    def _():
        pagina()
        p = primeiro(4)
        perto(aperta(p, 400, True), 32, 21)
        perto(aperta(p, 60, True), 32)  # Curto: não dá tempo de sentir a volta.
        r = []
        for nome, desce, volta in (('Leve', 20, 14), ('Forte', 50, 33), ('Média', 32, 21)):
            apaga()
            toca(nome, exato=True, depois=1.4)
            v = [x[2] for x in caderno()]
            perto(v, desce, volta)  # Ele sente na hora o que escolheu.
            perto(aperta(primeiro(4), 400, True), desce, volta)
            r.append(f'{nome} {desce}')
        toca('Forte', exato=True, depois=1)
        foto('toque-forte')
        toca('Desligada', exato=True, depois=1)
        assert not acha('Também ao soltar', exato=True), textos()
        assert not aperta(primeiro(4), 400, True), caderno()
        foto('toque-desligado')
        toca('Média', exato=True, depois=1)
        toca('Também ao soltar', exato=True)
        perto(aperta(primeiro(4), 400, True), 32)
        toca('Também ao soltar', exato=True)
        # O dedo escorrega para fora do botão, volta, e solta.
        x, y = primeiro(4)
        raio = 46 * tira()[2]
        fora = (x, round(y + raio * 1.12))
        sai_ = [d(0, 'D', (x, y)), d(300, 'M', (x, round(y + raio * .8))), d(400, 'M', fora), d(700, 'M', (x, y)), d(1000, 'U', (x, y))]
        perto(empurra(*sai_, topo=True), 32, 20, 21)
        toca('A borda do botão', exato=True)
        perto(empurra(*sai_, topo=True), 32, 21)
        toca('A borda do botão', exato=True)
        return ', '.join(r) + ' ms'

    @passo('toque: cada videogame tem o seu, do botão macio ao que estala', 'toque')
    def _():
        nomes, r = {'Super Nintendo': (4, 32), 'Mega Drive': (3, 41), 'Game Boy Advance': (2, 29), 'Fliperama': (4, 47)}, []
        for _ in range(4):
            t = textos()
            nome = [n for n in nomes if any(n in (x, getattr(x, 'visto', x)) for x in t)]
            assert len(nome) == 1, t
            n, ms = nomes.pop(nome[0])
            v = aperta(primeiro(n), 400, True)
            assert abs(v[0][-1] - ms) <= 1 and len(v) == 2, (nome, v)
            r.append(f'{nome[0]} {v[0][-1]} e {v[1][-1]}')
            foto('toque-' + re.sub(r'\W+', '-', nome[0].lower()))
            toca('Próximo videogame', exato=True, depois=.8)
        assert not nomes, nomes
        return '; '.join(r)

    @passo('toque: o clique, o jogo que treme, e um aparelho sem motor', 'toque')
    def _():
        rola()
        foto('toque-pagina-embaixo')
        soa = lambda: len(re.findall(rf'(?m)^.*\b{processo("")[0]}\b.*\b44100\b.*$', sh('dumpsys media.audio_flinger')))
        antes = soa()
        toca('Baixo', exato=True, depois=1.5)
        assert len([x for x in arquivos(f'/data/data/{PKG}/cache') if x.startswith('clique-')]) == 2, arquivos(f'/data/data/{PKG}/cache')
        toca('Alto', exato=True, depois=1.2)
        open(f'{OUT}/som.txt', 'w').write(sh('dumpsys media.audio_flinger'))
        assert soa() > antes, 'o clique não chegou ao som do Android'
        foto('toque-clique')
        toca_rolando('O jogo também treme', exato=True)
        apaga()
        toca('O jogo também treme', exato=True, depois=1.2)
        v = caderno()
        assert [x[1] for x in v] == ['sempre', 'para'] and v[0][2] == [0, 400] and 400 < v[1][0] - v[0][0] < 1500, v
        for _ in range(3):
            sh('input swipe 300 400 300 800 260')
        time.sleep(.5)
        x = sh(f'cat /data/data/{PKG}/shared_prefs/toque.xml')
        assert '<int name="clique" value="2"' in x and '<boolean name="jogo" value="true"' in x, x
        fecha()
        erro = [l for l in open(f'{OUT}/logcat.txt', errors='replace') if 'clique' in l]
        assert not erro, erro
        # Quem tinha desligado a vibração antes desta versão continua com ela desligada.
        sh(f'rm /data/data/{PKG}/shared_prefs/toque.xml')
        c = f'/data/data/{PKG}/shared_prefs/controles.xml'
        open('/tmp/controles.xml', 'w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <boolean name=\"treme\" value=\"false\" />\n</map>\n")
        adb('push', '/tmp/controles.xml', '/data/local/tmp/controles.xml')
        dono = sh(f'ls -l /data/data/{PKG}/shared_prefs/prefs.xml').split()[1:3]
        sh(f'cat /data/local/tmp/controles.xml > {c}; chown {dono[0]}.{dono[1]} {c}; chmod 660 {c}')
        pagina()
        assert not acha('Também ao soltar', exato=True), 'a vibração voltou sozinha'
        fecha()
        sh(f'rm {c}; touch /data/local/tmp/sem-motor; chmod 644 /data/local/tmp/sem-motor')
        estante()
        toca('Mais opções', exato=True, depois=.8)
        toca('Toque dos botões', exato=True, depois=1)
        espera('Este aparelho não tem motor para vibrar')
        assert not acha('Vibração', exato=True)
        assert not aperta(primeiro(4), 300, True)
        foto('toque-sem-motor')
        fecha()
        sh('rm /data/local/tmp/sem-motor')

    @passo('toque: jogando, cada botão com o seu empurrão, na ordem certa', 'toque')
    def _():
        estante()
        abre_jogo('Horizontal Shooter')
        time.sleep(1.5)
        perto(aperta(A, 400), 32, 21)
        perto(aperta(A, 50), 32)
        perto(aperta(L, 400), 39, 26)
        perto(aperta(START, 400), 24, 16)
        # O direcional: para a direita, para cima e direita, e solta.
        quina = (DIR[0] - 8, CIMA[1] + 8)
        perto(empurra(d(0, 'D', DIR), d(300, 'M', quina), d(600, 'U', quina)), 29, 23, 19)
        # O dedo parado entre dois lados não fica tremendo.
        treme = [d(0, 'D', DIR)] + [d(200 + 30 * i, 'M', (DIR[0] - 6, DIR[1] - 23 - 8 * (i % 2))) for i in range(20)] + [d(900, 'U', (DIR[0] - 6, DIR[1] - 23))]
        n = len(empurra(*treme))
        assert n <= 4, f'{n} empurrões com o dedo quase parado'
        # Do A para o B sem levantar o dedo: outro botão desce, outro empurrão. No meio do caminho está a borda.
        caminho = [(round(A[0] + (B[0] - A[0]) * q), round(A[1] + (B[1] - A[1]) * q)) for q in (.2, .5, .8)]
        v = empurra(d(0, 'D', A), *[d(300 + 40 * i, 'M', p) for i, p in enumerate(caminho)], d(420, 'M', B), d(800, 'U', B))
        assert v[0][-1] == 32 and 32 in [x[-1] for x in v[1:]] and v[-1][-1] == 21, v
        # Dois dedos ao mesmo tempo: um empurrão para cada um.
        v = empurra(d(0, 'D', Y), d(200, 'P', Y, A, i=1), d(600, 'L', Y, A, i=1), d(900, 'U', Y))
        perto(v, 32, 32, 21, 21)
        # Bem rápido, dez vezes por segundo: nenhum se perde.
        v = empurra(*[d(100 * i + (50 if u else 0), 'U' if u else 'D', B) for i in range(20) for u in (0, 1)])
        perto(v, *[32] * 20)
        # Fora dos botões, nada.
        assert not aperta((300, 640), 300)

    @passo('toque: o botão afunda, com a luz em volta, em cada material, em pé e deitado', 'toque')
    def _():
        estilo('Do CLOUDE OS')
        A, R = (514, 766), (508, 550)
        for m in ('Noite', 'Gibi', 'Cristal', 'Rubi', 'Marfim', 'Cobalto'):
            pausa()
            toca('Controle', exato=True, depois=.8)
            toca_rolando(m, exato=True, depois=.7)
            tecla(4, .5)
            continua()
            a = agora()
            dedos(d(0, 'D', (212, 766)), d(80, 'P', (212, 766), A, i=1), (160, 'P', 2, [(0, 212, 766, 16), (1, *A, 16), (2, *R, 16)]))
            foto('afunda-' + m.lower())
            b = agora()
            dedos((0, 'L', 2, [(0, 212, 766, 16), (1, *A, 16), (2, *R, 16)]), d(80, 'L', (212, 766), A, i=1), d(160, 'U', (212, 766)))
            for nome, caixa in (('direcional', (255, 700, 285, 830)), ('A', (548, 740, 582, 800)), ('R', (450, 510, 565, 524))):
                assert muda(a, b, caixa) > .1, f'{m}: nada mudou em volta do {nome}'
        gira(1)
        time.sleep(1)
        # Deitado, o direcional está em (132, 393) e o A, à direita dele.
        dedos(d(0, 'D', (190, 393)), d(80, 'P', (190, 393), (948, 393), i=1))
        foto('afunda-deitado')
        dedos(d(0, 'L', (190, 393), (948, 393), i=1), d(80, 'U', (190, 393)))
        gira(0)
        jogando()
        estilo('Como era')

    @passo('toque: apertando sem parar, o jogo anda na mesma velocidade', 'toque')
    def _():
        pausa()
        toca('Imagem', exato=True, depois=.8)
        toca_rolando('Mostrar a velocidade', depois=.5)
        tecla(4, .6)
        continua()
        filme = []
        for i in range(70):
            t = 110 * i
            p = DIR if i % 2 else lado('snes-pe', 'baixo')
            filme += [d(t, 'D', p), d(t + 20, 'P', p, (A, B, X, Y)[i % 4], i=1), d(t + 70, 'L', p, (A, B, X, Y)[i % 4], i=1), d(t + 90, 'U', p)]
        dedos(*filme)
        v = [x for x in textos_ja() if 'por segundo' in x]
        assert v and int(re.match(r'\d+', v[0]).group()) >= 95, v
        pausa()
        toca('Imagem', exato=True, depois=.8)
        toca_rolando('Mostrar a velocidade', depois=.5)
        tecla(4, .6)
        toca('Ajuda', exato=True, depois=.8)
        foto('toque-ajuda')
        sai_do_menu()
        return v[0]

    @passo('toque: quando o jogo treme, o tablet treme também', 'toque')
    def _():
        subprocess.run([sys.executable, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tests', 'jogos', 'treme.py'), '/tmp/treme'], check=True, stdout=subprocess.DEVNULL)
        P = f'{SD}/Jogos/Treme'
        sh(f'mkdir -p {P}')
        adb('push', '/tmp/treme/treme.gba', f'{P}/Treme Avanco.gba')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        time.sleep(3)
        espera('Adicionar jogos', 60)
        abre_jogo('Treme Avanco')
        time.sleep(2.5)
        p = CENAS['gba-pe']['k1']
        apaga()
        dedos(d(0, 'D', p), d(900, 'U', p))
        v = caderno()
        s = [x for x in v if x[1] == 'sempre']
        q = [x for x in v if x[1] == 'para']
        assert v[0][1] == 'vez' and len(s) == 1 and s[0][2] == [0, 400] and len(q) == 1, v
        assert 700 < q[0][0] - s[0][0] < 1200, v
        r = f'começou {s[0][0] - v[0][0]} ms depois do botão'
        foto('treme')
        # Com o jogo parado, nada treme.
        apaga()
        dedos(d(0, 'D', p))
        time.sleep(.5)
        tecla(4, 1)
        v = [x[1] for x in caderno()]
        assert v[-1] == 'para' and v.count('sempre') == 1, v
        espera('Sair do jogo', exato=True)
        dedos(d(0, 'U', p))
        continua()
        # Com um controle sem motor na mão, o tablet, que está na mesa, fica quieto; a tela tocada o acorda.
        c = Fisico()
        apaga()
        c.juntos(c.A, c.B, ms=900)
        assert 'sempre' not in [x[1] for x in caderno()], caderno()
        c.desliga()
        ponto(320, 640, .8)
        apaga()
        dedos(d(0, 'D', p), d(500, 'U', p))
        assert 'sempre' in [x[1] for x in caderno()], caderno()
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca('Toque dos botões', exato=True, depois=.8)
        foto('toque-no-jogo')
        toca_rolando('O jogo também treme', exato=True)
        tecla(4, .5)
        continua()
        time.sleep(1.5)
        apaga()
        dedos(d(0, 'D', p), d(600, 'U', p))
        assert [x[1] for x in caderno()] == ['vez', 'vez'], caderno()
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca('Toque dos botões', exato=True, depois=.8)
        toca_rolando('O jogo também treme', exato=True)
        tecla(4, .5)
        sai()
        return r


def sai_do_menu():
    tecla(4, .6)
    sai()
