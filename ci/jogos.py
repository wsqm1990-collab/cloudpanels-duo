#!/usr/bin/env python3
"""Jogar: a estante, os jogos livres nos seis motores, os botões na tela, o menu, salvar, voltar no tempo, girar e voltar."""
from PIL import Image
from mao import *

LIVRES = ['2048 2600', 'Data Storm', "Dragon's Castle", 'Horizontal Shooter', 'Miniplanets', 'Old Towers', 'Ralph 4', 'Renegade Rush', 'Shock Lobster', 'Super Tilt Bro', 'The Hat Chooses the Wizard', 'Tobu Tobu Girl Deluxe']


def estante():
    """Na estante, no alto, com todos."""
    fecha()
    sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:0')
    abre()
    espera('Desenhar', exato=True)
    toca('Todos os jogos', exato=True, depois=1.2)
    espera('Adicionar jogos')


def processo(fim):
    return [l.split()[1] for l in sh('ps').split('\n') if l.split() and l.split()[-1] == PKG + fim]


def jogando(s=30):
    """O jogo abriu: os botões estão na tela, e o aviso de que está ligando saiu."""
    fim = time.time() + s * LENTO
    while time.time() < fim:
        t = textos_ja()
        if any(x.startswith('Controle: direcional') for x in t) and not any(x in ('Este jogo não abriu',) for x in t) and processo(':jogo'):
            f = '/tmp/agora.png'
            sh('screencap -p /data/local/tmp/f.png')
            adb('pull', '/data/local/tmp/f.png', f)
            if cores(f, (40, 60, 560, 420)) > 3:
                return
        assert 'Este jogo não abriu' not in t, 'o motor recusou o jogo'
        time.sleep(.5)
    raise AssertionError(f'o jogo não apareceu: {textos_ja()[:20]}')


def cores(f, caixa):
    im = Image.open(f).convert('RGB').crop(caixa)
    return len(im.resize((im.width // 4, im.height // 4), Image.NEAREST).getcolors(1 << 20) or [])


def abre_jogo(nome):
    p = acha_rolando(nome, 6, exato=True)
    ponto(p[0], p[1] - 90 if p[3] > 200 else p[1], .5)
    jogando()


def passos(passo):
    @passo('jogar: na primeira vez, a lição em quatro páginas', 'jogos')
    def _():
        espera('Desenhar', exato=True)
        time.sleep(2)
        foto('inicio-com-jogar')
        toca('Jogar', exato=True, depois=1.5)
        espera('Os videogames da sua infância')
        time.sleep(2)
        for i in range(4):
            foto(f'jogar-licao-{i + 1}')
            if i == 1:
                time.sleep(1.8)
                foto('jogar-licao-2-deitado')
            if i < 3:
                toca('Avançar', exato=True, depois=2.2)
        toca('Jogar', exato=True, depois=1.5)
        espera('Escolha um cartucho')
        foto('jogar-estante')

    @passo('jogar: os doze jogos livres estão na estante, com a tela de abertura de cada um', 'jogos')
    def _():
        fim = time.time() + 240 * LENTO
        while time.time() < fim:
            n = len([l for l in sh(f'ls /data/data/{PKG}/files/jogos/capas').split('\n') if l.endswith('.jpg')])
            if n >= 9:
                break
            time.sleep(4)
        foto('jogar-estante-com-capas')
        rola()
        foto('jogar-estante-embaixo')
        adb('pull', f'/data/data/{PKG}/files/jogos/capas', OUT)
        assert n >= 9, f'só {n} capas'
        return f'{n} capas'

    @passo('jogar: um cartucho de Mega Drive abre, e os botões da tela mandam nele', 'jogos')
    def _():
        estante()
        abre_jogo('Miniplanets')
        time.sleep(3)
        foto('jogo-mega-em-pe')
        dedos((0, 'D', 0, [(0, 300, 938, 14)]), (300, 'U', 0, [(0, 300, 938, 14)]))
        time.sleep(1)
        foto('jogo-mega-depois-do-start')

    @passo('jogar: o menu de pausa e as páginas dele', 'jogos')
    def _():
        tecla(4, 1.2)
        espera('Sair do jogo')
        foto('menu-primeiro')
        for nome, ver in (('Imagem', 'O jeito da imagem'), ('Controle', 'De que ele é feito'), ('Velocidade', 'Voltar no tempo'), ('Ajuda', 'Ele se salva sozinho'), ('Salvar', 'Lugar 1')):
            toca(nome, exato=True, depois=.8)
            espera(ver)
            foto('menu-' + nome.lower())
            tecla(4, .6)
            espera('Sair do jogo')

    @passo('jogar: deitado, o jogo ocupa a tela', 'jogos')
    def _():
        toca('Continuar', exato=True, depois=1)
        gira(1)
        foto('jogo-mega-deitado')
        tecla(4, 1)
        foto('menu-deitado')
        tecla(4, 1)
        gira(0)

    @passo('jogar: cada motor abre o seu jogo', 'jogos')
    def _():
        for nome in ('Ralph 4', 'Horizontal Shooter', 'Data Storm', 'Renegade Rush', 'Tobu Tobu Girl Deluxe', 'The Hat Chooses the Wizard', '2048 2600'):
            estante()
            abre_jogo(nome)
            time.sleep(4)
            foto('jogo-' + re.sub(r'\W+', '-', nome.lower()))
            tecla(4, 1)
            toca('Sair do jogo', exato=True, depois=1.5)
            espera('CONTINUE JOGANDO')
        foto('jogar-estante-depois')
