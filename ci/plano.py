#!/usr/bin/env python3
"""Quais ensaios correm, e em que idioma, pelo que diz a mensagem do envio: [en] [pt] [es] [fr] [it] [de], ou [en:tranca,novo]
para só algumas partes. Sem nada disso, todos."""
import json, re, sys

PARTES = {
    'teste': '',
    'desenho': 'desenho',
    'atualizar': 'atualizar',
    'escrita': 'escrita,peso',
    'novo': 'gestos,caneta,capas',
    'leitura': 'leitura',
    'leitor': 'leitor',
    'livros': 'livros',
    'grifos': 'grifos',
    'tranca': 'tranca',
    'idioma': 'idioma',
    'retro': 'retro',
    'jogos': 'jogos',
    'bateria': 'bateria',
    'toque': 'toque',
    'caixas': 'caixas',
    'nuvem': 'nuvem',
    'ia': 'ia',
    'meu': 'meu',
    'deslize': 'deslize',
}
DE = {i: ['teste', 'desenho', 'escrita', 'novo', 'tranca', 'retro', 'jogos', 'bateria', 'toque', 'caixas', 'nuvem', 'ia', 'leitor', 'livros', 'grifos', 'leitura', 'meu', 'deslize'] for i in ('en', 'pt', 'es', 'fr', 'it', 'de')}
DE['pt'] += ['atualizar', 'idioma']
pedidos = re.findall(r'\[(en|pt|es|fr|it|de)(?::([a-z,]+))?\]', sys.argv[1]) or [(i, '') for i in DE]
# Os mais demorados primeiro, em todos os idiomas: há um limite de quantos correm ao mesmo tempo.
ORDEM = ['teste', 'tranca', 'desenho', 'escrita', 'jogos', 'retro', 'bateria', 'toque', 'caixas', 'nuvem', 'ia', 'novo', 'leitor', 'livros', 'grifos', 'deslize', 'leitura', 'meu', 'atualizar', 'idioma']
todos = sorted(((i, p) for i, q in pedidos for p in (q.split(',') if q else DE[i])), key=lambda x: ORDEM.index(x[1]))
print(json.dumps({'include': [{'idioma': i, 'parte': p, 'so': PARTES[p]} for i, p in todos]}))
