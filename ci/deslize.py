#!/usr/bin/env python3
"""O controle por deslize: a página de escolher, com o lugar de experimentar; os dedos na tela, em cada videogame, em pé, deitado e em cada
visual; o que cada jogo lê, por programas feitos para isso (tests/jogos/fitas.py), que desenham na tela os botões de cada quadro; e o que
não pode mudar: sem ele escolher, e nos outros jogos, o controle é o de sempre."""
import html
from PIL import Image
import mao
from mao import *
from jogos import SD, Fisico, abre_jogo, estante, estilo, jogando, na_estante, pausa, processo, sai
from retro import AQUI, CENAS, lado, vai_a

sys.path.insert(0, f'{AQUI}/../tests/jogos')
import fitas

BASE = {'mame-pe': 'k0', 'mame-pe-alto': 'k0'}
FOTOS = f'{SD}/Pictures/CLOUDE OS'
# O nome na estante, o videogame, o cenário, como se lê a fita, e a base, o de cima, o da esquerda e outro qualquer.
FITAS = {
    'gba': ('Fita Avanco', 'Game Boy Advance', 'gba-pe', 'gba', 'ARLB'),
    'snes': ('Fita Super', 'Super Nintendo', 'snes-pe', 'snes', 'BRAY'),
    'md3': ('Fita Mega Tres', 'Mega Drive', 'md3-pe', 'md3', 'BCA '),
    'md6': ('Fita Mega Seis', 'Mega Drive', 'md6-pe', 'md6', 'BCAX'),
    'mame4': ('Block Out', 'Fliperama', 'mame-pe', 'blockout', '1234'),
    'mame2': ('Scramble', 'Fliperama', 'mame-pe-alto', 'scramble', '12  '),
}


def d(ms, acao, *onde, i=0):
    return (round(ms * LENTO), acao, i, [(n, x, y, 16) for n, (x, y) in enumerate(onde)])


def anda(cena):
    """O meio do botão que fica apertado, e quanto o dedo anda, com folga, para o outro entrar."""
    c = CENAS[cena]
    k = BASE.get(cena, 'k1')
    return c[k], round(max(22, min(62, c[k + ':largo'] * .45)) * 1.25)


def atalho(cena):
    """A vaga da foto do controle em que o atalho fica: a mais perto do botão, do lado direito, e de preferência fora de onde o polegar desliza."""
    (x, y), _ = anda(cena)

    def conta(v):
        dx, dy = v[0] - x, v[1] - y
        return math.hypot(dx, dy) + (90 if dx < 0 and abs(dy) < 52 or dy < 0 and abs(dx) < 52 else 45 if dx < 0 and dy < 0 else 0)
    return min((v for v in CENAS[cena]['vagas'] if v[0] >= CENAS[cena]['w'] / 2), key=conta)


def no_jogo(s=40):
    """O jogo está correndo. Sem olhar para a imagem: a fita é quase toda escura."""
    fim = time.time() + s * LENTO
    t = []
    while time.time() < fim:
        t = textos_ja()
        assert 'Este jogo não abriu' not in t, 'o motor recusou o jogo'
        if processo() and any(JOGO.match(x) for x in t) and 'Sair do jogo' not in t:
            return t
        time.sleep(.4)
    raise AssertionError(f'o jogo não apareceu: {t[:20]}')


