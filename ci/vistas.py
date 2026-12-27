#!/usr/bin/env python3
"""Só as telas: abre cada uma e fotografa, para ver como ficaram. Rápido, sem conferir quase nada."""
import mao
from mao import *


def vista(nome):
    def d(f):
        t = time.time()
        try:
            f()
            print(f'ok    {nome} [{time.time() - t:.0f} s]', flush=True)
        except Exception as e:
            print(f'FALHA {nome}: {str(e)[:400]}', flush=True)
            try:
                foto('FALHA-' + re.sub(r'\W+', '-', nome)[:30])
            except Exception:
                pass
    return d


def inicio():
    tecla(3, .3)
    sh(f'am start -n {PKG}/os.cloudpanels.cloude.Desk >/dev/null')
    time.sleep(1.2)


adb('install', '-r', glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0], timeout=240)
link = mesa(get=1)['link']


@vista('tutorial')
def _():
    sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk')
    espera('Este é o CLOUDE OS')
    time.sleep(2.2)
    foto('tutorial')
    toca('Pular', exato=True)
    espera('Desenhar')
    time.sleep(1)
    foto('inicio-novo')


@vista('painel e wi-fi')
def _():
    toca('Brilho')
    espera('Luz quente')
    foto('painel')
    tecla(4)
    toca('Wi-Fi')
    espera('Vizinho')
    foto('redes')
    toca('Vizinho')
    espera('Senha do Wi-Fi')
    foto('senha')
    tecla(4)
    tecla(4)
    tecla(4)


@vista('ajustes')
def _():
    inicio()
    toca('Ajustes')
    espera('Tela e som')
    foto('ajustes')
    sh('input swipe 300 850 300 150 300')
    time.sleep(1)
    foto('ajustes-2')
    tecla(4)


@vista('biblioteca vazia e adicionar')
def _():
    inicio()
    toca('Biblioteca')
    espera('Seu universo' if False else 'Pastas')
    time.sleep(1.5)
    foto('biblioteca-vazia')
    toca('Adicionar')
    espera('Colar link')
    foto('adicionar')
    toca('Colar link')
    espera('Abrir no tablet')
    escreve(link)
    tecla(66, 2)
    espera('Guardar no tablet', 40)
    foto('guardar')
    toca('Guardar no tablet')
    time.sleep(6)
    foto('biblioteca')


@vista('pastas e grade')
def _():
    sh('input swipe 300 850 300 250 300')
    time.sleep(1.5)
    foto('biblioteca-rolada')
    toca('Todas as histórias   ')
    time.sleep(5)
    foto('todas')
    toca('Sem agrupar')
    toca('Por série')
    time.sleep(1)
    foto('por-serie')
    toca('Por série')
    toca('Sem agrupar')
    segura('Balões. ')
    espera('Editar detalhes')
    foto('detalhes')
    toca('Ler agora')
    time.sleep(4)
    foto('leitor-guia')
    ponto(300, 500, 1.5)


@vista('leitor')
def _():
    ponto(420, 480, 1.4)
    foto('balao')
    ponto(300, 900, 1)
    ponto(300, 560, 1.2)
    foto('leitor-barras')
    toca('Aparência')
    espera('Contraste')
    foto('aparencia')
    tecla(4)
    toca('Páginas')
    espera('Navegar')
    time.sleep(1)
    foto('paginas')
    tecla(4)
    toca('Mais')
    espera('Ouvir e traduzir')
    foto('mais')
    tecla(4)
    tecla(4, 1.5)


@vista('leitura, coleções e assistente')
def _():
    toca('Leitura', exato=True)
    time.sleep(1.5)
    foto('leitura')
    toca('Coleções', exato=True)
    time.sleep(1.5)
    foto('colecoes')
    toca('Assistente', exato=True)
    time.sleep(1)
    foto('assistente-sem-chave')
    toca('Girar', exato=True)
    espera('Todas')
    time.sleep(1)
    foto('roleta')
    toca('Girar', exato=True)
    espera('Sua próxima saga', 15)
    time.sleep(1)
    foto('roleta-saiu')
    tecla(4)
    toca('Digitar a chave')
    espera('Salvar chave')
    escreve('sk-ant-ensaio-0000000000000000000000')
    tecla(4)
    toca('Salvar chave')
    espera('Experimente perguntar', 15)
    foto('assistente')
    toca('Monte uma ordem')
    espera('Criar coleção', 40)
    time.sleep(1)
    foto('assistente-colecao')
    toca('Criar coleção')
    time.sleep(1)
    toca('Ajustes', exato=True)
    time.sleep(1)
    foto('leitura-ajustes')


@vista('ouvir e traduzir')
def _():
    toca('Biblioteca', exato=True)
    toca('Biblioteca', exato=True)
    toca('Todas as histórias   ')
    time.sleep(1)
    toca('Balões. ')
    time.sleep(3)
    ponto(300, 560, 1.2)
    toca('Mais')
    toca('Ouvir e traduzir')
    espera('meia-noite', 30)
    foto('ouvir')
    toca('Você ouviu isso')
    time.sleep(.8)
    foto('ouvir-fala')
    tecla(4)
    tecla(4, 1.5)


@vista('deitado')
def _():
    inicio()
    foto('inicio-com-leitura')
    sh('settings put system accelerometer_rotation 0; content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:1')
    time.sleep(3)
    foto('deitado-inicio')
    toca('Biblioteca')
    time.sleep(3)
    foto('deitado-biblioteca')
    inicio()
    toca('Galeria')
    time.sleep(2)
    foto('deitado-galeria')


@vista('desenhar')
def _():
    sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:0')
    time.sleep(2)
    foto('galeria')
    toca('Testar')
    time.sleep(5)
    foto('editor')
