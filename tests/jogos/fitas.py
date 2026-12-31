#!/usr/bin/env python3
"""O que cada videogame lê dos botões, quadro por quadro: um programa pequeno para cada um, escrito aqui, que em cada imagem lê o controle como os
jogos leem e desenha o que leu. A tela fica sendo uma fita: um pedacinho por quadro, com um ponto para cada botão.
  fitas.py jogos <pasta>                       faz os programas
  fitas.py confere <pasta> <programa pc> <pasta dos motores>   põe cada um a correr com o que os dedos fizeram (Deslize.java), e compara"""
import os, struct, subprocess, sys

# ---- Os programas ------------------------------------------------------------------------------------------------


class Codigo:
    """Bytes em ordem, com nomes para os lugares."""

    def __init__(self, tamanho, maior):
        self.b, self.nome, self.falta, self.maior, self.p = bytearray(tamanho), {}, [], maior, 0

    def em(self, p):
        self.p = p

    def aqui(self, nome):
        self.nome[nome] = self.p

    def x(self, *textos):
        """Hexadecimal; =nome é o endereço de um lugar, e >nome, a distância até ele."""
        for t in ' '.join(textos).split():
            if t[0] in '=>~':
                self.falta.append((self.p, t[0], t[1:]))
                self.p += {'=': 4 if self.maior else 2, '>': 2 if self.maior else 1, '~': 1}[t[0]]
            else:
                for i in range(0, len(t), 2):
                    self.b[self.p] = int(t[i:i + 2], 16)
                    self.p += 1

    def pronto(self):
        for p, como, nome in self.falta:
            v = self.nome[nome]
            if como == '=':
                self.b[p:p + (4 if self.maior else 2)] = struct.pack('>I' if self.maior else '<H', v)
            elif como == '~':  # a distância curta do 68000 fica no último byte da instrução
                d = v - (p + 1)
                assert -128 <= d < 128 and d, nome
                self.b[p] = d & 255
            elif self.maior:
                self.b[p:p + 2] = struct.pack('>h', v - p)
            else:
                d = v - (p + 1)
                assert -128 <= d < 128, nome
                self.b[p] = d & 255
        return bytes(self.b)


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


def jogos(pasta):
    os.makedirs(pasta, exist_ok=True)
    for nome, dados in (('fita.gba', gba()), ('fita.sfc', snes()), ('fita3.md', mega(False)), ('fita6.md', mega(True))):
        open(f'{pasta}/{nome}', 'wb').write(dados)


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


TELA = {'gba': (240, 160), 'snes': (256, 224), 'md3': (320, 224), 'md6': (320, 224)}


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

QUAIS = {'gba': ('gpsp', 'fita.gba', 'gba'), 'snes': ('snes9x', 'fita.sfc', 'snes'), 'snes-leve': ('snes9xleve', 'fita.sfc', 'snes'), 'md3': ('picodrive', 'fita3.md', 'md3'), 'md6': ('picodrive', 'fita6.md', 'md6')}
OPCOES = {'md6': ['picodrive_input1=6 button pad'], 'md3': ['picodrive_input1=3 button pad']}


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
