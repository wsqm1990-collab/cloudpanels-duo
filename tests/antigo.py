#!/usr/bin/env python3
"""O app só usa o que existe no Android 4.4? Lê as classes compiladas e procura cada método, campo e
classe do sistema na lista do Android 4.4. O que falta lá derrubaria o app no tablet, na hora do uso.
antigo.py android-19/android.jar pasta-das-classes…"""
import struct, sys, zipfile, os

# O que o D8 escreve de outro jeito para os Androids antigos.
D8 = {('java/lang/invoke/LambdaMetafactory', '*'), ('java/lang/invoke/StringConcatFactory', '*'), ('java/lang/invoke/MethodHandles$Lookup', '*'), ('java/lang/invoke/MethodHandles', '*'),
      ('java/lang/Throwable', 'addSuppressed'), ('java/lang/Throwable', 'getSuppressed'), ('java/lang/String', 'join'), ('java/lang/Math', 'floorMod'), ('java/lang/Math', 'floorDiv'), ('java/lang/Math', 'toIntExact'),
      ('java/lang/Boolean', 'hashCode'), ('java/lang/Float', 'hashCode'), ('java/lang/Long', 'hashCode'), ('java/lang/Integer', 'hashCode'), ('java/lang/Integer', 'sum'), ('java/lang/Integer', 'max'), ('java/lang/Integer', 'min')}
# O que só é chamado depois de perguntar a versão do Android (SDK_INT), conferido à mão.
GUARDADOS = set(l.strip() for l in open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'antigo.txt'), encoding='utf-8') if l.strip() and not l.startswith('#'))


def le(b):
    """(nome, superior, interfaces, {membros}, [referências])."""
    n = struct.unpack('>H', b[8:10])[0]
    cp, i, p = [None] * n, 1, 10
    while i < n:
        t = b[p]
        if t == 1:
            k = struct.unpack('>H', b[p + 1:p + 3])[0]
            cp[i] = (1, b[p + 3:p + 3 + k].decode('utf-8', 'replace')); p += 3 + k
        elif t in (3, 4): cp[i] = (t,); p += 5
        elif t in (5, 6): cp[i] = (t,); p += 9; i += 1
        elif t in (7, 8, 16, 19, 20): cp[i] = (t, struct.unpack('>H', b[p + 1:p + 3])[0]); p += 3
        elif t in (9, 10, 11, 12, 17, 18): cp[i] = (t, *struct.unpack('>HH', b[p + 1:p + 5])); p += 5
        elif t == 15: cp[i] = (t,); p += 4
        else: raise ValueError(t)
        i += 1
    texto = lambda k: cp[k][1]
    classe = lambda k: texto(cp[k][1])
    acesso, eu, pai, m = struct.unpack('>HHHH', b[p:p + 8]); p += 8
    faces = [classe(struct.unpack('>H', b[p + 2 * j:p + 2 * j + 2])[0]) for j in range(m)]; p += 2 * m
    membros = set()
    for _ in range(2):
        q = struct.unpack('>H', b[p:p + 2])[0]; p += 2
        for _ in range(q):
            _, nome, tipo, at = struct.unpack('>HHHH', b[p:p + 8]); p += 8
            membros.add((texto(nome), texto(tipo)))
            for _ in range(at):
                p += 6 + struct.unpack('>I', b[p + 2:p + 6])[0]
    refs = []
    for c in cp:
        if c and c[0] in (9, 10, 11):
            nt = cp[c[2]]
            refs.append((classe(c[1]), texto(nt[1]), texto(nt[2])))
        elif c and c[0] == 7:
            refs.append((texto(c[1]), None, None))
    return classe(eu), classe(pai) if pai else None, faces, membros, refs


sistema = {}
with zipfile.ZipFile(sys.argv[1]) as z:
    for nome in z.namelist():
        if nome.endswith('.class'):
            c = le(z.read(nome)); sistema[c[0]] = c
minhas = {}
for pasta in sys.argv[2:]:
    if pasta.endswith('.jar'):
        with zipfile.ZipFile(pasta) as z:
            for nome in z.namelist():
                if nome.endswith('.class'):
                    c = le(z.read(nome)); minhas[c[0]] = c
        continue
    for raiz, _, arquivos in os.walk(pasta):
        for a in arquivos:
            if a.endswith('.class'):
                c = le(open(os.path.join(raiz, a), 'rb').read()); minhas[c[0]] = c


def tem(classe, nome, tipo, visto=None):
    c = sistema.get(classe) or minhas.get(classe)
    if c is None: return classe.startswith('[')
    if (nome, tipo) in c[3]: return True
    return any(tem(x, nome, tipo) for x in ([c[1]] if c[1] else []) + c[2]) or (classe not in ('java/lang/Object',) and tem('java/lang/Object', nome, tipo))


DO_SISTEMA = ('android/', 'java/', 'javax/', 'org/json/', 'org/xml/', 'org/w3c/', 'org/apache/', 'dalvik/')
falta = {}
for c in minhas.values():
    if not c[0].startswith('os/cloudpanels/'): continue
    for classe, nome, tipo in c[4]:
        dono = classe
        while dono in minhas and nome:  # Herdado de uma classe do sistema por uma nossa.
            if (nome, tipo) in minhas[dono][3]: dono = None; break
            dono = minhas[dono][1]
        if dono is None or classe.startswith('['): continue
        if not dono.startswith(DO_SISTEMA): continue
        if (dono, nome) in D8 or (dono, '*') in D8: continue
        if nome is None:
            if dono in sistema: continue
        elif dono in sistema and tem(classe, nome, tipo): continue
        chave = dono.replace('/', '.') + ('.' + nome if nome else '')
        if chave in GUARDADOS: continue
        falta.setdefault(chave, set()).add(c[0].replace('os/cloudpanels/', ''))
for k in sorted(falta): print(f'não existe no Android 4.4: {k}   em {", ".join(sorted(falta[k])[:6])}')
print('Android 4.4: ' + (f'{len(falta)} chamadas não existem lá' if falta else f'tudo o que o app usa existe lá ({len(minhas)} classes)'))
sys.exit(1 if falta else 0)
