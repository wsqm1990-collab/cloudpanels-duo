#!/usr/bin/env python3
"""Dois programas pequenos, escritos aqui, para placas de fliperama de verdade: os jogos de fliperama têm dono, e nenhum pode vir com o
ensaio. Um é da placa do pacman (um Z80, tela em pé); o outro, da do blockout (um 68000 e um Z80, tela deitada). Cada um faz contas com
muitas instruções do processador e põe o resultado na tela, para a última imagem só ser igual quando todas elas deram certo; e anda com
a alavanca. Uso: fliperama.py <pasta>"""
import math, os, random, struct, sys, zipfile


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


def z80():
    c = Codigo(0x4000, False)
    c.x('F3 ED56 31F04F AF 320050 320350 C3 =inicio')
    # A cada imagem: o cão de guarda, a alavanca, o boneco e o som.
    c.em(0x38)
    c.x('F5 C5 E5 AF 320050 32C050 21104E 34 3A0050 2F 47 21114E CB48 28 01 34 CB50 28 01 35 23 CB40 28 01 34 CB58 28 01 35')
    c.x('3E04 32F24F 3E05 32F34F 3A114E 326250 3A124E 326350 3A4050 2F E620 28 02 3E0F 325550 3E01 320050 E1 C1 F1 FB ED4D')
    c.em(0x100)
    c.aqui('inicio')
    c.x('210040 010004')  # os desenhos
    c.aqui('a1')
    c.x('7D AC 77 23 0B 78 B1 20 >a1')
    c.x('210044 010004')  # e as cores deles
    c.aqui('a2')
    c.x('7D CB3F CB3F CB3F E61F 77 23 0B 78 B1 20 >a2')
    c.x('3E40 32114E 3E60 32124E AF 32104E')
    # As contas: de 8 bits, por índice, em decimal, com um bit de cada vez, de 16 bits e de blocos.
    c.x('DD21004C FD21804C 0640 3E5A')
    c.aqui('t1')
    c.x('80 DD7705 DDCB0506 DDCB05C6 DD8605 27 FD7703 FDCB030E FDAE03 CB2F CE37 ED44 DDCB054E 28 01 3C FDCB0396 FD9603 DD23 FD23 10 >t1')
    c.x('32004D 213412 112143 ED5A ED52 19 EB 29 22014D 21404C ED6F ED67 32034D 21004C 11004E 011000 EDB0 210F4C 111F4E 011000 EDB8')
    c.x('210040 0E40 0620 3E11 EDB1 32044D 3E77 07 17 0F 1F 32054D 08 3E99 08 D9 01CDAB D9 3A054D 32064D ED5F E600 32074D')
    c.x('21004C 114040 01C000 EDB0 21004D 114042 010800 EDB0')
    # O som: uma onda, a nota e, com o botão de começar, o volume.
    c.x('3E01 324550 3E00 325050 3E08 325150 3E02 325250 AF 325350 325450 3E01 320150 320050 FB')
    c.aqui('volta')
    c.x('76 18 >volta')
    return c.pronto()


