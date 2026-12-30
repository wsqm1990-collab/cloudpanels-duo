#!/usr/bin/env python3
"""O toque dos botões: o que o motor de vibrar recebe quando um botão desce, volta ou perde o dedo pela borda, em cada
videogame; a força, o clique e o jogo que treme também; e como os botões ficam na tela quando afundam. O motor é de mentira
(tests/android/Motor.java): anota o que lhe pediram."""
import mao
from mao import *
from jogos import SD, Fisico, abre_jogo, agora, anda_no_disco, arquivos, continua, discos, estante, jogando, muda, no_disco, pausa, processo, quadrado, sai, topo
from tranca import comeco

CADERNO = f'/data/data/{PKG}/files/toques.txt'
# No Super Nintendo, em pé, na tela do Tab 3.
CRUZ, A, B, X, Y, L, R, START = (150, 766), (514, 766), (448, 830), (448, 702), (382, 766), (92, 550), (508, 550), (364, 938)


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
    @passo('toque: quem já estava aqui fica sabendo, e já sente na própria novidade', 'toque')
    def _():
        toca('Todos os jogos', exato=True, depois=1.2)
        toca('Pular', exato=True)
        espera('Adicionar jogos')
        fecha()
        f = f'/data/data/{PKG}/shared_prefs/prefs.xml'
        x = sh(f'cat {f}')
        assert '<int name="novidade" value="190"' in x, x[-900:]
        open('/tmp/prefs.xml', 'w').write(x.replace('<int name="novidade" value="190"', '<int name="novidade" value="120"'))
        adb('push', '/tmp/prefs.xml', '/data/local/tmp/prefs.xml')
        sh(f'cat /data/local/tmp/prefs.xml > {f}')
        abre()
        espera('Novo: botões que você sente', 15, exato=True)
        time.sleep(1)
        foto('novidade-toque')
        cruz, _, _ = tira()
        lado, botao = (cruz[0] + 60, cruz[1]), primeiro(4)
        apaga()
        dedos(d(0, 'D', lado), d(260, 'P', lado, botao, i=1), topo=True)
        foto('novidade-toque-apertado')
        dedos(d(0, 'L', lado, botao, i=1), d(400, 'U', lado), topo=True)
        v = [x[2] for x in caderno() if x[1] == 'vez']
        perto(v, 29, 32, 21, 19)  # O direcional e o A do Super Nintendo descem, e depois voltam.
        toca('Escolher como sentir', exato=True, depois=1)
        espera('Vibração', exato=True)
        foto('toque-pagina')
        tecla(4, 1)
        fecha()
        abre()
        for x in ('Novo: as capas verdadeiras', 'Novo: todos os seus jogos do MEGA', 'Novo: botões feitos para cada jogo', 'Novo: você escolhe como andar', 'Novo: tudo vai junto com o seu dedo', 'Novo: um controle montado por você'):  # As novidades seguintes, uma em cada vez.
            espera(x, 15, exato=True)
            assert not acha('Novo: botões que você sente'), textos()[:12]
            toca('Depois', exato=True)
            fecha()
            abre()
        time.sleep(3)
        assert not acha('Novo: '), textos()[:12]
        return f'empurrões de {[x[-1] for x in v]} ms'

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
        nomes, r = {'Nintendinho': (2, 36), 'Super Nintendo': (4, 32), 'Mega Drive': (3, 41), 'Master System': (2, 40), 'Game Gear': (2, 32), 'Game Boy': (2, 32), 'Game Boy Color': (2, 31), 'Game Boy Advance': (2, 29), 'Atari 2600': (1, 49), 'PlayStation': (4, 34)}, []
        for _ in range(10):
            t = textos()
            nome = [n for n in nomes if any(n in (x, getattr(x, 'visto', x)) for x in t)]  # Noutro idioma, "Atari 2600" parece uma data.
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
        perto(empurra(d(0, 'D', (212, 766)), d(300, 'M', (200, 716)), d(600, 'U', (200, 716))), 29, 23, 19)
        # O dedo parado entre dois lados não fica tremendo.
        treme = [d(0, 'D', (212, 766))] + [d(200 + 30 * i, 'M', (205, 766 - 22 - 8 * (i % 2))) for i in range(20)] + [d(900, 'U', (205, 744))]
        n = len(empurra(*treme))
        assert n <= 4, f'{n} empurrões com o dedo quase parado'
        # Do A para o B sem levantar o dedo: outro botão desce, outro empurrão. No meio do caminho está a borda.
        v = empurra(d(0, 'D', A), d(300, 'M', (500, 780)), d(340, 'M', (480, 800)), d(380, 'M', (460, 818)), d(420, 'M', B), d(800, 'U', B))
        assert v[0][-1] == 32 and 32 in [x[-1] for x in v[1:]] and v[-1][-1] == 21, v
        # Dois dedos ao mesmo tempo: um empurrão para cada um.
        v = empurra(d(0, 'D', Y), d(200, 'P', Y, A, i=1), d(600, 'L', Y, A, i=1), d(900, 'U', Y))
        perto(v, 32, 32, 21, 21)
        # Bem rápido, dez vezes por segundo: nenhum se perde.
        v = empurra(*[d(100 * i + (50 if u else 0), 'U' if u else 'D', B) for i in range(20) for u in (0, 1)])
        perto(v, *[32] * 20)
        # Fora dos botões, nada.
        assert not aperta((300, 700), 300)

    @passo('toque: o botão afunda, com a luz em volta, em cada material, em pé e deitado', 'toque')
    def _():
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
            p = (212, 766) if i % 2 else (150, 830)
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

    @passo('toque: quando o jogo treme, o tablet treme também: Game Boy, Game Boy Advance e PlayStation', 'toque')
    def _():
        subprocess.run([sys.executable, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tests', 'jogos', 'treme.py'), '/tmp/treme'], check=True, stdout=subprocess.DEVNULL)
        P = f'{SD}/Jogos/Treme'
        sh(f'mkdir -p {P}')
        cue = open('/tmp/treme/treme.cue').read()
        open('/tmp/treme/x.cue', 'w').write(cue.replace('treme.bin', 'Treme Disco.bin'))
        for de, para in (('treme.gb', 'Treme Bolso.gb'), ('treme.gba', 'Treme Avanco.gba'), ('treme.bin', 'Treme Disco.bin'), ('x.cue', 'Treme Disco.cue')):
            adb('push', f'/tmp/treme/{de}', f'{P}/{para}')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        time.sleep(3)
        espera('Adicionar jogos', 60)
        r = []
        # O A do Game Boy e do Advance; e no PlayStation o ✕, o ○, o △ e o □, com forças diferentes: onde eles estão na tela.
        for nome, botoes in (('Treme Bolso', [((506, 751), [0, 400])]), ('Treme Avanco', [((506, 700), [0, 400])]), ('Treme Disco', [((448, 857), [0, 400]), ((514, 793), [0, 400]), ((448, 730), [25, 60]), ((382, 793), [40, 35])])):
            estante()
            topo()
            abre_jogo(nome)
            time.sleep(2.5)
            for p, padrao in botoes:
                apaga()
                dedos(d(0, 'D', p), d(900, 'U', p))
                v = caderno()
                s = [x for x in v if x[1] == 'sempre']
                q = [x for x in v if x[1] == 'para']
                assert v[0][1] == 'vez' and len(s) == 1 and s[0][2] == padrao and len(q) == 1, (nome, v)
                assert 700 < q[0][0] - s[0][0] < 1200, (nome, v)
                r.append(f'{nome} começou {s[0][0] - v[0][0]} ms depois do botão')
            foto('treme-' + nome.split()[1].lower())
            # Com o jogo parado, nada treme.
            apaga()
            dedos(d(0, 'D', botoes[0][0]))
            time.sleep(.5)
            tecla(4, 1)
            v = [x[1] for x in caderno()]
            assert v[-1] == 'para' and v.count('sempre') == 1, (nome, v)
            espera('Sair do jogo', exato=True)
            dedos(d(0, 'U', botoes[0][0]))
            if nome == 'Treme Bolso':
                continua()
                # Com um controle sem motor na mão, o tablet, que está na mesa, fica quieto; a tela tocada o acorda.
                c = Fisico()
                apaga()
                c.juntos(c.A, c.B, ms=900)
                assert 'sempre' not in [x[1] for x in caderno()], caderno()
                c.desliga()
                ponto(300, 700, .8)
                apaga()
                dedos(d(0, 'D', botoes[0][0]), d(500, 'U', botoes[0][0]))
                assert 'sempre' in [x[1] for x in caderno()], caderno()
                pausa()
            toca('Controle', exato=True, depois=.8)
            if nome == 'Treme Disco':
                # O direcional também mexe o analógico, para o jogo que só ouve ele: neste disco, o quadrado anda o dobro.
                def anda():
                    a = quadrado()
                    dedos(d(0, 'D', (215, 793)), d(300, 'U', (215, 793)))
                    b = quadrado()
                    dedos(d(0, 'D', (85, 793)), d(300, 'U', (85, 793)))
                    return b - a

                tecla(4, .5)
                continua()
                um = anda()
                pausa()
                toca('Controle', exato=True, depois=.8)
                toca_rolando('Direcional', exato=True, depois=1)  # Sem o analógico na tela.
                toca_rolando('O direcional vale como analógico', exato=True)
                foto('direcional-como-analogico')
                tecla(4, .5)
                continua()
                time.sleep(1.5)
                dois = anda()
                assert um > 40 and 1.5 < dois / um < 2.5, (um, dois)
                r.append(f'com o analógico o quadrado andou {dois}, e sem ele {um}')
                pausa()
                toca('Controle', exato=True, depois=.8)
                toca_rolando('O direcional vale como analógico', exato=True)
                toca_rolando('Controle DualShock', exato=True)
                foto('treme-so-neste-jogo')
                tecla(4, .5)
                continua()
                time.sleep(1.5)
                apaga()
                dedos(d(0, 'D', botoes[0][0]), d(600, 'U', botoes[0][0]))
                assert 'sempre' not in [x[1] for x in caderno()], caderno()
                pausa()
                toca('Controle', exato=True, depois=.8)
                toca_rolando('Controle DualShock', exato=True)
                tecla(4, .5)
                toca('Controle', exato=True, depois=.8)
            toca('Toque dos botões', exato=True, depois=.8)
            foto('toque-no-jogo-' + nome.split()[1].lower())
            toca_rolando('O jogo também treme', exato=True)
            tecla(4, .5)
            continua()
            time.sleep(1.5)
            apaga()
            dedos(d(0, 'D', botoes[0][0]), d(600, 'U', botoes[0][0]))
            assert [x[1] for x in caderno()] == ['vez', 'vez'], (nome, caderno())
            pausa()
            toca('Controle', exato=True, depois=.8)
            toca('Toque dos botões', exato=True, depois=.8)
            toca_rolando('O jogo também treme', exato=True)
            tecla(4, .5)
            sai()
        return '; '.join(r)


    @passo('toque: o analógico do PlayStation: um jogo que o liga sozinho, e outro que só o ouve com o botão ANALOG', 'toque')
    def _():
        discos()
        P = f'{SD}/Jogos/Anda'
        sh(f'mkdir -p {P}')
        for quem, nome in (('novo', 'Anda Sozinho'), ('velho', 'Anda Antigo')):
            open('/tmp/ps1/x.cue', 'w').write(open(f'/tmp/ps1/anda-{quem}.cue').read().replace(f'anda-{quem}.bin', nome + '.bin'))
            adb('push', f'/tmp/ps1/anda-{quem}.bin', f"{P}/{nome}.bin")
            adb('push', '/tmp/ps1/x.cue', f"{P}/{nome}.cue")
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        time.sleep(3)
        espera('Adicionar jogos', 60)
        # Em pé, no controle do videogame: o direcional grande, e o analógico mais abaixo, como no controle de verdade.
        DIRECIONAL, METADE, ANALOGICO, RAIO = (141, 794), 104, (274, 898), 61
        topo()
        abre_jogo('Anda Sozinho')
        time.sleep(2.5)
        foto('analogico-em-pe')
        r = [anda_no_disco(ANALOGICO, RAIO, DIRECIONAL, METADE)]
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca_rolando('Os dois', exato=True, depois=.8)
        foto('analogico-escolha')
        acha_rolando('Este jogo usa o analógico')
        foto('analogico-pagina')
        assert not acha('Ligar o analógico', exato=True), textos()[:40]
        tecla(4, .5)
        continua()
        # Um controle de verdade: a alavanca dele também anda pouco e muito, e não aperta o direcional.
        antes, onde = no_disco()[1], []
        for x in ('0.4', '1', '0.05'):
            sh(f"am broadcast -a duo.eixos --es p '{x} 0 0 0'")
            time.sleep(.6)
            onde.append(no_disco())
        assert 185 < onde[0][0][0] < onde[1][0][0] - 25 and abs(onde[2][0][0] - 167) < 4 and all(x[1] == antes for x in onde), (antes, onde)
        r.append(f'com um controle de verdade, {[x[0][0] for x in onde]}')
        ponto(300, 620, .8)  # O primeiro toque traz de volta os botões da tela.
        gira(1)
        time.sleep(1)
        ponto(700, 200, .8)
        foto('analogico-deitado')
        gira(0)
        sai()
        # O antigo não conhece esse controle: o analógico da tela vale como direcional, até ele ligar o ANALOG.
        topo()
        abre_jogo('Anda Antigo')
        time.sleep(2.5)
        a = no_disco()
        dedos(d(0, 'D', ANALOGICO), d(60, 'M', (ANALOGICO[0] + 40, ANALOGICO[1])), d(400, 'U', (ANALOGICO[0] + 40, ANALOGICO[1])))
        b = no_disco()
        assert not a[2] and not b[2] and a[0] == b[0] and a[1] != b[1], (a, b)
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca_rolando('Ligar o analógico', exato=True, depois=1.2)
        foto('analogico-ligar')
        tecla(4, .5)
        continua()
        time.sleep(2)
        r.append('no antigo, ' + anda_no_disco(ANALOGICO, RAIO, DIRECIONAL, METADE))
        sai()
        # De volta, ele continua ligado.
        topo()
        abre_jogo('Anda Antigo')
        time.sleep(3.5)
        assert no_disco()[2], 'o ANALOG não ficou ligado'
        sai()
        return '; '.join(r)


def sai_do_menu():
    tecla(4, .6)
    sai()
