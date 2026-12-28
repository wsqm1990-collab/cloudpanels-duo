#!/usr/bin/env python3
"""A escolha do idioma: a primeira tela, os Ajustes, e o app que abre de novo no mesmo lugar, sem pedir o código."""
from mao import *
import tranca as t


def pid():
    return [l.split()[1] for l in sh('ps').split('\n') if l.split() and l.split()[-1] == PKG]


def troca(linha, para, depois):
    """Nos Ajustes: abre a linha do idioma, escolhe outro e espera o app voltar nele."""
    antes = pid()
    toca_rolando(linha, exato=True, depois=1)
    foto('idioma-lista')
    toca(para, exato=True, depois=2)
    espera(depois, 30, exato=True)
    assert pid() and pid() != antes, f'o app não abriu de novo: {antes} {pid()}'


def passos(passo):
    @passo('idioma: a primeira tela pergunta, e o inglês já vem', 'idioma')
    def _():
        espera('Choose your language', 40, exato=True)
        foto('idioma-primeira-vez')
        gira(1)
        espera('Choose your language', exato=True)
        foto('idioma-primeira-vez-deitado')
        gira(0)
        tecla(82)
        assert acha('Choose your language', exato=True), 'a tecla Menu passou por cima'
        toca('English', exato=True, depois=1.2)
        espera('This is CLOUDE OS', exato=True)
        foto('tutorial-em-ingles')
        toca('Skip', exato=True, depois=1)
        espera('Draw', exato=True)
        foto('inicio-em-ingles')

    @passo('idioma: nos Ajustes, em português, e volta para os Ajustes', 'idioma')
    def _():
        toca('Settings', exato=True)
        espera('Screen and sound')
        foto('ajustes-em-ingles')
        troca('Language', 'Português', 'Tela e som')
        acha_rolando('Idioma  ·  Language', exato=True)
        foto('ajustes-em-portugues')
        fecha()
        abre()
        espera('Desenhar', exato=True)

    @passo('idioma: com o tablet trancado por código, a troca não pede o código', 'idioma')
    def _():
        toca('Ajustes', exato=True)
        espera('Tela e som')
        toca_rolando('Imagem, código ou padrão', depois=1.2)
        toca('Código', exato=True, depois=1)
        for i in range(2):
            t.digita(t.CODIGO)
            if i == 0:
                toca('Continuar', exato=True, depois=.8)
        if acha('Continuar', exato=True):
            toca('Continuar', exato=True, depois=.8)
        espera('Fotografe este código')
        toca('Já tirei a foto', exato=True, depois=1.5)
        tecla(4, 1)
        troca('Idioma  ·  Language', 'Español', 'Pantalla y sonido')
        foto('ajustes-em-espanhol')
        t.tranca()
        espera('Desliza para abrir', exato=True)
        foto('tranca-em-espanhol')
        t.desliza()
        espera('Escribe tu código', exato=True)
        t.digita(t.CODIGO)
        espera('Pantalla y sonido')

    @passo('idioma: como sistema do tablet, também volta para os Ajustes', 'idioma')
    def _():
        toca_rolando('Usar como sistema de la tableta', exato=True, depois=1)
        # A palavra que o Android vai mostrar, no idioma dele, que aqui é o inglês.
        espera('Elige CLOUDE OS y después “Always”')
        toca('Continuar', exato=True, depois=1.5)
        toca('CLOUDE OS', exato=True)
        if acha('Always'):
            toca('Always', exato=True)
        espera('Dibujar', 30, exato=True)
        toca('Ajustes', exato=True)
        troca('Idioma  ·  Language', 'English', 'Screen and sound')
        acha_rolando('Language', exato=True)
        tecla(3, 2)
        espera('Draw', exato=True)
        for x in (sh('dumpsys activity recents') or '').split('\n'):
            assert 'Again' not in x, x

    @passo('idioma: num aparelho novo, escolher o português mostra o tutorial em português', 'idioma')
    def _():
        sh(f'pm clear {PKG}')
        sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk')
        espera('Choose your language', 40, exato=True)
        antes = pid()
        toca('Português', exato=True, depois=2)
        espera('Este é o CLOUDE OS', 30, exato=True)
        time.sleep(2)
        assert acha('Este é o CLOUDE OS', exato=True), f'o tutorial abriu e sumiu: {textos()[:14]}'
        assert pid() and pid() != antes, 'o app não abriu de novo'
        foto('tutorial-em-portugues')
        toca('Avançar', exato=True, depois=1)
        espera('Página 2 de 10')
        toca('Voltar', exato=True, depois=1)
        toca('Pular', exato=True, depois=1)
        espera('Desenhar', exato=True)
        foto('inicio-em-portugues')
        fecha()
        abre()
        espera('Desenhar', exato=True)
        assert not acha('Este é o CLOUDE OS'), 'o tutorial abriu outra vez'