def m68000():
    c = Codigo(0x40000, True)
    c.x('001DFFF0 =inicio')
    c.em(0x74)
    c.x('=moeda =imagem')
    c.em(0x400)
    c.aqui('moeda')
    c.x('4E73')
    c.aqui('imagem')
    c.x('48E7FFFE 3039001D4000 3239001D4002 7400 6100 >bloco 363900100000')
    for bit, conta in ((0, '5240'), (1, '5340'), (2, '5341'), (3, '5241')):
        c.x('0803%04X 6602 %s' % (bit, conta))
    c.x('33C0001D4000 33C1001D4002 343C00FF 6100 >bloco 5279001D4004 4CDF7FFF 4E73')
    c.aqui('bloco')
    c.x('41F900200000 3801 EF4C D840 D840 D0C4 7A0F')
    c.aqui('b1')
    c.x('3082 31420002 41E80080 51CD >b1 4E75')
    c.aqui('inicio')
    c.x('46FC2700 41F900280200 303C01FF 7200')
    c.aqui('p1')
    c.x('3401 C4FC0123 02420FFF 30C2 5241 51C8 >p1 33FC0FFF00280002')
    # Primeiro tudo de uma cor: a placa só desenha o que muda.
    c.x('41F900180000 70FF 323CFFFF')
    c.aqui('q1')
    c.x('20C0 51C9 >q1 41F9001A0000 7000 323C7FFF')
    c.aqui('q2')
    c.x('20C0 51C9 >q2 41F900180000 7200')
    c.aqui('y1')
    c.x('7400')
    c.aqui('x1')
    c.x('3602 B343 3803 E14C 8644 30C3 5242 0C420100 66 ~x1 5241 0C410100 66 ~y1')
    c.x('33FC0014001D4000 33FC0060001D4002 4279001D4004')
    # As contas, em seis grupos, cada um com a sua soma: assim dá para ver qual deles está errado, se um estiver.
    soma = lambda i, d: 'D%XB9%08X' % (2 * d + 1, 0x1D5400 + 4 * i)
    gira = lambda i: 'E7F9%08X' % (0x1D5400 + 4 * i)
    c.x('43F9001D5000 45F9001D5400 7005')
    c.aqui('z1')
    c.x('429A 51C8 >z1 7E00 2C3C12345678 7A1F')
    c.aqui('t1')
    # Vezes e dividir, sem e com sinal.
    c.x('2006 C0C5', soma(0, 0), '2206 E089 82FC0137', soma(0, 1), '2406 E082 85FCF37B', soma(0, 2), 'C1C6', soma(0, 0), gira(0))
    # Girar e empurrar bits, com o que sobra passando de uma conta para a outra.
    c.x('2606 EF9B E743 E493 EA6B E313', soma(1, 3), '4843 4883 48C3', soma(1, 3), gira(1))
    # Contas em decimal.
    c.x('2006 0200 0077 2206 E089 0201 0077 7400 44FC0010 C300 55C2', soma(2, 1), soma(2, 2), '44FC0010 8300 4800', soma(2, 1), soma(2, 0), gira(2))
    # Um bit de cada vez, trocar o sinal, e somar com o que sobrou.
    c.x('2606 0843000D 0BC3 7400 0103 56C2 4443 44FC0010 4083 4603', soma(3, 3), soma(3, 2), '44FC0010 D786 9746', soma(3, 3), gira(3))
    # A memória, de todos os jeitos, e a pilha.
    c.x('3005 E548 23860000 28310000 48E7FC00 4CDF003F 4E55FFF8 2B46FFFC D8ADFFFC 4E5D', soma(4, 4), '0DC90200 09490200 13460301 18290301', soma(4, 4), gira(4))
    # Comparar e pular.
    c.x('7400 0C86 40000000 6502 5242 0C86 F0000000 6E02 5442 BC84 6D02 5842', soma(5, 2), gira(5))
    c.x('EB9E 06869E3779B9 51CD >t1')
    c.x('41F9001D5000 43F9001D5100 701F')
    c.aqui('t2')
    c.x('22D8 51C8 >t2 41F9001D5000 43F9001D5100 703F')
    c.aqui('t3')
    c.x('B388 56C8 >t3', soma(5, 0), '4AF9001D5200 4E71')
    # O resultado vai para a tela: um quadradinho por bit, uma linha por grupo.
    c.x('41F900186000 47F9001D5400 7405')
    c.aqui('m0')
    c.x('2E1B 701F')
    c.aqui('m1')
    c.x('E39F 55C1 4881 3081 31410002 31410004 41E80008 51C8 >m1 41E81300 51CA >m0 46FC2000')
    # Depois, o processador fica ocupado o tempo todo, como nos jogos, sem mudar o que se vê.
    c.aqui('volta')
    c.x('43F9001D6000 303C03FF 7200')
    c.aqui('v1')
    c.x('3401 C5C0 D481 3282 0A42 00FF 32C2 5241 51C8 >v1 60 ~volta')
    b = c.pronto()
    return b[0::2], b[1::2]


def desenhos(sorte, n):
    return bytes(sorte.getrandbits(8) for _ in range(n))


def main(pasta):
    os.makedirs(pasta, exist_ok=True)
    sorte = random.Random(1978)
    p = z80()
    cores = bytes([0] + [sorte.getrandbits(8) | 0x24 for _ in range(31)])
    tabela = bytes(0 if i % 4 == 0 else sorte.randrange(1, 16) for i in range(256))
    onda = bytes(round(7.5 + 7.5 * math.sin(i % 32 / 32 * 6.2832)) for i in range(256))
    with zipfile.ZipFile(os.path.join(pasta, 'pacman.zip'), 'w', zipfile.ZIP_DEFLATED) as z:
        for i, n in enumerate('efhj'):
            z.writestr('pacman.6' + n, p[i * 0x1000:(i + 1) * 0x1000])
    # O que é igual nas outras versões do jogo fica só no arquivo da primeira.
    with zipfile.ZipFile(os.path.join(pasta, 'puckman.zip'), 'w', zipfile.ZIP_DEFLATED) as z:
        for n in 'ef':
            z.writestr('pacman.5' + n, desenhos(sorte, 0x1000))
        z.writestr('82s123.7f', cores)
        z.writestr('82s126.4a', tabela)
        z.writestr('82s126.1m', onda)
        z.writestr('82s126.3m', onda)
    a, b = m68000()
    with zipfile.ZipFile(os.path.join(pasta, 'blockout.zip'), 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('bo29a0-2.bin', a)
        z.writestr('bo29a1-2.bin', b)
        som = bytearray(0x8000)
        som[0:5] = bytes.fromhex('F3 31 00 88 76'.replace(' ', ''))
        som[5:7] = b'\x18\xfd'
        som[0x66:0x6b] = bytes.fromhex('3A00A0ED45')
        z.writestr('bo29e3-0.bin', bytes(som))
        z.writestr('bo29e2-0.bin', bytes(0x20000))
        z.writestr('mb7114h.25', bytes(0x100))


if __name__ == '__main__':
    main(sys.argv[1])
