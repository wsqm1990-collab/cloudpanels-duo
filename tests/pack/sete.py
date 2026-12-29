#!/usr/bin/env python3
"""Faz um .7z de ensaio, sem nenhum programa: sete.py SAIDA METODO DICIONARIO_MB arquivo[=nome dentro]...
METODO: lzma1, lzma2, copia, senha (diz que tem senha, sem ter). O dicionário é o que o arquivo diz pedir."""
import binascii, lzma, struct, sys


def numero(n):
    for i in range(8):
        if n < 1 << (7 * (i + 1)):
            cima = n >> (8 * i)
            return bytes([(0xff00 >> i) & 0xff | cima]) + (n & ((1 << 8 * i) - 1)).to_bytes(i, 'little')
    return b'\xff' + n.to_bytes(8, 'little')


def sete(saida, metodo, dic, arquivos):
    crc = lambda b: struct.pack('<I', binascii.crc32(b))
    dados = [(nome, open(p, 'rb').read()) for p, nome in arquivos]
    tudo = b''.join(d for _, d in dados)
    if metodo == 'copia':
        pacote, coder = tudo, b'\x01\x00'
    elif metodo == 'senha':
        pacote, coder = tudo, b'\x24\x06\xf1\x07\x01' + numero(2) + b'\x13\x00'
    else:
        f = {'id': lzma.FILTER_LZMA2 if metodo == 'lzma2' else lzma.FILTER_LZMA1, 'preset': 1, 'dict_size': min(dic, 8) << 20}
        pacote = lzma.compress(tudo, lzma.FORMAT_RAW, filters=[f])
        if metodo == 'lzma2':
            p = next(p for p in range(41) if (2 | p & 1) << (p // 2 + 11) >= dic << 20)
            coder = b'\x21\x21' + numero(1) + bytes([p])
        else:
            coder = b'\x23\x03\x01\x01' + numero(5) + bytes([3 + 9 * (0 + 5 * 2)]) + struct.pack('<I', dic << 20)
    nomes = b'\x00' + b''.join(n.encode('utf-16-le') + b'\0\0' for n, _ in dados)
    h = (b'\x01\x04\x06' + numero(0) + numero(1) + b'\x09' + numero(len(pacote)) + b'\x00'
         + b'\x07\x0b' + numero(1) + b'\x00' + numero(1) + coder + b'\x0c' + numero(len(tudo)) + b'\x00'
         + b'\x08' + (b'\x0d' + numero(len(dados)) if len(dados) != 1 else b'') + (b'\x09' + b''.join(numero(len(d)) for _, d in dados[:-1]) if len(dados) > 1 else b'') + b'\x0a\x01' + b''.join(crc(d) for _, d in dados) + b'\x00\x00'
         + b'\x05' + numero(len(dados)) + b'\x11' + numero(len(nomes)) + nomes + b'\x00\x00')
    inicio = struct.pack('<QQ', len(pacote), len(h)) + crc(h)
    open(saida, 'wb').write(b'7z\xbc\xaf\x27\x1c\x00\x04' + crc(inicio) + inicio + pacote + h)


if __name__ == '__main__':
    sete(sys.argv[1], sys.argv[2], int(sys.argv[3]), [(x.split('=')[0], x.split('=')[1] if '=' in x else x.split('/')[-1]) for x in sys.argv[4:]])
