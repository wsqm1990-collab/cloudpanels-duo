#!/usr/bin/env python3
"""Um disco de PlayStation 1 feito aqui, só para ensaiar: um triângulo que gira de cor, um quadrado que obedece ao controle
e um som. Uso: ps1.py pasta. Faz ensaio.exe (o programa solto), ensaio.bin e ensaio.cue (o disco, com o mesmo programa),
ensaio.iso (só os dados) e ensaio.pbp (dois discos num arquivo só, apertados)."""
import os, struct, sys, zlib

R = {n: i for i, n in enumerate('zero at v0 v1 a0 a1 a2 a3 t0 t1 t2 t3 t4 t5 t6 t7 s0 s1 s2 s3 s4 s5 s6 s7 t8 t9 k0 k1 gp sp fp ra'.split())}


class Monta:
    """O bastante da língua do processador para este programa. Cada desvio leva a sua instrução vazia depois."""

    def __init__(self, base):
        self.base, self.w, self.nomes, self.falta = base, [], {}, []

    def aqui(self, nome):
        self.nomes[nome] = self.base + 4 * len(self.w)

    def i(self, op, rs, rt, v):
        self.w.append(op << 26 | R[rs] << 21 | R[rt] << 16 | v & 0xffff)

    def r(self, f, rd, rs, rt, sa=0):
        self.w.append(R[rs] << 21 | R[rt] << 16 | R[rd] << 11 | sa << 6 | f)

    def li(self, rt, v):
        v &= 0xffffffff
        self.i(15, 'zero', rt, v >> 16)
        self.i(13, rt, rt, v)

    def soma(self, rt, rs, v): self.i(9, rs, rt, v)
    def e(self, rt, rs, v): self.i(12, rs, rt, v)
    def ou(self, rd, rs, rt): self.r(37, rd, rs, rt)
    def mais(self, rd, rs, rt): self.r(33, rd, rs, rt)
    def esq(self, rd, rt, n): self.r(0, rd, 'zero', rt, n)
    def dir(self, rd, rt, n): self.r(2, rd, 'zero', rt, n)
    def lw(self, rt, v, rs): self.i(35, rs, rt, v); self.nada()
    def lhu(self, rt, v, rs): self.i(37, rs, rt, v); self.nada()
    def lbu(self, rt, v, rs): self.i(36, rs, rt, v); self.nada()
    def sw(self, rt, v, rs): self.i(43, rs, rt, v)
    def sh(self, rt, v, rs): self.i(41, rs, rt, v)
    def sb(self, rt, v, rs): self.i(40, rs, rt, v)
    def nada(self): self.w.append(0)

    def salta(self, op, rs, rt, nome):
        self.falta.append((len(self.w), nome, 0))
        self.i(op, rs, rt, 0)
        self.nada()

    def igual(self, rs, rt, nome): self.salta(4, rs, rt, nome)
    def outro(self, rs, rt, nome): self.salta(5, rs, rt, nome)

    def vai(self, nome, liga=False):
        self.falta.append((len(self.w), nome, 1))
        self.w.append((3 if liga else 2) << 26)
        self.nada()

    def volta(self):
        self.r(8, 'zero', 'ra', 'zero')
        self.nada()

    def pronto(self):
        for at, nome, longe in self.falta:
            v = self.nomes[nome]
            self.w[at] |= v >> 2 & 0x3ffffff if longe else (v - self.base - 4 * at - 4) // 4 & 0xffff
        return struct.pack('<%dI' % len(self.w), *self.w)


