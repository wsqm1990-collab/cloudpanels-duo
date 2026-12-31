#!/usr/bin/env python3
"""Os jogos que estão no MEGA, em todos os jeitos em que alguém os guarda: em qualquer pasta, dentro de .7z, .rar e .zip, em
partes, com nomes que nada dizem. O que é jogo aparece e vem; o que não é, ou não abre, como os de fliperama, aparece com o motivo."""
import os, random, shutil, subprocess, sys
import mao
from mao import *
from jogos import CASA, SD, abre_jogo, estante, na_estante, sai, topo
from retro import MAQUINAS, maquinas

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
AQUI, FORA = '/tmp/nuvem', '/tmp/nuvem-pecas'
S7 = f'{RAIZ}/tests/pack/sete.py'


def roda(*c):
    subprocess.run([sys.executable, *c], check=True)


def grava(caminho, b):
    os.makedirs(os.path.dirname(caminho), exist_ok=True)
    open(caminho, 'wb').write(b)
    return caminho


def conta():
    """A pasta que faz de conta que é o MEGA dele."""
    for d in (AQUI, FORA):
        shutil.rmtree(d, ignore_errors=True)
    r = random.Random(9)
    j = f'{RAIZ}/assets/jogos'
    os.makedirs(f'{AQUI}/Downloads')
    os.makedirs(FORA)
    # Numa pasta que nada diz, e com nomes que nada dizem dentro.
    roda(S7, f'{AQUI}/Downloads/Nave Perdida.7z', 'lzma2', '16', f'{j}/the-hat-chooses-the-wizard.gba=game.gba')
    roda(S7, f'{FORA}/torre.7z', 'lzma1', '16', f'{j}/old-towers.md=Torre Alta.md')
    b = open(f'{FORA}/torre.7z', 'rb').read()
    n = len(b) // 3 + 1
    for i in range(3):
        grava(f'{AQUI}/Downloads/Torre Alta.7z.00{i + 1}', b[i * n:(i + 1) * n])
    # Os que não são, ou não abrem.
    roda(S7, f'{AQUI}/Downloads/Guardado.7z', 'senha', '0', f'{j}/miniplanets.md=a.md')
    grava(f'{AQUI}/Downloads/Falta Um.part2.rar', r.randbytes(300000))
    grava(f'{AQUI}/Downloads/Mundo Verde.z64', r.randbytes(200000))
    grava(f'{AQUI}/Downloads/Disco Velho.pbp', r.randbytes(900000))
    folhas = [f'{RAIZ}/tests/e2e/paginas/00{i}.jpg=folha {i}.jpg' for i in (1, 2, 3)]
    roda(f'{RAIZ}/tests/pack/rar.py', f'{AQUI}/HQs - Hellboy.rar', *folhas)
    # Onde a pasta, ou o nome, diz que são jogos.
    b = bytearray(open(f'{j}/horizontal-shooter.sfc', 'rb').read())
    b[-1] ^= 1
    roda(f'{RAIZ}/tests/pack/rar.py', f'{AQUI}/Dupla Face (USA).rar', grava(f'{FORA}/dupla.sfc', bytes(b)) + '=Dupla Face (USA).sfc')
    roda(S7, f'{FORA}/pacote.7z', 'lzma2', '16', f'{j}/dragons-castle.md=Castelo Antigo (World).md', f'{j}/miniplanets.md=Planetas (World).md')
    grava(f'{AQUI}/Mega Drive/Pacote.7z', open(f'{FORA}/pacote.7z', 'rb').read())
    maquinas(f'{AQUI}/Fliperama')
    # E uma numa pasta que nada diz: só o que ela tem dentro mostra o que é.
    os.replace(f'{AQUI}/Fliperama/{MAQUINAS[0]}', f'{AQUI}/Downloads/{MAQUINAS[0]}')


