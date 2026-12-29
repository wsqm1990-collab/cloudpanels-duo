#!/usr/bin/env python3
"""O formato .ecm, escrito por outra mão que não a do app: ecm.py disco SAIDA.bin MB   e   ecm.py aperta ENTRADA.bin SAIDA.ecm"""
import random, struct, sys

SOMA = []
for i in range(256):
    c = i
    for _ in range(8):
        c = c >> 1 ^ (0xd8018001 if c & 1 else 0)
    SOMA.append(c)
DOBRO = [(i << 1 ^ (0x11d if i & 128 else 0)) & 255 for i in range(256)]
META = [0] * 256
for i in range(256):
    META[i ^ DOBRO[i]] = i


def soma(b, c=0):
    for x in b:
        c = c >> 8 ^ SOMA[(c ^ x) & 255]
    return c


def corrige(s):
    """As duas somas em cruz da ECMA-130, P e Q, sobre os bytes 12 a 2075 (e a P, para a Q)."""
    def cruz(linhas, muitos, por, salto, onde):
        total = linhas * muitos
        for l in range(linhas):
            a = b = 0
            for m in range(muitos):
                x = s[12 + ((l >> 1) * por + (l & 1) + m * salto) % total]
                a = DOBRO[a ^ x]
                b ^= x
            a = META[DOBRO[a] ^ b]
            s[onde + l], s[onde + linhas + l] = a, a ^ b
    cruz(86, 24, 2, 86, 2076)
    cruz(52, 43, 86, 88, 2248)


bcd = lambda n: n // 10 << 4 | n % 10


def setor(n, tipo, dados):
    """tipo 1: modo 1. 2 e 3: modo 2, formas 1 e 2. 0: música."""
    if tipo == 0:
        return dados[:2352].ljust(2352, b'\1')
    a = n + 150
    s = bytearray(2352)
    s[1:11] = b'\xff' * 10
    s[12:16] = bytes([bcd(a // 4500), bcd(a // 75 % 60), bcd(a % 75), 1 if tipo == 1 else 2])
    if tipo == 1:
        s[16:2064] = dados[:2048].ljust(2048, b'\0')
        s[2064:2068] = struct.pack('<I', soma(s[:2064]))
        corrige(s)
    else:
        s[16:24] = bytes([0, 0, 8 if tipo == 2 else 0x20, 0] * 2)
        k = 2048 if tipo == 2 else 2324
        s[24:24 + k] = dados[:k].ljust(k, b'\0')
        s[24 + k:28 + k] = struct.pack('<I', soma(s[16:24 + k]))
        if tipo == 2:
            onde = bytes(s[12:16])
            s[12:16] = bytes(4)
            corrige(s)
            s[12:16] = onde
    return bytes(s)


def aperta(d):
    o = bytearray(b'ECM\0')
    fila = []  # (tipo, bytes que ficam)

    def solta():
        if not fila:
            return
        tipo = fila[0][0]
        n = (sum(len(x) for _, x in fila) if tipo == 0 else len(fila)) - 1
        o.append((n > 31) << 7 | (n & 31) << 2 | tipo)
        n >>= 5
        while n:
            o.append((n > 127) << 7 | n & 127)
            n >>= 7
        for _, x in fila:
            o.extend(x)
        fila.clear()

    def poe(tipo, x):
        if fila and fila[0][0] != tipo:
            solta()
        fila.append((tipo, x))

    for i in range(0, len(d), 2352):
        s = d[i:i + 2352]
        if s[:12] == b'\0' + b'\xff' * 10 + b'\0' and s[15] == 1 and setor(0, 1, s[16:2064])[:0] == b'':
            v = bytearray(s[:2064]) + bytes(288)
            v[2064:2068] = struct.pack('<I', soma(v[:2064]))
            corrige(v)
            if v == s:
                poe(1, s[12:15] + s[16:2064])
                continue
        if s[:12] == b'\0' + b'\xff' * 10 + b'\0' and s[15] == 2 and s[16:20] == s[20:24]:
            for tipo, k in ((2, 2048), (3, 2324)):
                v = bytearray(s[:24 + k]) + bytes(2352 - 24 - k)
                v[24 + k:28 + k] = struct.pack('<I', soma(v[16:24 + k]))
                if tipo == 2:
                    v[12:16] = bytes(4)
                    corrige(v)
                    v[12:16] = s[12:16]
                if v == s:
                    poe(0, s[:16])
                    poe(tipo, s[20:24 + k])
                    break
            else:
                poe(0, s)
            continue
        poe(0, s)
    solta()
    o += b'\xfc\xff\xff\xff\x3f' + struct.pack('<I', soma(d))
    return bytes(o)


if __name__ == '__main__':
    if sys.argv[1] == 'disco':
        r = random.Random(3)
        n = int(float(sys.argv[3]) * (1 << 20) / 2352)
        tipos = ([2] * 40 + [3] * 7 + [1] * 5 + [0] * 9) * (n // 61 + 1)
        base = open(sys.argv[4], 'rb').read() if len(sys.argv) > 4 else b''
        with open(sys.argv[2], 'wb') as f:
            f.write(base)
            for i in range(len(base) // 2352, n):
                f.write(setor(i, tipos[i], r.randbytes(2352) if i % 3 else bytes([i & 255]) * 2352))
    else:
        open(sys.argv[3], 'wb').write(aperta(open(sys.argv[2], 'rb').read()))
