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


def ok_do_teclado():
    """A tecla Done do teclado da tela, com o dedo."""
    ponto(565, 834, .7)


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
        ve('lista-nova')
        for l in ('papel', 'nanquim', 'borracha', 'cafe', 'pao', 'leite', 'queijo', 'fita', 'cola', 'regua', 'lapis', 'caneta'):
            escreve(l)
            ok_do_teclado()
        ve('lista-cheia')
        escreve('meia li')
        toca('Por fazer: caneta', exato=True, depois=1)
        ve('lista-riscada')
        t = textos()
        assert 'meia li' in t and 'Feito: caneta' in t, t[:40]
        tecla(4, 1)
        ve('lista-sem-teclado')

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
        toca('Biblioteca', exato=True, depois=2)
        toca('Assistente', exato=True)
        toca('Digitar a chave')
        espera('Salvar chave')
        escreve('sk-ant-ensaio-0000000000000000000000')
        ve('chave', 'Salvar chave')
        toca('Salvar chave', exato=True)
        espera('Experimente perguntar', 15)
        p = espera('Pergunte sobre sua biblioteca')
        ponto(p[0], p[1], 1.2)
        ve('conversa')
        escreve('o que eu leio agora')
        ve('conversa-escrita', 'Perguntar')
        toca('Perguntar', exato=True, depois=6)
        ve('conversa-resposta')
        fecha()
        abre()
        toca('Ajustes', exato=True, depois=1)
        toca_rolando('Ler junto com o iPad')
        time.sleep(1)
        ve('conta')
