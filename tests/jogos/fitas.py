#!/usr/bin/env python3
"""O que cada videogame lê dos botões, quadro por quadro: um programa pequeno para cada um, escrito aqui, que em cada imagem lê o controle como os
jogos leem e desenha o que leu. A tela fica sendo uma fita: um pedacinho por quadro, com um ponto para cada botão.
  fitas.py jogos <pasta>                       faz os programas
  fitas.py confere <pasta> <programa pc> <pasta dos motores>   põe cada um a correr com o que os dedos fizeram (Deslize.java), e compara"""
import os, struct, subprocess, sys, zipfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from fliperama import Codigo

# ---- Os programas ------------------------------------------------------------------------------------------------


def gba():
    """Um ponto por quadro, na cor que os dez botões formam, no modo em que a tela é uma folha de pontos."""
    w = '''E3A00301 E3A01B01 E2811003 E1C010B0 E3A02301 E2822E13 E3A05901 E3A04406 E3A06C96 E1D010B6 E35100A0 1AFFFFFC
        E1D230B0 E1E03003 E1A03B03 E1A03B23 E1833005 E0C430B2 E1D010B6 E35100A0 0AFFFFFC E2566001 1AFFFFF1 EAFFFFEE'''.split()
    r = bytearray(0x10000)
    r[0:4] = struct.pack('<I', 0xea00002e)
    r[0xa0:0xa4] = b'FITA'
    r[0xac:0xb0] = b'ZFTE'
    r[0xb2] = 0x96
    r[0xbd] = -(0x19 + sum(r[0xa0:0xbd])) & 255
    r[0xc0:0xc0 + 4 * len(w)] = b''.join(struct.pack('<I', int(x, 16)) for x in w)
    return bytes(r)


def snes():
    """Um quadradinho por quadro: a primeira linha dele são os oito primeiros botões, a segunda são os outros, e a última diz que foi escrito."""
    c = Codigo(0x8000, False)
    c.x('78 18 FB C210 E220 A2FF1F 9A A980 8D0021 9C0042 9C0B42 9C0C42 9C0521 9C0621 A960 8D0721 9C0B21 9C0D21 9C0D21 A9FF 8D0E21 A903 8D0E21')
    c.x('A901 8D2C21 9C2D21 9C2321 9C2421 9C2521 9C2E21 9C2F21 9C3121 9C3321 A930 8D3021')
    c.x('9C2121 9C2221 9C2221 A9FF 8D2221 A97F 8D2221 A91F 8D2221 9C2221 A9FF 8D2221 A97F 8D2221')
    c.x('A980 8D1521 A20000 8E1621 A20080')
    c.aqui('c1')
    c.x('9C1821 9C1921 CA D0 >c1')
    c.x('A20060 8E1621 A20000 C220')  # O mapa: cada quadradinho no seu lugar.
    c.aqui('m1')
    c.x('8A 8D1821 E8 E08003 D0 >m1 A9FF03')
    c.aqui('m2')
    c.x('8D1821 E8 E00004 D0 >m2 6400 E220 A90F 8D0021 A901 8D0042')
    c.aqui('volta')
    c.x('AD1242 30 >volta')
    c.aqui('v2')
    c.x('AD1242 10 >v2 A04000')
    c.aqui('v3')
    c.x('88 D0 >v3')
    c.aqui('v4')  # O videogame acabou de ler o controle sozinho, como em quase todos os jogos.
    c.x('AD1242 2901 D0 >v4 C220 A500 0A0A0A 8D1621 E220 AD1942 8D1821 9C1921 AD1842 8D1821 9C1921 A00500')
    c.aqui('v5')
    c.x('9C1821 9C1921 88 D0 >v5 9C1821 A9FF 8D1921')
    # O seguinte fica vazio: é onde a fita acaba.
    c.x('C220 A500 1A C98003 D003 A90000 8500 0A0A0A 8D1621 E220 A00800')
    c.aqui('v6')
    c.x('9C1821 9C1921 88 D0 >v6 80 >volta')
    r = bytearray(c.pronto())
    r[0x7fc0:0x7fd5] = b'FITA'.ljust(21)
    r[0x7fd5:0x7fdc] = bytes([0x20, 0, 5, 0, 1, 0, 0])
    r[0x7ffc:0x7ffe] = b'\x00\x80'
    for p in (0x7fe4, 0x7fe6, 0x7fe8, 0x7fea, 0x7fee, 0x7ff4, 0x7ff8, 0x7ffa, 0x7ffe):
        r[p:p + 2] = b'\x00\xff'
    r[0x7f00] = 0x40
    r[0x7fdc:0x7fe0] = b'\xff\xff\x00\x00'
    s = sum(r) & 0xffff
    r[0x7fdc:0x7fe0] = struct.pack('<HH', s ^ 0xffff, s)
    return bytes(r)


