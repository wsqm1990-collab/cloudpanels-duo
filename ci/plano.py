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
    'tranca': 'tranca',
    'idioma': 'idioma',
}
DE = {i: ['teste', 'desenho', 'escrita', 'novo', 'tranca'] for i in ('en', 'pt', 'es', 'fr', 'it', 'de')}
DE['pt'] += ['atualizar', 'idioma']
pedidos = re.findall(r'\[(en|pt|es|fr|it|de)(?::([a-z,]+))?\]', sys.argv[1]) or [(i, '') for i in DE]
print(json.dumps({'include': [{'idioma': i, 'parte': p, 'so': PARTES[p]} for i, q in pedidos for p in (q.split(',') if q else DE[i])]}))
