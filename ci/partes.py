#!/usr/bin/env python3
"""Só algumas partes do app, com fotos e conferência: partes.py apk saída desenho,escrita"""
import mao
from mao import *
import brisa
import escrita
import teclado

adb('install', '-r', glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0], timeout=240)
sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk')
espera('Este é o CLOUDE OS', 40)
toca('Pular', exato=True)
espera('Desenhar')
quais = sys.argv[3].split(',')
if 'desenho' in quais:
    brisa.passos(mao.passo)
if 'escrita' in quais:
    escrita.passos(mao.passo)
if 'teclado' in quais:
    teclado.passos(mao.passo)
log = open(f'{OUT}/logcat.txt', errors='replace').read()
i = log.find('FATAL EXCEPTION')
print('QUEDA: ' + log[i:i + 2500] if i >= 0 else 'nenhuma queda')
i = log.find('Fatal signal')
print('QUEDA NO MOTOR: ' + log[i - 200:i + 2500] if i >= 0 else 'nenhuma queda no motor')
print(f'{mao.feitos} certos, {len(mao.falhas)} falhas: {mao.falhas}')
sys.exit(1 if mao.falhas or 'FATAL EXCEPTION' in log or 'Fatal signal' in log else 0)