def programa(treme=False, anda=None):
    """treme: com o controle que tem dois motores, que tremem com o ✕ (o pesado) e com o ○ (o leve).
    anda: um quadrado azul fica onde o analógico da esquerda aponta, e uma luz vermelha acende quando o jogo o ouve. 'novo' é um jogo que
    conhece esse controle e liga o analógico sozinho; 'velho' é um que só o ouve se quem joga apertar o botão ANALOG."""
    m = Monta(0x80010000)
    m.li('sp', 0x801ffff0)
    m.li('s0', 0x1f801800)  # As portas do chip de imagem ficam em 0x1810 e 0x1814.
    m.li('t0', 0x1f801070)
    m.sw('zero', 4, 't0')  # Sem interrupções: aqui tudo é perguntado.
    for v in (0x00000000, 0x04000000, 0x05000000, 0x06000000 | 0x260 | (0x260 + 320 * 8) << 12, 0x07000000 | 0x10 | 0x100 << 10, 0x08000001, 0x03000000):
        m.li('t0', v)
        m.sw('t0', 0x14, 's0')
    for v in (0xe1000400, 0xe3000000, 0xe4000000 | 319 | 239 << 10, 0xe5000000):
        m.li('t0', v)
        m.sw('t0', 0x10, 's0')
    # O som: uma onda quadrada que não acaba, na primeira voz.
    m.li('s1', 0x1f801c00)
    for onde, v in ((0x180, 0x3fff), (0x182, 0x3fff), (0x1aa, 0xc000), (0x1a6, 0x200), (0x1ac, 4)):
        m.li('t0', v)
        m.sh('t0', onde, 's1')
    onda = bytes([0x00, 0x06]) + bytes([0x77] * 7 + [0x99] * 7) + bytes([0x00, 0x03]) + bytes([0x77] * 7 + [0x99] * 7)
    for k in range(0, 32, 2):
        m.li('t0', onda[k] | onda[k + 1] << 8)
        m.sh('t0', 0x1a8, 's1')
    m.li('t0', 0xc010)
    m.sh('t0', 0x1aa, 's1')
    m.li('t1', 20000)
    m.aqui('espera do som')
    m.soma('t1', 't1', -1)
    m.outro('t1', 'zero', 'espera do som')
    for onde, v in ((0, 0x2fff), (2, 0x2fff), (4, 0x0800), (6, 0x200), (8, 0x00ff), (10, 0x1fc0), (14, 0x200), (0x188, 1)):
        m.li('t0', v)
        m.sh('t0', onde, 's1')
    m.li('gp', 0x8080)  # onde está o analógico
    m.li('fp', 0)
    m.li('s2', 0)  # quantas imagens já foram
    m.li('s3', 150)  # o quadrado
    m.li('s4', 180)
    m.li('s6', 0x1f801040)  # o controle
    for onde, v in ((8, 0x0d), (14, 0x88)):
        m.li('t0', v)
        m.sh('t0', onde, 's6')

    m.aqui('imagem')
    m.li('t0', 0x02301808)
    m.sw('t0', 0x10, 's0')
    m.sw('zero', 0x10, 's0')
    m.li('t0', 240 << 16 | 320)
    m.sw('t0', 0x10, 's0')
    # Um triângulo com uma cor em cada ponta, que muda com o tempo.
    m.e('t1', 's2', 0xff) if not anda else m.li('t1', 0x40)  # Parado, para não se confundir com os quadrados.
    m.li('t0', 0x300000ff)
    m.esq('t2', 't1', 8)
    m.ou('t0', 't0', 't2')
    m.sw('t0', 0x10, 's0')
    m.li('t0', 30 << 16 | 160)
    m.sw('t0', 0x10, 's0')
    m.li('t0', 0x0000ff00)
    m.ou('t0', 't0', 't1')
    m.sw('t0', 0x10, 's0')
    m.li('t0', 150 << 16 | 60)
    m.sw('t0', 0x10, 's0')
    m.li('t0', 0x00ff0000)
    m.ou('t0', 't0', 't2')
    m.sw('t0', 0x10, 's0')
    m.li('t0', 150 << 16 | 260)
    m.sw('t0', 0x10, 's0')
    # O quadrado, de 20 por 20.
    m.li('t0', 0x6000ffff)
    m.sw('t0', 0x10, 's0')
    m.esq('t0', 's4', 16)
    m.ou('t0', 't0', 's3')
    m.sw('t0', 0x10, 's0')
    m.li('t0', 20 << 16 | 20)
    m.sw('t0', 0x10, 's0')

    if anda:
        # O azul: de 32 a 287 para a direita, e de 20 a 212 para baixo. No meio, em 160 e 116.
        m.li('t0', 0x60ffff00)
        m.sw('t0', 0x10, 's0')
        m.e('t0', 'gp', 0xff)
        m.soma('t0', 't0', 32)
        m.dir('t1', 'gp', 8)
        m.dir('t2', 't1', 2)
        m.r(35, 't1', 't1', 't2')
        m.soma('t1', 't1', 20)
        m.esq('t1', 't1', 16)
        m.ou('t0', 't0', 't1')
        m.sw('t0', 0x10, 's0')
        m.li('t0', 12 << 16 | 12)
        m.sw('t0', 0x10, 's0')
        # A luz do botão ANALOG.
        m.li('t0', 0x60303030)
        m.li('t1', 0x73)
        m.outro('fp', 't1', 'apagada')
        m.li('t0', 0x600000ff)
        m.aqui('apagada')
        m.sw('t0', 0x10, 's0')
        m.li('t0', 6 << 16 | 300)
        m.sw('t0', 0x10, 's0')
        m.li('t0', 10 << 16 | 10)
        m.sw('t0', 0x10, 's0')

    # Até a tela ser desenhada outra vez.
    m.li('t3', 0x1f801070)
    m.aqui('espera da tela')
    m.lw('t0', 0, 't3')
    m.e('t0', 't0', 1)
    m.igual('t0', 'zero', 'espera da tela')
    m.li('t0', 0xfffffffe)
    m.sw('t0', 0, 't3')
    m.soma('s2', 's2', 1)

    if treme or anda == 'novo':
        # Na imagem 40, o jogo se apresenta ao controle: entra nos ajustes dele, diz que quer os dois motores, e sai.
        m.li('t0', 40)
        m.outro('s2', 't0', 'apresentado')
        for frase in ((1, 0x43, 0, 1, 0), (1, 0x44, 0, 1, 3, 0, 0, 0, 0), (1, 0x4d, 0, 0, 1, 0xff, 0xff, 0xff, 0xff), (1, 0x43, 0, 0, 0, 0, 0, 0, 0)):
            m.li('t0', 0x1003)
            m.sh('t0', 10, 's6')
            m.vai('pausa', True)
            for v in frase:
                m.li('a0', v)
                m.vai('troca', True)
            m.sh('zero', 10, 's6')
            m.vai('pausa', True)
        m.li('s7', 0xffff)
        m.aqui('apresentado')
    # O controle: cinco bytes vão, cinco vêm; os dois últimos dizem o que está apertado, com 0.
    m.li('t0', 0x1003)
    m.sh('t0', 10, 's6')
    m.li('t1', 300)
    m.aqui('espera do controle')
    m.soma('t1', 't1', -1)
    m.outro('t1', 'zero', 'espera do controle')
    m.li('s5', 0)
    for n, v in enumerate((1, 0x42, 0, 0, 0)):
        m.li('a0', v)
        if treme and n > 2:
            # O motor leve é um sim ou não, com o ○; e o pesado tem força: muita com o ✕, média com o △, pouca com o □.
            # Vale o que estava apertado antes.
            m.li('a0', 0)
            for bit, onde in ((13, (0,)),) if n == 3 else ((14, (7, 6)), (12, (6, 5, 4)), (15, (6,))):
                m.dir('t0', 's7', bit)
                m.i(14, 't0', 't0', 1)
                m.e('t0', 't0', 1)
                for b in onde:
                    m.esq('t1', 't0', b)
                    m.ou('a0', 'a0', 't1')
        m.vai('troca', True)
        if (treme or anda) and n == 1:
            m.ou('fp', 'v0', 'zero')  # Que controle é: 0x73 é o que tem analógicos ligados.
        if n == 3:
            m.ou('s5', 's5', 'v0')
        if n == 4:
            m.esq('v0', 'v0', 8)
            m.ou('s5', 's5', 'v0')
    if treme:
        for n in range(4):
            m.li('a0', 0)
            m.vai('troca', True)
            if n == 2:  # O analógico da esquerda, para a direita: o quadrado anda o dobro.
                m.li('t0', 0x73)
                m.outro('fp', 't0', 'sem analógico')
                m.dir('t0', 'v0', 6)
                m.li('t1', 3)
                m.outro('t0', 't1', 'sem analógico')
                m.soma('s3', 's3', 3)
                m.aqui('sem analógico')
        m.ou('s7', 's5', 'zero')
    if anda:
        for n in range(4):
            m.li('a0', 0)
            m.vai('troca', True)
            if n == 2:
                m.e('gp', 'v0', 0xff)
            if n == 3:
                m.e('v0', 'v0', 0xff)
                m.esq('v0', 'v0', 8)
                m.ou('gp', 'gp', 'v0')
        m.li('t0', 0x73)
        m.igual('fp', 't0', 'ouve')
        m.li('gp', 0x8080)
        m.aqui('ouve')
    m.sh('zero', 10, 's6')
    m.igual('s5', 'zero', 'imagem')
    for bit, quem, quanto in ((4, 's4', -3), (5, 's3', 3), (6, 's4', 3), (7, 's3', -3)):
        m.dir('t0', 's5', bit)
        m.e('t0', 't0', 1)
        m.outro('t0', 'zero', f'solto {bit}')
        m.soma(quem, quem, quanto)
        m.aqui(f'solto {bit}')
    m.vai('imagem')

    if treme or anda == 'novo':
        m.aqui('pausa')
        m.li('t1', 900)
        m.aqui('espera da pausa')
        m.soma('t1', 't1', -1)
        m.outro('t1', 'zero', 'espera da pausa')
        m.volta()
    m.aqui('troca')
    m.sb('a0', 0, 's6')
    m.li('t1', 2000)
    m.aqui('espera do byte')
    m.soma('t1', 't1', -1)
    m.igual('t1', 'zero', 'veio')
    m.lhu('t0', 4, 's6')
    m.e('t0', 't0', 2)
    m.igual('t0', 'zero', 'espera do byte')
    m.aqui('veio')
    m.lbu('v0', 0, 's6')
    m.li('t1', 250)
    m.aqui('respiro')
    m.soma('t1', 't1', -1)
    m.outro('t1', 'zero', 'respiro')
    m.volta()
    c = m.pronto()
    c += bytes(-len(c) % 2048)
    h = bytearray(2048)
    h[:8] = b'PS-X EXE'
    struct.pack_into('<4I', h, 0x10, 0x80010000, 0, 0x80010000, len(c))
    struct.pack_into('<2I', h, 0x30, 0x801ffff0, 0)
    h[0x4c:0x4c + 33] = b'CLOUDE OS: programa so de ensaio.'
    return bytes(h) + c


