#!/usr/bin/env python3
"""Três jogos feitos aqui, só para ensaiar o que treme: um cartucho de Game Boy com motor, um de Game Boy Advance e um disco
de PlayStation 1 para o controle de dois motores. Os três tremem enquanto o botão A (no PlayStation, o ✕) está apertado.
Uso: treme.py pasta."""
import os, struct, sys
import ps1


def gb():
    """Cartucho do tipo 0x1c. O motor é o bit 3 do banco da memória que ele não tem."""
    c = bytes.fromhex(
        'f3 31 fe ff'  # sem interrupções; a pilha
        'f0 44 fe 90 20 fa af e0 40'  # espera a tela acabar, e desliga
        '21 00 80 11 50 01 01 00 10 1a 22 13 0b 78 b1 20 f8'  # o próprio programa vira desenho
        '21 00 98 01 00 04 7d 22 0b 78 b1 20 f9'
        '3e 91 e0 40'
        '3e 10 e0 00 f0 00 f0 00 2f e6 01 07 07 07 ea 00 40'  # o botão A vai para o motor
        'ee e4 e0 47 18 e9')  # e muda as cores
    r = bytearray(0x8000)
    r[0x100:0x104] = bytes([0, 0xc3, 0x50, 0x01])
    r[0x134:0x139] = b'TREME'
    r[0x147] = 0x1c
    r[0x150:0x150 + len(c)] = c
    for i in range(0x400, 0x1400):
        r[i] = i * 37 >> 3 & 255
    s = 0
    for b in r[0x134:0x14d]:
        s = s - b - 1 & 255
    r[0x14d] = s
    struct.pack_into('>H', r, 0x14e, sum(r) & 0xffff)
    return bytes(r)


def gba():
    """O motor é o terceiro pino do cartucho."""
    COMO = {'eq': 0, 'ne': 1, 'al': 14}
    w = []

    def imm(v):
        for k in range(16):
            x = (v << 2 * k | v >> 32 - 2 * k) & 0xffffffff if k else v
            if x < 256:
                return k << 8 | x
        raise ValueError(hex(v))

    conta = lambda op, rd, rn, v, se='al', s=0: w.append(COMO[se] << 28 | 1 << 25 | op << 21 | s << 20 | rn << 16 | rd << 12 | imm(v))
    mov = lambda rd, v, se='al': conta(13, rd, 0, v, se)
    meio = lambda le, rd, rn, v, anda=False: w.append(14 << 28 | (0 if anda else 1) << 24 | 1 << 23 | 1 << 22 | le << 20 | rn << 16 | rd << 12 | (v >> 4) << 8 | 0xb0 | v & 15)
    def pula(para, se='al'): w.append(COMO[se] << 28 | 5 << 25 | (para - len(w) - 2) & 0xffffff)
    mov(0, 0x04000000)
    mov(1, 0x400)
    conta(4, 1, 1, 3)
    meio(0, 1, 0, 0)
    mov(2, 0x06000000)
    mov(3, 0x9600)
    a = len(w)
    meio(0, 3, 2, 2, True)
    conta(2, 3, 3, 1, s=1)
    pula(a, 'ne')
    mov(4, 0x08000000)
    mov(5, 8)
    meio(0, 5, 4, 0xc6)
    mov(5, 1)
    meio(0, 5, 4, 0xc8)
    conta(4, 7, 0, 0x130)
    b = len(w)
    meio(1, 6, 7, 0)
    conta(8, 0, 6, 1, s=1)  # tst
    mov(5, 8, 'eq')
    mov(5, 0, 'ne')
    meio(0, 5, 4, 0xc4)
    pula(b)
    r = bytearray(0x10000)
    r[0:4] = struct.pack('<I', 0xea00002e)  # pula o cabeçalho
    r[0xa0:0xa5] = b'TREME'
    r[0xac:0xb0] = b'V49E'  # O motor de jogo só liga essa parte nos cartuchos que ele sabe que tremem: este se diz um deles.
    r[0xb2] = 0x96
    r[0xbd] = -(0x19 + sum(r[0xa0:0xbd])) & 255
    r[0xc0:0xc0 + 4 * len(w)] = struct.pack('<%dI' % len(w), *w)
    return bytes(r)


if __name__ == '__main__':
    onde = sys.argv[1]
    os.makedirs(onde, exist_ok=True)
    exe = ps1.programa(True)
    for nome, d in (('treme.gb', gb()), ('treme.gba', gba()), ('treme.exe', exe), ('treme.bin', ps1.disco(exe))):
        open(f'{onde}/{nome}', 'wb').write(d)
    open(f'{onde}/treme.cue', 'w').write('FILE "treme.bin" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n')
    print({f: os.path.getsize(f'{onde}/{f}') for f in sorted(os.listdir(onde)) if f.startswith('treme')})
