#!/usr/bin/env python3
"""A atualização, como vai ser no tablet: usa a versão publicada antes desta, instala a nova por cima e
confere que a pasta, a página, os desenhos e as camadas continuam lá."""
import mao
from mao import *


def passos(passo):
    antes = glob.glob(f'{PASTA}/Versao_Anterior*.apk')
    nova = glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0]
    nomes = []

    @passo('atualizar: na versão anterior, uma HQ na página 40 e dois desenhos', 'atualizar')
    def _():
        if not antes:
            return 'sem a versão anterior nesta montagem'
        link = mesa(get=1)['link']
        adb('uninstall', PKG)
        r = adb('install', antes[0], timeout=240)
        assert 'Success' in r, r
        abre()
        espera('Este é o CLOUDE OS', 40)
        toca('Pular', exato=True)
        espera('Desenhar')
        toca('Biblioteca', exato=True, depois=1)
        if not acha('Colar link do MEGA'):
            toca('Adicionar quadrinhos')
        toca('Colar link do MEGA')
        espera('Abrir no tablet')
        escreve(link)
        tecla(66, 2)
        espera('Guardar no tablet', 40)
        toca('Guardar no tablet')
        espera('Omnibus', 30)
        toca('Pasta Omnibus', 30)
        toca('Saga Omnibus 1', 30, depois=3)
        ponto(300, 900, 1)
        ponto(300, 800, .8)
        toca('Páginas', exato=True)
        espera('Navegar pelas páginas')
        escreve('40')
        toca('Ir', exato=True, depois=0)
        aberta(40)
        tecla(4, 1.5)
        fecha()
        abre()
        toca('Galeria', exato=True)
        toca('Testar', exato=True, depois=2)
        espera('Salvar e voltar', 30)
        dedos((0, 'D', 0, [(0, 180, 430, 14)]), *[(12 * j, 'M', 0, [(0, 180 + 8 * j, 430 + j, 14)]) for j in range(1, 28)], (350, 'U', 0, [(0, 396, 457, 14)]))
        tecla(4, 2.5)
        espera('Galeria  ·  1', 20)
        toca('Novo desenho')
        toca('Retrato leve')
        espera('Salvar e voltar', 30)
        for k in range(3):
            y = 260 + k * 90
            dedos((0, 'D', 0, [(0, 140, y, 14)]), *[(12 * j, 'M', 0, [(0, 140 + 10 * j, y + j, 14)]) for j in range(1, 30)], (380, 'U', 0, [(0, 430, y + 29, 14)]))
        foto('antes-desenho')
        tecla(4, 2.5)
        espera('Galeria  ·  2', 20)
        time.sleep(1)
        foto('antes-galeria')
        t = textos()
        nomes.extend(t[i - 1] for i, x in enumerate(t) if re.fullmatch(r'\d+ × \d+', x) and i)
        assert len(nomes) == 2, t
        tecla(4, 1.5)
        foto('antes-inicio')
        return f'desenhos: {nomes}'

    @passo('atualizar: a nova por cima, e tudo continua de onde estava', 'atualizar')
    def _():
        if not antes:
            return 'sem a versão anterior nesta montagem'
        r = adb('install', '-r', nova, timeout=240)
        assert 'Success' in r, r
        abre()
        # Quem já usava vê só as páginas do que é novo, uma vez.
        espera('Página 6 de 11', 40)
        time.sleep(1)
        foto('depois-novidades')
        while acha('Avançar', exato=True):
            toca('Avançar', exato=True, depois=.8)
        toca('Começar', exato=True)
        espera('Novo: o seu MEGA aqui dentro', 20)
        foto('depois-novo-mega')
        toca('Depois', exato=True)
        espera('Página 40 de 60', 20)
        time.sleep(1.5)
        foto('depois-inicio')
        toca('Ler', exato=True, depois=2)
        aberta(40)
        foto('depois-leitura')

    @passo('atualizar: os desenhos feitos antes abrem com as camadas', 'atualizar')
    def _():
        if not antes:
            return 'sem a versão anterior nesta montagem'
        fecha()
        abre()
        espera('Desenhar', 30, exato=True)
        time.sleep(1.5)
        # Quem pulou versões fica sabendo da mais nova na segunda vez que abre.
        if acha('Novo: economia de bateria'):
            foto('depois-novo-bateria')
            toca('Depois', exato=True)
        toca('Desenhar', exato=True, depois=2)
        if acha('As três ferramentas'):
            for _ in range(4):
                toca('Próximo', exato=True, depois=1)
            toca('Desenhar', exato=True, depois=1)
        dispensa()
        espera('Camadas', 30, exato=True)
        time.sleep(1.5)
        f = foto('depois-desenho')
        n = tinta(f, (100, 200, 500, 560), 150)
        assert n > 1500, f'os traços feitos antes não apareceram: {n}'
        toca('Galeria', exato=True, depois=2)
        foto('depois-galeria')
        t = textos()
        for x in nomes:
            assert x in t, f'{x!r} sumiu da galeria: {t[:30]}'
        toca('Brisa', exato=True)
        espera('Camadas', 30, exato=True)
        time.sleep(1.5)
        foto('depois-brisa')
        toca('Camadas', exato=True, depois=1)
        foto('depois-camadas')
        t = textos()
        for x in ('Contorno', 'Cores', 'Cenário'):
            assert x in t, t[:30]
        tecla(4)
        toca('Galeria', exato=True, depois=2)
        return f'{n} pontos de tinta'