def dois(n): return struct.pack('<I', n) + struct.pack('>I', n)
def meio(n): return struct.pack('<H', n) + struct.pack('>H', n)


def registro(nome, onde, tamanho, pasta):
    n = nome if isinstance(nome, bytes) else nome.encode()
    r = bytes([0]) + dois(onde) + dois(tamanho) + bytes([126, 1, 1, 0, 0, 0, 0, 2 if pasta else 0, 0, 0]) + meio(1) + bytes([len(n)]) + n + (b'\0' if len(n) % 2 == 0 else b'')
    return bytes([len(r) + 1]) + r


def disco(exe):
    """O desenho de um CD com dois arquivos: o que diz por onde começar, e o programa."""
    cnf = b'BOOT = cdrom:\\ENSAIO.EXE;1\r\nTCB = 4\r\nEVENT = 10\r\nSTACK = 801FFFF0\r\n'
    raiz, um, dois_ = 22, 23, 24
    setores = 2200  # Uns cinco megabytes: nenhum jogo de verdade é menor.
    pasta = registro(b'\0', raiz, 2048, True) + registro(b'\1', raiz, 2048, True) + registro('ENSAIO.EXE;1', dois_, len(exe), False) + registro('SYSTEM.CNF;1', um, len(cnf), False)
    v = bytearray(2048)
    v[0:8] = b'\1CD001\1\0'
    v[8:40] = b'PLAYSTATION'.ljust(32)
    v[40:72] = b'ENSAIO'.ljust(32)
    v[80:88] = dois(setores)
    v[120:124], v[124:128], v[128:132] = meio(1), meio(1), meio(2048)
    v[132:140] = dois(10)
    v[140:148] = struct.pack('<2I', 18, 0)
    v[148:156] = struct.pack('>2I', 20, 0)
    v[156:190] = registro(b'\0', raiz, 2048, True)
    v[190:813] = b' ' * 623
    v[881] = 1
    v[1024:1032] = b'CD-XA001'
    fim = bytearray(2048)
    fim[0:7] = b'\xffCD001\1'
    caminhos = lambda m: (bytes([1, 0]) + struct.pack(m + 'IH', raiz, 1) + b'\0\0').ljust(2048, b'\0')
    s = {16: bytes(v), 17: bytes(fim), 18: caminhos('<'), 20: caminhos('>'), raiz: pasta.ljust(2048, b'\0'), um: cnf.ljust(2048, b'\0')}
    for i in range(0, len(exe), 2048):
        s[dois_ + i // 2048] = exe[i:i + 2048].ljust(2048, b'\0')
    o = bytearray()
    bcd = lambda n: n // 10 << 4 | n % 10
    for n in range(setores):
        a = n + 150
        o += b'\0' + b'\xff' * 10 + b'\0' + bytes([bcd(a // 4500), bcd(a // 75 % 60), bcd(a % 75), 2]) + bytes([0, 0, 8, 0] * 2) + s.get(n, bytes(2048)) + bytes(280)
    return bytes(o)


def pbp(discos):
    """Como o PSP guarda os jogos de PlayStation: uma tabela com o começo de cada disco, e cada disco em pedaços apertados."""
    bcd = lambda n: n // 10 << 4 | n % 10
    msf = lambda n: bytes([bcd(n // 4500), bcd(n // 75 % 60), bcd(n % 75)])
    corpo, tabela = bytearray(0x8000), []
    for d in discos:
        tabela.append(len(corpo))
        o = bytearray(0x100000)
        o[0:12] = b'PSISOIMG0000'
        fim = len(d) // 2352 + 150
        faixa = lambda tipo, a, b: bytes([tipo, 0, 0]) + a + b'\0' + b
        o[0x800:0x800 + 40] = faixa(0x41, bytes(3), bytes([1, 0, 0])) + faixa(0x41, bytes(3), bytes([1, 0, 0])) + faixa(0x41, bytes(3), msf(fim)) + faixa(0x41, bytes(3), msf(150))
        pedaco, at = 16 * 2352, 0
        for i in range(0, len(d), pedaco):
            x = d[i:i + pedaco].ljust(pedaco, b'\0')
            z = zlib.compressobj(6, zlib.DEFLATED, -15)
            x = z.compress(x) + z.flush()
            n = 0x4000 + i // pedaco * 32
            struct.pack_into('<2I', o, n, at, len(x))
            o += x
            at += len(x)
        corpo += o
    corpo[0:16] = b'PSTITLEIMG000000'
    struct.pack_into(f'<{len(tabela)}I', corpo, 0x200, *tabela)
    return b'\0PBP' + struct.pack('<9I', 0x10000, *[0x28] * 7, 0x28) + bytes(corpo)


if __name__ == '__main__':
    onde = sys.argv[1]
    os.makedirs(onde, exist_ok=True)
    exe = programa()
    open(f'{onde}/ensaio.exe', 'wb').write(exe)
    d = disco(exe)
    open(f'{onde}/ensaio.bin', 'wb').write(d)
    open(f'{onde}/ensaio.iso', 'wb').write(b''.join(d[i + 24:i + 2072] for i in range(0, len(d), 2352)))
    open(f'{onde}/ensaio.pbp', 'wb').write(pbp([d, d]))
    open(f'{onde}/ensaio.cue', 'w').write('FILE "ensaio.bin" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n')
    for quem in ('novo', 'velho'):
        open(f'{onde}/anda-{quem}.bin', 'wb').write(disco(programa(anda=quem)))
        open(f'{onde}/anda-{quem}.cue', 'w').write(f'FILE "anda-{quem}.bin" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n')
    print({f: os.path.getsize(f'{onde}/{f}') for f in sorted(os.listdir(onde)) if f.startswith(('ensaio', 'anda'))})
