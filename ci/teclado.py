#!/usr/bin/env python3
"""Onde se digita, com o teclado do Android na tela, como no tablet: o campo e o botão continuam à vista?"""
import mao
from mao import *


def teclado():
    """Quanto da tela o teclado cobre. 0: não está."""
    t = sh('dumpsys input_method')
    return 'mInputShown=true' in t


def ve(nome, botao=None):
    time.sleep(1)
    foto('teclado-' + nome)
    p = botao and acha(botao, exato=True)
    print(f"     {nome}: teclado {'na tela' if teclado() else 'fora'}" + (f'; {botao} em y={p[1]}' if p else f'; {botao} não se vê' if botao else ''), flush=True)


def arvore():
    """As telas do app por dentro: cada peça, onde está e se aparece."""
    t = sh('dumpsys activity top')
    i = t.find('View Hierarchy')
    print(t[i:i + 5200], flush=True)


def passos(passo):
    @passo('teclado: agenda, listas e cadernos', 'teclado')
    def _():
        fecha()
        abre()
        toca('Escrever', exato=True, depois=1.5)
        if acha('Começar', exato=True):
            toca('Começar', exato=True)
        toca('Marcar', exato=True)
        escreve('dentista')
        ve('marcar', 'Salvar')
        toca('Anotação, endereço', depois=1)
        ve('marcar-anotacao', 'Salvar')
        tecla(4)
        tecla(4)
        toca('Cadernos', exato=True)
        toca('Caderno novo', exato=True)
        ve('caderno-novo', 'Criar')
        escreve('teste')
        tecla(66, 1)
        if acha('Criar', exato=True):
            toca('Criar', exato=True)
        espera('Caneta', exato=True)
        toca('Digitar', exato=True)
        ponto(130, 760, 1)
        ve('digitar', 'Pronto')
        escreve('uma linha')
        toca('Pronto', exato=True, depois=1)
        ve('digitado')
        toca('Voltar', exato=True, depois=1.5)
        toca('Listas', exato=True)
        toca('Compras', exato=True, depois=1)
        ve('lista-0')
        toca('Mais uma linha')
        ve('lista-1')
        escreve('papel')
        ve('lista-2')
        tecla(66, 1.5)
        ve('lista-3')
        arvore()
        escreve('nanquim')
        ve('lista-4')
        arvore()
        print(textos()[:30], flush=True)

    @passo('teclado: desenho', 'teclado')
    def _():
        fecha()
        abre()
        toca('Galeria', exato=True)
        toca('Brisa, a raposa', depois=2)
        time.sleep(2)
        if acha('Pular', exato=True):
            toca('Pular', exato=True)
        espera('Camadas', 40, exato=True)
        time.sleep(1.5)
        toca('Ações', exato=True, depois=.8)
        toca('Adicionar', exato=True)
        toca('Balão de quadrinhos', exato=True, depois=1)
        escreve('ola')
        ve('balao', 'Pronto')
        toca('Pronto', exato=True, depois=1)
        ve('balao-pronto')
        toca('Cancelar', exato=True)
        toca('Ações', exato=True, depois=.8)
        toca('Folha', exato=True)
        toca('Nome do desenho')
        ve('nome', 'Salvar')

    @passo('teclado: leitura e conta', 'teclado')
    def _():
        fecha()
        abre()
        toca('Biblioteca', exato=True, depois=2)
        toca('Buscar', depois=1)
        escreve('longa')
        ve('busca')
        tecla(4)
        fecha()
        abre()
        toca('Ajustes', exato=True, depois=1)
        toca_rolando('Ler junto com o iPad')
        time.sleep(1)
        ve('conta')