def lista(entrar=False):
    """Da estante à lista do MEGA, já com tudo olhado."""
    estante()
    toca('Adicionar jogos', exato=True, depois=.8)
    toca('Do meu MEGA', exato=True, depois=1)
    if entrar:
        espera('Primeiro entre no seu MEGA', 30)
        toca('Entrar no MEGA', exato=True, depois=1.5)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve('senha-do-mega')
        tecla(66, 1)
    espera('Os seus jogos no MEGA', 90)
    fim = time.time() + 60 * LENTO
    while not acha('Meu jogo não está aqui', exato=True):
        assert time.time() < fim, textos()[:12]
        time.sleep(.5)


def olhado():
    fim = time.time() + 120 * LENTO
    while acha('Olhando dentro dos arquivos'):
        assert time.time() < fim, textos()[:12]
        time.sleep(1)
    time.sleep(.6)


def miolo():
    """De onde a onde a folha aberta rola, ou nada, se cabe inteira. Fora dela, um toque a fecharia."""
    for e in tela().iter('node'):
        if e.get('scrollable') == 'true':
            _, a, _, b = map(int, re.findall(r'-?\d+', e.get('bounds')))
            if b - a > 200:
                return a + 40, b - 40
    return None


def linhas_():
    """Tudo o que está na folha aberta, rolando até o fim."""
    t, antes, m = [], None, miolo()
    for _ in range(8):
        agora = textos()
        if agora == antes:
            break
        t += [x for x in agora if x not in t]
        antes = agora
        if not m:
            return t
        sh(f'input swipe 300 {m[1]} 300 {max(m[0], m[1] - 340)} 400')
        time.sleep(.6)
    for _ in range(4):
        sh(f'input swipe 300 {m[0]} 300 {m[1]} 200')
    time.sleep(.6)
    return t


def chega(*nomes, s=150):
    """Os jogos vêm, saem de dentro dos arquivos e aparecem na estante."""
    fim = time.time() + s * LENTO
    while acha('Trazendo do MEGA') or acha('Abrindo '):
        assert time.time() < fim, textos()[:14]
        time.sleep(1)
    time.sleep(1.5)
    assert not acha('não veio') and not acha('não vieram'), textos()[:14]
    topo()
    t = []
    for _ in range(4):
        t += textos()
        rola()
    for n in nomes:
        assert n in t, (n, t)
    topo()


def fora():
    return [x for x in (sh(f'ls -R {SD}/Android/data/{PKG}/files/Jogos') + sh(f'ls -R /storage/*/Android/data/{PKG}/files/Jogos')).split('\n') if re.search(r'\.(7z|rar|zip|part|\d\d\d)$|saindo', x)]


