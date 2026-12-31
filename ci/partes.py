#!/usr/bin/env python3
"""Só algumas partes do app, com fotos e conferência: partes.py apk saída atualizar,desenho,escrita"""
import mao
from mao import *
import antes
import bateria
import brisa
import caixas
import caneta
import capas
import conta
import deslize
import escrita
import gestos
import ia
import idioma
import jogos
import leitor
import leitura
import grifos
import livros
import meu
import muitos
import nuvem
import peso
import ponte
import retro
import ritmo
import teclado
import toque
import tranca

quais = sys.argv[3].split(',')
if 'atualizar' in quais:
    for i in range(60):
        try:
            mesa(get=1)
            break
        except OSError:
            time.sleep(2)
    antes.passos(mao.passo)
    adb('uninstall', PKG)
if 'ponte' in quais:
    ponte.passos(mao.passo)
    adb('uninstall', PKG)
adb('install', '-r', glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0], timeout=240)
# À meia-noite, o dia mudava no meio do ensaio, e o que era de hoje virava de ontem. E sem a hora automática, que o traria de volta.
sh('settings put global auto_time 0')
sh(f"date -s {sh('date +%Y%m%d').strip()}.100000")
if 'idioma' in quais:  # Como quem acabou de instalar, ou de atualizar: sem nenhum escolhido.
    sh('echo como veio > /data/local/tmp/idioma; chmod 644 /data/local/tmp/idioma')
sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk')
if 'idioma' in quais:
    idioma.passos(mao.passo)
else:
    espera('Este é o CLOUDE OS', 40)
print('     hora do tablet:', sh('date').strip())
if 'idioma' not in quais:
    toca('Pular', exato=True)
    espera('Desenhar')
if 'desenho' in quais:
    brisa.passos(mao.passo)
if 'gestos' in quais:
    gestos.passos(mao.passo)
if 'leitura' in quais:
    leitura.passos(mao.passo)
if 'leitor' in quais:
    leitor.passos(mao.passo)
if 'livros' in quais:
    livros.passos(mao.passo)
if 'grifos' in quais:
    grifos.passos(mao.passo)
if 'muitos' in quais:
    muitos.passos(mao.passo)
if 'ritmo' in quais:
    ritmo.passos(mao.passo)
if 'meu' in quais:
    meu.passos(mao.passo)
if 'rapido' in quais:
    brisa.passos(lambda nome, bloco='': mao.passo(nome, bloco) if re.search('galeria e a folha|menu rápido', nome) else (lambda f: f))
if 'fora' in quais:
    brisa.passos(lambda nome, bloco='': mao.passo(nome, bloco) if re.search('galeria e a folha|do Procreate|um carimbo', nome) else (lambda f: f))
if 'sino' in quais:
    escrita.passos(lambda nome, bloco='': mao.passo(nome, bloco) if re.search('a porta nova|o lembrete toca|com a tela apagada', nome) else (lambda f: f))
if 'escrita' in quais:
    escrita.passos(mao.passo)
if 'conta' in quais:
    conta.passos(mao.passo)
if 'caneta' in quais:
    caneta.passos(mao.passo)
if 'capas' in quais:
    capas.passos(mao.passo)
if 'tranca' in quais:
    tranca.passos(mao.passo)
if 'retro' in quais:
    retro.passos(mao.passo)
if 'jogos' in quais:
    jogos.passos(mao.passo)
if 'bateria' in quais:
    bateria.passos(mao.passo)
if 'toque' in quais:
    toque.passos(mao.passo)
if 'deslize' in quais:
    deslize.passos(mao.passo)
if 'caixas' in quais:
    caixas.passos(mao.passo)
if 'nuvem' in quais:
    nuvem.passos(mao.passo)
if 'ia' in quais:
    ia.passos(mao.passo)
if 'peso' in quais:
    peso.passos(mao.passo)
if 'teclado' in quais:
    teclado.passos(mao.passo)
log = open(f'{OUT}/logcat.txt', errors='replace').read()
i = log.find('FATAL EXCEPTION: ')
print('QUEDA: ' + log[i:i + 2500] if i >= 0 else 'nenhuma queda')
i = log.find('Fatal signal')
print('QUEDA NO MOTOR: ' + log[i - 200:i + 2500] if i >= 0 else 'nenhuma queda no motor')
# Um motor de videogame que cai sai em silêncio, e deixa isto. Um deles é derrubado de propósito.
caiu = [l for l in log.split('\n') if 'jogo-caiu' in l]
if sum('sinal' in l for l in caiu) > ('jogos' in quais):
    mao.falhas.append('um motor caiu sozinho')
print('\n'.join(caiu[:40]))
print(f'{mao.feitos} certos, {len(mao.falhas)} falhas: {mao.falhas}')
sys.exit(1 if mao.falhas or 'FATAL EXCEPTION: ' in log or 'Fatal signal' in log else 0)
