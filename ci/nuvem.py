#!/usr/bin/env python3
"""Os jogos que estão no MEGA, em todos os jeitos em que alguém os guarda: em qualquer pasta, dentro de .7z, .rar e .zip, em
partes, em .ecm, com nomes que nada dizem. O que é jogo aparece e vem; o que não é, ou não abre, aparece com o motivo."""
import os, random, shutil, subprocess, sys
import mao
from mao import *
from jogos import CASA, SD, abre_jogo, discos, estante, pausa, sai, topo

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
AQUI, FORA = '/tmp/nuvem', '/tmp/nuvem-pecas'
S7 = f'{RAIZ}/tests/pack/sete.py'


def roda(*c):
    subprocess.run([sys.executable, *c], check=True)


def grava(caminho, b):
    os.makedirs(os.path.dirname(caminho), exist_ok=True)
    open(caminho, 'wb').write(b)
    return caminho


def cue(nome):
    return f'FILE "{nome}" BINARY\r\n  TRACK 01 MODE2/2352\r\n    INDEX 01 00:00:00\r\n'.encode()


def conta():
    """A pasta que faz de conta que é o MEGA dele."""
    for d in (AQUI, FORA):
        shutil.rmtree(d, ignore_errors=True)
    discos()
    d = open('/tmp/ps1/ensaio.bin', 'rb').read()
    r = random.Random(9)
    # Um disco de verdade não cabe em dois megabytes: o fim dele é o que não se aperta.
    cheio = lambda n: d[:2352 * 1000] + bytes([n]) + r.randbytes(len(d) - 2352 * 1000 - 1)
    p = lambda nome, b: grava(f'{FORA}/{nome}', b)
    um, dois_, tres, quatro = p('1.bin', cheio(1)), p('2.bin', cheio(2)), p('3.bin', cheio(3)), p('4.bin', cheio(4))
    os.makedirs(f'{AQUI}/Downloads')
    # Numa pasta que nada diz, e com nomes que nada dizem dentro.
    roda(S7, f'{AQUI}/Downloads/Nave Perdida.7z', 'lzma2', '16', p('a.cue', cue('game.bin')) + '=game.cue', um + '=game.bin')
    roda(S7, f'{FORA}/torre.7z', 'lzma1', '16', dois_ + '=Torre Alta.bin')
    b = open(f'{FORA}/torre.7z', 'rb').read()
    n = len(b) // 3 + 1
    for i in range(3):
        grava(f'{AQUI}/Downloads/Torre Alta.7z.00{i + 1}', b[i * n:(i + 1) * n])
    # Os que não são, ou não abrem.
    roda(S7, f'{AQUI}/Downloads/Guardado.7z', 'senha', '0', um + '=a.bin')
    grava(f'{AQUI}/Downloads/Falta Um.part2.rar', r.randbytes(300000))
    x = bytearray(d)
    x[2352 * 23 + 24:2352 * 23 + 44] = b'BOOT2 = cdrom0:\\SLUS'
    grava(f'{AQUI}/Downloads/Do Outro.iso', b''.join(bytes(x[i + 24:i + 2072]) for i in range(0, len(x), 2352)))
    grava(f'{AQUI}/Downloads/Mundo Verde.z64', r.randbytes(200000))
    with open(f'{AQUI}/Downloads/Deus da Briga.iso', 'wb') as f:
        f.truncate(4_300_000 * 1024)
    folhas = [f'{RAIZ}/tests/e2e/paginas/00{i}.jpg=folha {i}.jpg' for i in (1, 2, 3)]
    roda(f'{RAIZ}/tests/pack/rar.py', f'{AQUI}/HQs - Hellboy.rar', *folhas)
    # Onde a pasta diz que são jogos.
    for i, b in ((1, tres), (2, quatro)):
        roda(f'{RAIZ}/tests/pack/rar.py', os.path.join(FORA, f'd{i}.rar'), b + '=disc.bin')
        shutil.copy(f'{FORA}/d{i}.rar', os.path.join(AQUI, f'Dupla Face (USA) (Disc {i}).rar'))
    grava(f'{AQUI}/PSX/Medalha/EBOOT.PBP', open('/tmp/ps1/ensaio.pbp', 'rb').read())
    roda(f'{RAIZ}/tests/pack/ecm.py', 'disco', f'{FORA}/Leve.bin', '6', '/tmp/ps1/ensaio.bin')
    roda(f'{RAIZ}/tests/pack/ecm.py', 'aperta', f'{FORA}/Leve.bin', f'{AQUI}/PSX/Leve.bin.ecm')
    grava(f'{AQUI}/PSX/Leve.cue', cue('Leve.bin'))
    j = f'{RAIZ}/assets/jogos'
    roda(S7, f'{AQUI}/PSX/Pacote.7z', 'lzma2', '16', f'{j}/renegade-rush.gb=Corrida Renegada (World).gb', f'{j}/shock-lobster.gb=Lagosta Brava (World).gb')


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


def linhas_():
    """Tudo o que está na folha aberta, rolando até o fim."""
    t, antes = [], None
    for _ in range(8):
        agora = textos()
        if agora == antes:
            break
        t += [x for x in agora if x not in t]
        antes = agora
        sh('input swipe 300 760 300 420 400')
        time.sleep(.6)
    for _ in range(4):
        sh('input swipe 300 420 300 780 200')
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
    return [x for x in (sh(f'ls -R {SD}/Android/data/{PKG}/files/Jogos') + sh(f'ls -R /storage/*/Android/data/{PKG}/files/Jogos')).split('\n') if re.search(r'\.(7z|rar|zip|ecm|part|\d\d\d)$|saindo', x)]