def abre_fita(qual):
    nome, videogame = FITAS[qual][:2]
    vai_a(videogame)
    p = na_estante(nome)
    ponto(p[0], (p[3] + p[5]) // 2 if p[5] - p[3] > 100 else p[1] - 80, 1)
    no_jogo(60)
    time.sleep(11 if videogame == 'Fliperama' else 1.5)  # A máquina mostra primeiro os avisos dela.


def volta():
    toca('Continuar', exato=True, depois=.6)
    no_jogo()
    time.sleep(.5)


def no_controle():
    pausa()
    toca('Controle', exato=True, depois=.9)


def guardado():
    """O que ficou guardado do deslize, por jogo e por controle."""
    x = sh(f'cat /data/data/{PKG}/shared_prefs/controles.xml')
    return {k[8:]: html.unescape(v) for k, v in re.findall(r'<string name="(deslize-[^"]+)">([^<]*)</string>', x)}


def liga(com_atalho=True):
    """Do menu do jogo até salvar, pelas telas."""
    no_controle()
    toca('Controle por deslize', exato=True, depois=1)
    espera('Salvar neste jogo', exato=True)
    if com_atalho:
        toca_rolando('Um botão que aperta dois', exato=True, depois=.8)
        espera('fica na tela, perto do polegar direito')
    toca('Salvar neste jogo', exato=True, depois=.8)
    no_jogo()
    time.sleep(.5)


def fita(sistema):
    """Para o jogo, tira a foto dele pelo menu, e lê nela o que o programa recebeu, quadro por quadro."""
    pausa()
    sh(f"rm -r '{FOTOS}'")
    toca('Foto', exato=True, depois=.5)
    espera('Foto guardada')
    sh(f"cat '{FOTOS}'/*.png > /data/local/tmp/fita.png")
    adb('pull', '/data/local/tmp/fita.png', '/tmp/fita.png')
    tecla(4, .7)
    return fitas.resumo(fitas.le(Image.open('/tmp/fita.png'), sistema))


def veio(sistema, *quer, folga=2):
    """As últimas coisas que o jogo leu são estas, por esta ordem, e mais nada pelo meio."""
    r = fita(sistema)
    fim = r[-len(quer):]
    assert [x[0] for x in fim] == list(quer), f'{sistema}: o jogo leu {r[-len(quer) - 8:]}, e era para ser {quer}'
    assert all(n >= folga for _, n in fim[1:-1]), f'{sistema}: durou pouco: {fim}'
    return fim


def curva(cena, t=0):
    """Com o direcional para a direita: a base, para cima, e duas vezes para a esquerda. Em dois segundos."""
    p, q = anda(cena)
    a, cima, esq = lado(cena, 'dir'), (p[0], p[1] - q), (p[0] - q, p[1])
    return [d(t, 'D', a), d(t + 200, 'P', a, p, i=1), d(t + 420, 'M', a, cima), d(t + 640, 'M', a, p), d(t + 860, 'M', a, esq), d(t + 1080, 'M', a, p),
            d(t + 1300, 'M', a, esq), d(t + 1520, 'M', a, p), d(t + 1740, 'L', a, p, i=1), d(t + 1960, 'U', a)]


def passos(passo):
    @passo('deslize: a página: a marca de novo, o clássico no começo, experimentar, cancelar e salvar', 'deslize')
    def _():
        vai_a('Super Nintendo')
        abre_jogo('Horizontal Shooter')
        time.sleep(1.5)
        pausa()
        assert acha('NOVO', exato=True), textos()
        foto('menu-novo')
        toca('Controle', exato=True, depois=.9)
        assert acha('Modo de toque', exato=True) and acha('Clássico', exato=True) and not acha('Ajustar o deslize'), textos()
        assert not guardado(), guardado()
        foto('modo-classico')
        toca('Controle por deslize', exato=True, depois=1)
        espera('Salvar neste jogo', exato=True)
        for i in range(5):
            foto(f'editor-{i + 1}')
            time.sleep(.35)
        # Experimentar ali: a base, para cima, para a esquerda, e solta. O jogo está parado atrás.
        p = espera('Lugar para experimentar', exato=True)
        x, y = p[4] - 88, p[5] - 74
        lido = []
        for passo_ in (d(0, 'D', (x, y)), d(0, 'M', (x, y - 60)), d(0, 'M', (x - 60, y)), d(0, 'M', (x - 60, y - 58)), d(0, 'M', (x, y)), d(0, 'M', (x + 70, y))):
            dedos(passo_)
            lido += [t[9:] for t in textos_ja() if t.startswith('No jogo: ')]
        foto('experimentar')
        dedos(d(0, 'U', (x + 70, y)))
        assert lido == ['B', 'B + R', 'B + A', 'B + A', 'B', 'B'], lido
        toca('Cancelar', exato=True, depois=.8)
        assert not guardado() and not acha('Ajustar o deslize'), 'cancelar guardou alguma coisa'
        toca('Controle por deslize', exato=True, depois=1)
        rola()
        foto('editor-meio')
        rola()
        foto('editor-fim')
        toca('Salvar neste jogo', exato=True, depois=.5)
        foto('ligado')
        g = guardado()
        assert len(g) == 1, g
        o = json.loads(list(g.values())[0])
        assert {k: o[k] for k in ('version', 'system', 'player', 'device', 'touchMode', 'base', 'extra', 'shortcut', 'sensitivity', 'haptics')} == {
            'version': 1, 'system': 'snes', 'player': 1, 'device': 'snes-pad', 'touchMode': 'slide', 'base': 'B', 'extra': {'up': 'R', 'left': 'A'}, 'shortcut': [], 'sensitivity': 'normal', 'haptics': False}, o
        time.sleep(3)
        pausa()
        assert not acha('NOVO', exato=True), 'a marca de novo ficou'
        volta()

    @passo('deslize: jogando: a base, para cima, para a esquerda e o atalho', 'deslize')
    def _():
        p, q = anda('snes-pe')
        cima, esq = (p[0], p[1] - q), (p[0] - q, p[1])
        foto('jogo-parado')
        dedos(d(0, 'D', p))
        foto('jogo-base')
        dedos(d(0, 'M', cima))
        foto('jogo-cima')
        dedos(d(0, 'M', esq))
        foto('jogo-esquerda')
        dedos(d(0, 'U', esq))
        no_controle()
        foto('modo-deslize')
        toca('Ajustar o deslize', exato=True, depois=1)
        tecla(4, .8)  # Voltar é o mesmo que cancelar, e leva à página de onde ele veio.
        espera('Modo de toque', exato=True)
        tecla(4, .6)
        volta()

    @passo('deslize: a página: outra base, sem função, inverter, o nome, o atalho, a sensibilidade e a vibração', 'deslize')
    def _():
        no_controle()
        toca('Ajustar o deslize', exato=True, depois=1)

        def linha(parte):
            """Os botões de uma das partes da página: o nome e onde está cada um."""
            r = tela()
            y = acha(parte, r)[1]
            l = {}
            for e in r.iter('node'):
                n = e.get('text') or ''
                x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
                if (len(n) == 1 or n == 'Sem função') and y < (y1 + y2) / 2 < y + 90:
                    l['Sem função' if n == 'Sem função' else str(n)] = ((x1 + x2) // 2, (y1 + y2) // 2)
            return l

        assert ''.join(linha('Fica apertado: B')) == 'ABLRXY', linha('Fica apertado: B')
        ponto(*linha('Fica apertado: B')['R'], .6)  # R era o de cima: os dois trocam de lugar.
        assert acha('Fica apertado: R', exato=True) and acha('Deslizar para cima: R + B', exato=True), textos()
        # O R é curvo, em volta do canto do controle: as setas saem do meio da curva.
        toca('Salvar neste jogo', exato=True, depois=4)
        dedos(d(0, 'D', (497, 578)), d(300, 'M', (497, 520)))
        foto('base-curva')
        dedos(d(0, 'U', (497, 520)))
        no_controle()
        toca('Ajustar o deslize', exato=True, depois=1)
        ponto(*linha('Fica apertado: R')['B'], .6)
        ponto(*linha('Deslizar para a esquerda: B + A')['Sem função'], .6)
        assert acha('Deslizar para a esquerda', exato=True), textos()
        toca('Inverter: o de cima vai para a esquerda', exato=True)
        assert acha('Deslizar para cima', exato=True) and acha('Deslizar para a esquerda: B + R', exato=True), textos()
        ponto(*linha('Deslizar para cima')['Y'], .6)
        assert acha('Deslizar para cima: B + Y', exato=True), textos()
        toca('O que ele faz?', exato=True, depois=1)
        foto('editor-nome')
        escreve('Turbo')
        toca('Salvar', exato=True, depois=1)
        assert acha('Turbo', exato=True), textos()
        foto('editor-com-nome')
        toca_rolando('Um botão que aperta dois', exato=True)
        espera('B + Y fica na tela, perto do polegar direito')
        foto('editor-atalho')
        toca_rolando('Alta', exato=True)
        toca_rolando('Vibrar quando troca', exato=True)
        foto('editor-tudo')
        toca('Salvar neste jogo', exato=True, depois=4)
        o = json.loads(list(guardado().values())[0])
        assert (o['base'], o['extra'], o['shortcut'], o['sensitivity'], o['haptics'], o['labels']['base']) == ('B', {'up': 'Y', 'left': 'R'}, ['B', 'Y'], 'high', True, 'Turbo'), o
        # A vibração de quando o polegar chega a outro botão: uma curta por entrada, e nada na volta ao centro.
        from toque import apaga, caderno
        p, q = anda('snes-pe')
        cima = (p[0], p[1] - q)
        apaga()
        dedos(d(0, 'D', p), d(400, 'M', cima), d(700, 'M', (p[0], cima[1] - 6)), d(1000, 'M', p), d(1300, 'M', cima), d(1700, 'U', cima))
        v = [(t[2][-1]) for t in caderno() if t[1] == 'vez']
        assert len(v) == 4 and v[1] == v[2] < v[0], v
        foto('jogo-atalho')
        a = atalho('snes-pe')
        dedos(d(0, 'D', a))
        foto('jogo-atalho-apertado')
        dedos(d(0, 'U', a))
        dedos(d(0, 'D', p), d(300, 'M', cima))
        foto('jogo-com-nome')
        dedos(d(0, 'U', cima))
        # O nome sai, o que ele escolheu de novo volta.
        no_controle()
        toca('Ajustar o deslize', exato=True, depois=1)
        toca('Turbo', exato=True, depois=1)
        toca('Tirar o nome', exato=True, depois=1)
        assert not acha('Turbo', exato=True), textos()
        toca('Cancelar', exato=True, depois=.8)
        assert json.loads(list(guardado().values())[0]) == o, 'cancelar mudou o que estava guardado'
        # Clássico e de volta, sem passar pela página.
        toca('Clássico', exato=True, depois=.8)
        assert json.loads(list(guardado().values())[0])['touchMode'] == 'classic' and acha('Ajustar o deslize', exato=True), textos()
        foto('modo-classico-guardado')
        toca('Controle por deslize', exato=True, depois=.8)
        assert json.loads(list(guardado().values())[0]) == o, guardado()
        tecla(4, .6)
        volta()

    @passo('deslize: deitado, e nos outros visuais', 'deslize')
    def _():
        gira(1)
        jogando()
        foto('deitado')
        no_controle()
        foto('deitado-controle')
        toca('Ajustar o deslize', exato=True, depois=1)
        foto('deitado-editor')
        toca('Cancelar', exato=True, depois=.8)
        tecla(4, .6)
        volta()
        gira(0)
        jogando()
        for nome in ('Do CLOUDE OS', 'Só o jogo'):
            estilo(nome)
            time.sleep(3)
            foto('visual-' + re.sub(r'\W+', '-', nome.lower()))
            gira(1)
            jogando()
            foto('visual-deitado-' + re.sub(r'\W+', '-', nome.lower()))
            gira(0)
            jogando()
        estilo('Como era')
        no_controle()
        toca('Ajustar o deslize', exato=True, depois=1)
        toca_rolando('Restaurar padrão deste jogo', exato=True, depois=.8)
        foto('restaurar')
        toca('Restaurar', exato=True, depois=1)
        assert not guardado() and acha('Clássico', exato=True) and not acha('Ajustar o deslize'), guardado()
        tecla(4, .6)
        volta()
        sai()

    @passo('deslize: as fitas chegam à estante', 'deslize')
    def _():
        fitas.jogos('/tmp/fitas')
        from fliperama import main as fliperama
        fliperama('/tmp/flip')
        sh(f'mkdir -p {SD}/Jogos/Fita {SD}/Jogos/mame')
        for de, para in (('fita.gba', 'Fita Avanco.gba'), ('fita.sfc', 'Fita Super.sfc'), ('fita3.md', 'Fita Mega Tres.md'), ('fita6.md', 'Fita Mega Seis.md')):
            adb('push', f'/tmp/fitas/{de}', f'{SD}/Jogos/Fita/{para}')
        for f in ('/tmp/fitas/blockout.zip', '/tmp/fitas/scramble.zip', '/tmp/flip/pacman.zip', '/tmp/flip/puckman.zip'):
            adb('push', f, f'{SD}/Jogos/mame/{os.path.basename(f)}')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        time.sleep(4)
        espera('Adicionar jogos', 60)

    for qual, (nome, videogame, cena, sistema, letras) in FITAS.items():
        @passo(f'deslize: {nome}: o que o jogo lê, no clássico e no deslize', 'deslize')
        def _(qual=qual, cena=cena, sistema=sistema, letras=letras):
            abre_fita(qual)
            b, c, e, outro = letras
            p, q = anda(cena)
            cima, esq, diagonal = (p[0], p[1] - q), (p[0] - q, p[1]), (p[0] - q, p[1] - q)
            # No clássico, que é como todo jogo começa: a base entra, e deslizar não soma nada a ela.
            dedos(d(0, 'D', p), d(300, 'M', (p[0], p[1] - 3)), d(600, 'U', p))
            veio(sistema, '', b, '')
            volta()
            liga()
            sozinho = lambda *l: '+'.join(sorted(x for x in l if x.strip()))
            com = lambda x: sozinho(b, x)
            # A curva com o salto, e dois itens seguidos: a base nunca se solta, e a direção segue até o fim.
            dedos(*curva(cena))
            foto(f'fita-{qual}')
            item = [com(e) + ' d', b + ' d'] * 2 if e.strip() else []
            r = veio(sistema, '', 'd', b + ' d', com(c) + ' d', b + ' d', *item, 'd', '')
            volta()
            # O poder carregado, a diagonal que não decide, e de um lado para o outro sem passar pelo centro.
            filme = [d(0, 'D', p), d(250, 'M', cima), d(1050, 'M', diagonal), d(1300, 'M', esq), d(1550, 'M', diagonal), d(1800, 'M', cima), d(2050, 'M', p), d(2300, 'U', p)]
            dedos(*filme)
            veio(sistema, '', b, com(c), *([com(e), com(c)] if e.strip() else [b, com(c)]), b, '')
            volta()
            # O atalho: os dois de uma vez, na primeira leitura; e, com o dedo a passear, só os dois.
            a = atalho(cena)
            dedos(d(0, 'D', a), d(300, 'M', (a[0] - 60, a[1] - 50)), d(600, 'M', p), d(900, 'U', p), d(1200, 'D', p), d(1280, 'U', p))
            veio(sistema, '', com(c), '', b, '', folga=1)
            foto_ = f'{len(r)} mudanças, {sum(n for _, n in r)} quadros'
            volta()
            sai()
            return foto_

    @passo('deslize: nada fica preso: a pausa, a tela que vira, e outro aplicativo por cima', 'deslize')
    def _():
        abre_fita('snes')
        p, q = anda('snes-pe')
        cima, esq = (p[0], p[1] - q), (p[0] - q, p[1])
        # O dedo fica na tela enquanto o jogo para e continua: só um toque novo volta a valer.
        dedos(d(0, 'D', p), d(250, 'M', cima))
        tecla(4, 1)
        espera('Sair do jogo', exato=True)
        tecla(4, 1)
        no_jogo()
        dedos(d(0, 'M', p), d(200, 'M', esq), d(500, 'M', cima), d(900, 'U', cima))
        dedos(d(0, 'D', p), d(300, 'M', esq), d(600, 'U', esq))
        veio('snes', '', 'B', 'B+R', '', 'B', 'A+B', '')
        volta()
        # A tela vira com o dedo nela.
        dedos(d(0, 'D', p), d(250, 'M', cima))
        gira(1)
        no_jogo()
        dedos(d(0, 'M', p), d(300, 'M', cima), d(600, 'U', cima))
        gira(0)
        no_jogo()
        dedos(d(0, 'D', p), d(300, 'U', p))
        veio('snes', '', 'B', 'B+R', '', 'B', '')
        volta()
        # Outro aplicativo por cima, com o dedo na tela.
        dedos(d(0, 'D', p), d(250, 'M', esq))
        tecla(3, 2)
        sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk')
        time.sleep(2)
        t = textos_ja()
        if 'Sair do jogo' in t:
            volta()
        elif not processo() or not any(JOGO.match(x) for x in t):
            abre_fita('snes')
        dedos(d(0, 'M', cima), d(200, 'U', cima))
        dedos(d(0, 'D', p), d(400, 'U', p))
        veio('snes', '', 'B', '')
        volta()

    @passo('deslize: o controle de verdade e a tela ao mesmo tempo', 'deslize')
    def _():
        p, q = anda('snes-pe')
        cima = (p[0], p[1] - q)
        c = Fisico()

        def de_verdade(b, ms):
            """Aperta no controle, por este tempo, sem esperar por ele."""
            if c.ligado:
                c.manda(f'k {b} 1', f'z {ms}', f'k {b} 0')
            else:
                c.teclas([Fisico.NOMES[b]], ms)

        # O dedo aperta a base; o controle aperta a mesma; o dedo sai, e ela continua até o controle a soltar.
        dedos(d(0, 'D', p))
        de_verdade(Fisico.A, 2600)
        time.sleep(.6)
        dedos(d(0, 'U', p))
        time.sleep(3)
        r = veio('snes', '', 'B', '')
        volta()
        # O dedo no deslize e o controle na base: sai o que é do dedo, e fica o que é do controle.
        dedos(d(0, 'D', p), d(200, 'M', cima))
        de_verdade(Fisico.A, 2600)
        time.sleep(.6)
        dedos(d(0, 'U', cima))
        time.sleep(3)
        veio('snes', '', 'B', 'B+R', 'B', '')
        toca('Controle', exato=True, depois=.9)
        toca_rolando('Só o jogo', exato=True, depois=1)
        tecla(4, .6)
        volta()
        # Só com o jogo na tela, os botões somem quando ele pega no controle: o dedo que já estava num deles ainda é ouvido.
        ponto(300, 640, .8)  # Ele estava com o controle na mão: o primeiro toque só traz os botões de volta.
        p = (448, 830)
        dedos(d(0, 'D', p))
        de_verdade(Fisico.R1, 2600)
        time.sleep(.6)
        dedos(d(0, 'U', p))
        time.sleep(3)
        veio('snes', '', 'B', 'B+R', 'R', '')
        toca('Controle', exato=True, depois=.9)
        toca_rolando('Como era', exato=True, depois=1)
        tecla(4, .6)
        c.desliga()
        volta()
        sai()
        return f'{r[1][1]} quadros seguidos, ' + ('controle de verdade' if c.ligado else 'teclas de outro aparelho')

    @passo('deslize: fechar e abrir, os outros jogos, e o Mega Drive com três e com seis botões', 'deslize')
    def _():
        antes = guardado()
        assert len(antes) == 6, antes.keys()
        fecha()
        abre_fita('snes')
        dedos(*curva('snes-pe'))
        veio('snes', '', 'd', 'B d', 'B+R d', 'B d', 'A+B d', 'B d', 'A+B d', 'B d', 'd', '')
        toca('Controle', exato=True, depois=.9)
        toca('Ajustar o deslize', exato=True, depois=1)
        toca_rolando('Restaurar padrão deste jogo', exato=True, depois=.8)
        toca('Restaurar', exato=True, depois=1)
        depois = guardado()
        assert len(depois) == 5 and all(antes[k] == v for k, v in depois.items()), 'restaurar mexeu nos outros'
        tecla(4, .6)
        volta()
        # De volta ao clássico: deslizar para cima não soma o R.
        p, q = anda('snes-pe')
        dedos(d(0, 'D', p), d(300, 'M', (p[0], p[1] - 3)), d(600, 'U', p))
        assert [x[0] for x in fita('snes')[-3:]] == ['', 'B', ''], 'o clássico'
        volta()
        sai()
        # Um jogo em que ele nunca escolheu nada continua no clássico.
        vai_a('Super Nintendo')
        abre_jogo('Horizontal Shooter')
        no_controle()
        assert acha('Clássico', exato=True) and not acha('Ajustar o deslize'), textos()
        tecla(4, .6)
        volta()
        sai()
        # O de seis botões vira de três: o que serve num serve no outro.
        abre_fita('md6')
        no_controle()
        toca_rolando('Seis botões', exato=True, depois=1)
        tecla(4, .6)
        volta()
        foto('md6-com-tres')
        dedos(*curva('md3-pe'))
        r = fita('md6')
        assert [x[0] for x in r[-11:]] == ['', 'd', 'B d', 'B+C d', 'B d', 'A+B d', 'B d', 'A+B d', 'B d', 'd', ''], r[-14:]
        toca('Controle', exato=True, depois=.9)
        toca_rolando('Seis botões', exato=True, depois=1)
        tecla(4, .6)
        volta()
        sai()

    @passo('deslize: um jogo sem botões explica por que fica no clássico', 'deslize')
    def _():
        vai_a('Fliperama')
        p = na_estante('Pac-Man')
        ponto(p[0], p[1] - 90, 1)
        no_jogo(60)
        time.sleep(3)
        no_controle()
        espera('Este jogo só usa a alavanca')
        assert not acha('Controle por deslize', exato=True), textos()
        foto('sem-botoes')
        tecla(4, .6)
        toca('Ajuda', exato=True, depois=.8)
        acha_rolando('Dois botões com um polegar', exato=True)
        foto('ajuda')
        tecla(4, .6)
        volta()
        sai()
