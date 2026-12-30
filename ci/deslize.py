#!/usr/bin/env python3
"""O controle por deslize: a página de escolher, com o lugar de experimentar; os dedos na tela, em cada videogame, em pé, deitado e em cada
visual; o que o jogo recebe, quadro por quadro; e o que não pode mudar: sem ele escolher, e nos outros jogos, o controle é o de sempre."""
import mao
from mao import *
from jogos import Fisico, abre_jogo, agora, continua, estante, estilo, jogando, muda, pausa, sai, topo
from retro import CENAS, fliperamas, lado, vai_a

BASE = {'snes-pe': 'k1', 'md3-pe': 'k1', 'md6-pe': 'k1', 'gba-pe': 'k1', 'mame-pe': 'k0'}


def d(ms, acao, *onde, i=0):
    return (ms, acao, i, [(n, x, y, 16) for n, (x, y) in enumerate(onde)])


def anda(cena, base=None):
    """O meio do botão que fica apertado, e quanto o dedo anda, com folga, para o outro entrar."""
    c = CENAS[cena]
    k = base or BASE[cena]
    return c[k], round(max(22, min(62, c[k + ':largo'] * .45)) * 1.25)


def atalho(cena, base=None):
    """A vaga da foto do controle em que o atalho fica: a mais perto do botão, do lado direito."""
    (x, y), _ = anda(cena, base)
    largura = CENAS[cena]['w']
    return min((v for v in CENAS[cena]['vagas'] if v[0] >= largura / 2), key=lambda v: math.hypot(v[0] - x, v[1] - y))


def no_controle():
    pausa()
    toca('Controle', exato=True, depois=.9)


def passos(passo):
    @passo('deslize: a página: a marca de novo, o começo, experimentar e salvar', 'deslize')
    def _():
        vai_a('Super Nintendo')
        abre_jogo('Horizontal Shooter')
        time.sleep(1.5)
        pausa()
        assert acha('NOVO', exato=True), textos()
        foto('menu-novo')
        toca('Controle', exato=True, depois=.9)
        assert acha('Modo de toque', exato=True) and acha('Clássico', exato=True), textos()
        foto('modo-classico')
        toca('Controle por deslize', exato=True, depois=1)
        espera('Salvar neste jogo', exato=True)
        for i in range(5):
            foto(f'editor-{i + 1}')
            time.sleep(.35)
        rola()
        foto('editor-meio')
        rola()
        foto('editor-fim')
        toca('Salvar neste jogo', exato=True, depois=.5)
        foto('ligado')
        time.sleep(3)

    @passo('deslize: jogando: a base, para cima, para a esquerda e o atalho', 'deslize')
    def _():
        (x, y), q = anda('snes-pe')
        foto('jogo-parado')
        dedos(d(0, 'D', (x, y)))
        foto('jogo-base')
        dedos(d(0, 'M', (x, y - q)))
        foto('jogo-cima')
        dedos(d(0, 'M', (x - q, y)))
        foto('jogo-esquerda')
        dedos(d(0, 'U', (x - q, y)))
        no_controle()
        foto('modo-deslize')
        toca('Ajustar o deslize', exato=True, depois=1)
        toca_rolando('Um botão que aperta dois', exato=True, depois=.8)
        foto('editor-atalho')
        toca('Salvar neste jogo', exato=True, depois=4)
        foto('jogo-atalho')
        v = atalho('snes-pe')
        dedos(d(0, 'D', v))
        foto('jogo-atalho-apertado')
        dedos(d(0, 'U', v))
        gira(1)
        jogando()
        foto('deitado')
        gira(0)
        jogando()

    @passo('deslize: os outros visuais', 'deslize')
    def _():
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
        sai()

    @passo('deslize: Mega Drive, Game Boy Advance e fliperama', 'deslize')
    def _():
        fliperamas()
        for videogame, jogo, cena in (('Mega Drive', 'Miniplanets', 'md3-pe'), ('Game Boy Advance', 'The Hat Chooses the Wizard', 'gba-pe')):
            vai_a(videogame)
            abre_jogo(jogo)
            time.sleep(1.5)
            no_controle()
            toca('Controle por deslize', exato=True, depois=1.2)
            foto('editor-' + cena)
            toca('Salvar neste jogo', exato=True, depois=4)
            (x, y), q = anda(cena)
            dedos(d(0, 'D', (x, y)), d(300, 'M', (x, y - q)))
            foto('jogo-' + cena)
            dedos(d(0, 'U', (x, y - q)))
            gira(1)
            jogando()
            foto('deitado-' + cena)
            gira(0)
            jogando()
            sai()