def passos(passo):
    @passo('nuvem: a lista acha os jogos em qualquer pasta, e olha por dentro dos que estão em dúvida', 'nuvem')
    def _():
        fecha()
        abre()
        toca('Todos os jogos', exato=True, depois=1.2)
        if acha('Pular', exato=True):
            toca('Pular', exato=True)
        conta()
        mesa(conta={'pasta': AQUI, 'codigo': None})
        lista(entrar=True)
        foto('nuvem-olhando')
        olhado()
        foto('nuvem-lista')
        t = linhas_()
        for x in ('Nave Perdida', 'Torre Alta', 'Dupla Face', 'Medalha', 'Leve', 'Pacote'):
            assert x in t, (x, t)
        for x in ('Guardado', 'Do Outro', 'Deus da Briga', 'Hellboy', 'Falta Um', 'Mundo Verde'):
            assert not any(x in y for y in t), (x, t)
        assert any(y.startswith('PlayStation   ·   2 discos') for y in t) and any(y.startswith('Game Boy   ·   2 jogos') for y in t), t
        assert any(x.startswith('Trazer todos: 6 jogos') for x in t), t
        return next(x for x in t if x.startswith('Trazer todos'))

    @passo('nuvem: "meu jogo não está aqui": os outros arquivos, e o motivo de cada um', 'nuvem')
    def _():
        toca('Meu jogo não está aqui', exato=True, depois=1.2)
        espera('Estes são os outros arquivos')
        foto('nuvem-motivos')
        t = ' '.join(linhas_())
        for nome, motivo in (('Guardado.7z', 'Tem senha'), ('Falta Um.rar', 'falta uma delas'), ('Do Outro.iso', 'não do primeiro PlayStation'), ('Deus da Briga.iso', 'grande demais'), ('Mundo Verde.z64', 'de um videogame que não tem aqui'), ('HQs - Hellboy.rar', 'Dentro há 3 imagens')):
            assert nome in t and motivo in t, (nome, motivo, t)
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

    @passo('nuvem: os outros: dois discos em .rar, EBOOT.PBP, .ecm e um pacote de cartuchos', 'nuvem')
    def _():
        lista()
        olhado()
        t = linhas_()
        assert 'Nave Perdida' not in t and any(x.startswith('Trazer todos: 4 jogos') for x in t), t
        toca('Trazer todos', depois=1)
        chega('Dupla Face', 'Medalha', 'Leve', 'Corrida Renegada', 'Lagosta Brava')
        foto('nuvem-todos')
        assert not fora(), fora()
        abre_jogo('Dupla Face')
        pausa()
        toca('Disco 1 de 2: trocar', exato=True, depois=.8)
        toca('Disco 2', exato=True, depois=2)
        sai()
        for x in ('Medalha', 'Leve', 'Lagosta Brava'):
            topo()
            abre_jogo(x)
            sai()
        lista()
        espera('Todos os jogos que achei lá já estão na estante')
        foto('nuvem-nada-novo')
        toca('OK', exato=True)

    @passo('nuvem: no cartão, os .7z e os .rar também abrem', 'nuvem')
    def _():
        fecha()
        sh(f'mkdir -p {SD}/Jogos')
        roda(S7, f'{FORA}/cartao.7z', 'lzma2', '16', f'{FORA}/1.bin=Ponte de Pedra.bin')
        adb('push', f'{FORA}/cartao.7z', f'{SD}/Jogos/Ponte de Pedra.7z')
        roda(f'{RAIZ}/tests/pack/rar.py', f'{FORA}/cartao.rar', f'{RAIZ}/assets/jogos/tobu-tobu-girl-deluxe.gbc=Menina Pula (World).gbc')
        adb('push', f'{FORA}/cartao.rar', f'{SD}/Jogos/Menina.rar')
        roda(S7, f'{FORA}/ruim.7z', 'lzma2', '16', f'{FORA}/2.bin=Estrada Torta.bin')
        b = bytearray(open(f'{FORA}/ruim.7z', 'rb').read())
        b[len(b) - 400000] ^= 255  # Um pedaço trocado no meio: a lista está inteira, e o disco não.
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
        from jogos import na_estante
        p = na_estante('Estrada Torta')
        ponto(p[0], p[1] - 80 if p[1] > 300 else p[1], 1)
        espera('Este arquivo não abre', 60, exato=True)
        espera('estragado ou incompleto')
        foto('nuvem-estragado')
        toca('OK', exato=True)

    @passo('nuvem: quem já estava aqui fica sabendo, e o botão leva à lista', 'nuvem')
    def _():
        fecha()
        f = f'/data/data/{PKG}/shared_prefs/prefs.xml'
        x = sh(f'cat {f}')
        assert '<int name="novidade" value="190"' in x, x[-900:]
        open('/tmp/prefs.xml', 'w').write(x.replace('<int name="novidade" value="190"', '<int name="novidade" value="140"'))
        adb('push', '/tmp/prefs.xml', '/data/local/tmp/prefs.xml')
        sh(f'cat /data/local/tmp/prefs.xml > {f}')
        abre()
        espera('Novo: todos os seus jogos do MEGA', 15, exato=True)
        time.sleep(2.4)
        foto('novidade-nuvem')
        toca('Ver os meus jogos do MEGA', exato=True, depois=1.5)
        espera('Os seus jogos no MEGA', 30)
        espera('Meu jogo não está aqui', 90, exato=True)
        fecha()
        abre()
        for x in ('Novo: botões feitos para cada jogo', 'Novo: você escolhe como andar', 'Novo: tudo vai junto com o seu dedo', 'Novo: um controle montado por você'):  # As novidades seguintes, uma em cada vez.
            espera(x, 15, exato=True)
            toca('Depois', exato=True)
            fecha()
            abre()
        time.sleep(3)
        assert not acha('Novo: '), textos()[:12]
