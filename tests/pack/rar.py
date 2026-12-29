#!/usr/bin/env python3
"""Faz um .rar de ensaio, com os arquivos inteiros dentro, sem apertar: rar.py SAIDA arquivo[=nome dentro]..."""
import binascii, struct, sys


def vint(*numeros):
    o = bytearray()
    for n in numeros:
        while n >= 128:
            o.append(n & 127 | 128)
            n >>= 7
        o.append(n)
    return bytes(o)


def bloco(corpo):
    b = vint(len(corpo)) + corpo
    return struct.pack('<I', binascii.crc32(b)) + b


def rar(saida, arquivos):
    with open(saida, 'wb') as f:
        f.write(b'Rar!\x1a\x07\x01\x00' + bloco(vint(1, 0, 0)))
        for p, nome in arquivos:
            d, n = open(p, 'rb').read(), nome.encode()
            f.write(bloco(vint(2, 2, len(d), 4, len(d), 0o100644) + struct.pack('<I', binascii.crc32(d)) + vint(0, 1, len(n)) + n) + d)
        f.write(bloco(vint(5, 0, 0)))


if __name__ == '__main__':
    rar(sys.argv[1], [(x.split('=')[0], x.split('=')[1] if '=' in x else x.split('/')[-1]) for x in sys.argv[2:]])