def mega(seis):
    """O mesmo, com oito pontos de cor por linha. Com seis botões, o controle é lido oito vezes seguidas, como pede o de verdade."""
    c = Codigo(0x8000, True)
    c.x('00FFFF00 =inicio')
    for v in range(2, 64):
        c.x('=nada')
    cab = b'SEGA MEGA DRIVE (C)FITA 2026.DEC' + b'FITA'.ljust(48) + b'FITA'.ljust(48) + b'GM 00000000-00' + bytes(2) + (b'J6' if seis else b'J').ljust(16)
    c.b[0x100:0x100 + len(cab)] = cab
    c.b[0x1a0:0x1b0] = struct.pack('>4I', 0, 0x7fff, 0xff0000, 0xffffff)
    c.b[0x1f0:0x200] = b'JUE'.ljust(16)
    c.em(0x200)
    c.aqui('nada')
    c.x('4E73')
    c.aqui('inicio')
    c.x('46FC2700 103900A10001 0200000F 67 ~livre 23FC5345474100A14000')
    c.aqui('livre')
    c.x('41F900C00004 43F900C00000 45FA >regs 700F')
    c.aqui('r1')
    c.x('309A 51C8 >r1 20BC40000000 7200 303C7FFF')
    c.aqui('c1')
    c.x('3281 51C8 >c1 20BCC0000000 3281 32BC0EEE 32BC000E 20BC40000010 3281 3281 243C40000003 761B 7201')  # O quadradinho 0 fica vazio: é o do plano de trás.
    c.aqui('y1')
    c.x('2082 7827')
    c.aqui('x1')
    c.x('3281 5241 51CC >x1 068200800000 51CB >y1 47F900A10003 13FC004000A10009 16BC0040')
    c.aqui('tudo')
    c.x('2E3C40200000 3C3C045F')
    c.aqui('quadro')
    c.x('3010 08000003 66 ~quadro')
    c.aqui('espera')
    c.x('3010 08000003 67 ~espera 16BC0040 4E714E71 1413 16BC0000 4E714E71 1613 16BC0040 4602 4603 0242003F 02430030 D643 D643 8443 7A00')
    if seis:
        c.x('4E714E71 16BC0000 4E714E71 16BC0040 4E714E71 16BC0000 4E714E71 16BC0040 4E714E71 1A13 4605 0245000F 16BC0000 4E714E71 16BC0040')
    c.x('2087 3002 6100 >linha 3005 6100 >linha 7804')
    c.aqui('z1')
    c.x('22BC00000000 51CC >z1 22BC22222222 068700200000 2007 02803FFF0000 66 ~segue 5287 02873FFFFFFF 008740000000')
    c.aqui('segue')
    # O seguinte fica vazio.
    c.x('4A46 67 ~ultimo 2087 7807')
    c.aqui('z2')
    c.x('22BC00000000 51CC >z2')
    c.aqui('ultimo')
    c.x('51CE >quadro 6000 >tudo')
    c.aqui('linha')
    c.x('7200 7807')
    c.aqui('l1')
    c.x('E989 0900 67 ~l2 5281')
    c.aqui('l2')
    c.x('51CC >l1 2281 4E75')
    c.aqui('regs')
    c.x('8004 8144 8230 8407 8578 8700 8AFF 8B00 8C81 8D3F 8F02 9001 9100 9200 8300 8600')
    b = bytearray(c.pronto())
    b[0x18e:0x190] = struct.pack('>H', sum(struct.unpack('>%dH' % ((len(b) - 0x200) // 2), bytes(b[0x200:]))) & 0xffff)
    return bytes(b)


def blockout():
    """A placa do blockout, de quatro botões: quatro pontos por quadro, em dezesseis tons."""
    c = Codigo(0x40000, True)
    c.x('001DFFF0 =inicio')
    c.em(0x74)
    c.x('=moeda =imagem')
    c.em(0x400)
    c.aqui('moeda')
    c.x('4E73')
    c.aqui('imagem')
    c.x('48E7FFFE 303900100000 323900100008 4640 4641 024000FF 02410040 E549 8041')
    c.x('3400 E04A 00420F00 3600 E94B 02430F00 0240000F 8640 2079001D4000 30C2 30C3 2008 024001FF 0C400140 6604 41E800C0 23C8001D4000 4CDF7FFF 4E73')
    c.aqui('inicio')
    c.x('46FC2700 41F900280200 303C01FF 7200')
    c.aqui('p1')
    c.x('3401 0242000F C4FC0111 30C2 5241 51C8 >p1 33FC0FFF00280002')
    c.x('41F900180000 70FF 323CFFFF')
    c.aqui('q1')
    c.x('20C0 51C9 >q1 41F900180000 7000 323CFFFF')
    c.aqui('q2')
    c.x('20C0 51C9 >q2 23FC00182000001D4000 46FC2000')
    c.aqui('volta')
    c.x('4E71 60 ~volta')
    b = c.pronto()
    return b[0::2], b[1::2]


def scramble():
    """A placa do scramble, de dois botões e tela em pé: uma letra por quadro, e cada letra desenha os próprios bits."""
    c = Codigo(0x4000, False)
    c.x('F3 310048 ED56 C3 =inicio')
    c.em(0x66)
    # O aviso de cada imagem só volta a tocar depois de desligado e ligado outra vez.
    c.x('F5 C5 E5 AF 320168 3A0070 2A0040 3A0081 2F E63A 47 3A0281 2F E650 0F0F0F0F B0 F680 77 23 7C FE4C 20 03 214048 220040 3600 3E01 320168 E1 C1 F1 ED45')
    c.em(0x100)
    c.aqui('inicio')
    c.x('210048 110148 01FF03 3600 EDB0 210050 110150 01FF00 3600 EDB0 AF 320268 320468 320668 320768 3E9B 320381 214048 220040 3E01 320168')
    c.aqui('volta')
    c.x('3A0070 18 >volta')
    letras = b''.join(bytes([i, i, 0, 0, 0, 0, 0, 0]) for i in range(256))
    return c.pronto(), letras


def jogos(pasta):
    os.makedirs(pasta, exist_ok=True)
    for nome, dados in (('fita.gba', gba()), ('fita.sfc', snes()), ('fita3.md', mega(False)), ('fita6.md', mega(True))):
        open(f'{pasta}/{nome}', 'wb').write(dados)
    a, b = blockout()
    with zipfile.ZipFile(f'{pasta}/blockout.zip', 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('bo29a0-2.bin', a)
        z.writestr('bo29a1-2.bin', b)
        z.writestr('bo29e3-0.bin', bytes.fromhex('F331008818FE').ljust(0x8000, b'\0'))
        z.writestr('bo29e2-0.bin', bytes(0x20000))
        z.writestr('mb7114h.25', bytes(0x100))
    p, letras = scramble()
    with zipfile.ZipFile(f'{pasta}/scramble.zip', 'w', zipfile.ZIP_DEFLATED) as z:
        for i, n in enumerate('defhjlmp'):
            z.writestr(f'2{n}.k', p[i * 0x800:(i + 1) * 0x800])
        for n in 'cde':
            z.writestr(f'5{n}', bytes.fromhex('F331008418FE').ljust(0x800, b'\0'))
        z.writestr('5f.k', letras)
        z.writestr('5h.k', letras)
        z.writestr('82s123.6e', bytes(0 if i % 4 == 0 else 0xff for i in range(32)))


# ---- O que ficou na tela ---------------------------------------------------------------------------------------------


def nomes(botoes, lados):
    """Como o app os diz: os botões por ordem, e para onde o direcional vai: cima, baixo, esquerda, direita."""
    return ('+'.join(sorted(botoes)) + (' ' if botoes and lados else '') + ''.join(x for x in 'cbed' if x in lados))


def _fila(quadros):
    """A fita dá a volta: o que está depois do vazio é o mais antigo."""
    if None not in quadros:
        return quadros
    i = quadros.index(None)
    return [q for q in quadros[i:] + quadros[:i] if q is not None]


def _dos(bits, tabela):
    b, l = [], []
    for i, n in enumerate(tabela):
        if n and bits >> i & 1:
            (l if n in 'cbed' else b).append(n)
    return nomes(b, l)


TELA = {'gba': (240, 160), 'snes': (256, 224), 'md3': (320, 224), 'md6': (320, 224), 'blockout': (320, 240), 'scramble': (224, 256)}


def le(im, sistema):
    """Os botões que o programa leu em cada quadro, do primeiro ao último, pela imagem do jogo. A foto do app é a mesma imagem, com cada
    ponto repetido algumas vezes."""
    im = im.convert('RGB')
    if im.size != TELA[sistema]:
        w, h = TELA[sistema]
        assert im.width >= w and im.height >= h, (sistema, im.size)
        grande = im.load()
        pequena = im.resize((w, h))
        ponto = pequena.load()
        for y in range(h):
            for x in range(w):
                ponto[x, y] = grande[int((x + .5) * im.width / w), int((y + .5) * im.height / h)]
        im = pequena
    w, h = im.size
    ponto = im.load()
    r = []
    if sistema == 'gba':
        for i in range(w * h):
            a, b, c = ponto[i % w, i // w]
            v = a >> 3 | b >> 3 << 5 | c >> 3 << 10
            if not v >> 14 & 1:
                break
            r.append(_dos(v, ['A', 'B', '', '', 'd', 'e', 'c', 'b', 'R', 'L']))
        return r
    if sistema in ('snes', 'md3', 'md6'):
        n, linhas = w // 8, 28
        for i in range(n * linhas):
            x, y = i % n * 8, i // n * 8
            fim = ponto[x + 3, y + 7]
            if not (fim[0] > 160 and fim[1] < 90):
                r.append(None)
                continue
            linha = lambda k: sum((ponto[x + j, y + k][1] > 128) << 7 - j for j in range(8))
            v = linha(0) | linha(1) << 8
            r.append(_dos(v, ['d', 'e', 'b', 'c', '', '', 'Y', 'B', '', '', '', '', 'R', 'L', 'X', 'A'] if sistema == 'snes' else ['c', 'b', 'e', 'd', 'B', 'C', 'A', '', 'Z', 'Y', 'X', '']))
        return _fila(r)
    if sistema == 'blockout':
        for i in range(80 * (h - 8)):
            x, y = i % 80 * 4, i // 80 + 8
            t = [round(ponto[x + j, y][1] / 17) for j in range(4)]
            if t[0] < 14:
                break
            r.append(_dos(t[1] << 8 | t[2] << 4 | t[3], ['d', 'e', 'c', 'b', '4', '2', '3', '', '1']))
        return r
    ponto = im.transpose(2).load()  # A tela em pé: a imagem vem virada, com a esquerda em cima.
    for i in range(32 * 28):
        x, y = i % 32 * 8, i // 32 * 8
        v = sum((ponto[x + j, y][1] > 100) << 7 - j for j in range(8))
        r.append(_dos(v, ['c', '2', 'b', '1', 'd', 'e']) if v >> 7 else None)
    return _fila(r)


def resumo(quadros):
    """A mesma coisa, com quantos quadros seguidos cada uma durou."""
    r = []
    for q in quadros:
        if r and r[-1][0] == q:
            r[-1][1] += 1
        else:
            r.append([q, 1])
    return r


# ---- Dos dedos ao jogo ---------------------------------------------------------------------------------------------------

QUAIS = {'gba': ('gpsp', 'fita.gba', 'gba'), 'snes': ('snes9x', 'fita.sfc', 'snes'), 'snes-leve': ('snes9xleve', 'fita.sfc', 'snes'), 'md3': ('picodrive', 'fita3.md', 'md3'), 'md6': ('picodrive', 'fita6.md', 'md6'), 'mame4': ('mame', 'blockout.zip', 'blockout'), 'mame2': ('mame', 'scramble.zip', 'scramble')}
OPCOES = {'md6': ['picodrive_input1=6 button pad'], 'md3': ['picodrive_input1=3 button pad'], 'mame4': ['mame2003-plus_skip_disclaimer=enabled', 'mame2003-plus_skip_warnings=enabled'], 'mame2': ['mame2003-plus_skip_disclaimer=enabled', 'mame2003-plus_skip_warnings=enabled']}


def confere(pasta, pc, motores):
    from PIL import Image
    ruins = 0
    for nome, (motor, jogo, sistema) in QUAIS.items():
        so = f'{motores}/lib{motor}.so'
        if not os.path.exists(so):
            print(f'{nome}: sem o motor {motor}')
            ruins += 1
            continue
        fita = 'snes' if nome == 'snes-leve' else nome
        saida = f'{pasta}/saiu-{nome}'
        r = subprocess.run([pc, so, f'{pasta}/{jogo}', saida, '0', f'fita={pasta}/{fita}.fita', *OPCOES.get(nome, [])], capture_output=True, stdin=subprocess.DEVNULL)
        quer = []
        for l in open(f'{pasta}/{fita}.txt', encoding='utf-8'):
            de, n, tem, _ = l.rstrip('\n').split('|')
            quer += [tem] * int(n)
        try:
            veio = le(Image.open(f'{saida}/fita.png'), sistema)
        except (OSError, AssertionError) as e:
            print(f'{nome}: não deu para ler a fita: {e}\n{r.stdout.decode(errors="replace")[-600:]}{r.stderr.decode(errors="replace")[-600:]}')
            ruins += 1
            continue
        # O jogo começa alguns quadros depois do motor: o primeiro botão acerta os dois.
        a, b = next(i for i, x in enumerate(quer) if x), next((i for i, x in enumerate(veio) if x), 0)
        n = len(quer) - a - 3  # Os últimos podem ainda não ter chegado à tela.
        certo = veio[b:b + n] == quer[a:a + n]
        print(f'{nome}: {n} quadros lidos pelo jogo, ' + ('todos iguais ao que os dedos fizeram' if certo else 'DIFERENTES'))
        if not certo:
            ruins += 1
            print('   quer ', resumo(quer[a:a + n])[:60])
            print('   veio ', resumo(veio[b:b + n])[:60])
    return ruins


if __name__ == '__main__':
    if sys.argv[1] == 'jogos':
        jogos(sys.argv[2])
    else:
        jogos(sys.argv[2])
        sys.exit(1 if confere(*sys.argv[2:5]) else 0)