def passos(passo):
    @passo('nuvem: a lista acha os jogos em qualquer pasta, e olha por dentro dos que estão em dúvida', 'nuvem')
    def _():
        conta()
        mesa(conta={'pasta': AQUI, 'codigo': None})
        lista(entrar=True)
        foto('nuvem-olhando')
        olhado()
        foto('nuvem-lista')
        t = linhas_()
        for x in ('Nave Perdida', 'Torre Alta', 'Dupla Face', 'Pacote'):
            assert x in t, (x, t)
        for x in ('Guardado', 'Disco Velho', 'Hellboy', 'Falta Um', 'Mundo Verde', 'Blockout', 'Pacman', 'Puckman', 'Fliperama'):
            assert not any(x in y for y in t), (x, t)
        assert any(y.startswith('Mega Drive   ·   2 jogos') for y in t), t
        assert any(x.startswith('Trazer todos: 4 jogos') for x in t), t
        return next(x for x in t if x.startswith('Trazer todos'))

    @passo('nuvem: "meu jogo não está aqui": os outros arquivos, e o motivo de cada um', 'nuvem')
    def _():
        toca('Meu jogo não está aqui', exato=True, depois=1.2)
        espera('Estes são os outros arquivos')
        foto('nuvem-motivos')
        t = ' '.join(linhas_())
        for nome, motivo in (('Guardado.7z', 'Tem senha'), ('Falta Um.rar', 'falta uma delas'), ('Disco Velho.pbp', 'de um videogame que não tem aqui'), ('Mundo Verde.z64', 'de um videogame que não tem aqui'), ('HQs - Hellboy.rar', 'Dentro há 3 imagens'), *((x, 'de um videogame que não tem aqui') for x in MAQUINAS)):
            assert nome in t and motivo in t, (nome, motivo, t)
        assert t.count('de um videogame que não tem aqui') == 5, t
        assert 'leitor@example.com' in t, t
        toca_rolando('Guardado.7z', exato=True, depois=.8)
        espera('Tem senha')
        foto('nuvem-motivo')
        toca('OK', exato=True, depois=.6)
        tecla(4, .8)

    @passo('nuvem: um .7z e um partido em três vêm, saem de dentro e rodam', 'nuvem')
    def _():
        toca_rolando('Nave Perdida', exato=True, depois=.4)
        toca_rolando('Torre Alta', exato=True, depois=.4)
        foto('nuvem-escolhidos')
        toca('Trazer os 2 escolhidos', exato=True, depois=.3)
        for _ in range(3):
            foto('nuvem-andando')
            time.sleep(.4)
        chega('Nave Perdida', 'Torre Alta')
        foto('nuvem-veio')
        assert not fora(), fora()
        for x in ('Nave Perdida', 'Torre Alta'):
            topo()
            abre_jogo(x)
            foto('nuvem-jogo')
            sai()

    @passo('nuvem: os outros: um .rar e um pacote de cartuchos', 'nuvem')
    def _():
        lista()
        olhado()
        t = linhas_()
        assert 'Nave Perdida' not in t and any(x.startswith('Trazer todos: 2 jogos') for x in t), t
        toca('Trazer todos', depois=1)
        chega('Dupla Face', 'Castelo Antigo', 'Planetas')
        foto('nuvem-todos')
        assert not fora(), fora()
        for x in ('Dupla Face', 'Planetas'):
            topo()
            abre_jogo(x)
            foto('nuvem-jogo-' + re.sub(r'\W+', '-', x.lower()))
            sai()
        lista()
        espera('Todos os jogos que achei lá já estão na estante')
        foto('nuvem-nada-novo')
        toca('OK', exato=True)

    @passo('nuvem: no cartão, os .7z e os .rar também abrem', 'nuvem')
    def _():
        fecha()
        j = f'{RAIZ}/assets/jogos'
        sh(f'mkdir -p {SD}/Jogos')
        roda(S7, f'{FORA}/cartao.7z', 'lzma2', '16', f'{j}/old-towers.md=Ponte de Pedra.md')
        adb('push', f'{FORA}/cartao.7z', f'{SD}/Jogos/Ponte de Pedra.7z')
        roda(f'{RAIZ}/tests/pack/rar.py', f'{FORA}/cartao.rar', f'{j}/the-hat-chooses-the-wizard.gba=Menina Pula (World).gba')
        adb('push', f'{FORA}/cartao.rar', f'{SD}/Jogos/Menina.rar')
        roda(S7, f'{FORA}/ruim.7z', 'lzma2', '16', grava(f'{FORA}/ruim.sfc', random.Random(5).randbytes(1 << 20)) + '=Estrada Torta.sfc')
        b = bytearray(open(f'{FORA}/ruim.7z', 'rb').read())
        b[len(b) - 400000] ^= 255  # Um pedaço trocado no meio: a lista está inteira, e o jogo não.
        grava(f'{FORA}/ruim.7z', bytes(b))
        adb('push', f'{FORA}/ruim.7z', f'{SD}/Jogos/Estrada Torta.7z')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        time.sleep(3)
        espera('Adicionar jogos', 60)
        abre_jogo('Ponte de Pedra')
        sai()
        topo()
        abre_jogo('Menina Pula')
        sai()
        topo()
        p = na_estante('Estrada Torta')
        ponto(p[0], p[1] - 80 if p[1] > 300 else p[1], 1)
        espera('Este arquivo não abre', 60, exato=True)
        espera('estragado ou incompleto')
        foto('nuvem-estragado')
        toca('OK', exato=True)
