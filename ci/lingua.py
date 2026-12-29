#!/usr/bin/env python3
"""Os idiomas do app. No código as frases estão em inglês, dentro de T.s("…"); cada outro idioma é um arquivo de lingua/,
com uma frase por linha: a inglesa, uma tabulação e a do idioma. \\n é uma linha nova; \\s, um espaço no começo ou no fim.
"~2" no fim da inglesa: o mesmo inglês, que em outros idiomas se diz de outro jeito. "=" no começo: um nome que o app guarda
em português, como o de um pincel.

  ci/lingua.py                 confere tudo
  ci/lingua.py <pasta>         confere e escreve <pasta>/lingua/<idioma>.bin, que é o que vai no app"""
import glob, json, os, re, struct, sys

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
IDIOMAS = ('en', 'pt', 'es', 'fr', 'it', 'de')
erros, avisos = [], []


def java_hash(s):
    h = 0
    b = s.encode('utf-16-be')
    for i in range(0, len(b), 2):
        h = (31 * h + (b[i] << 8 | b[i + 1])) & 0xffffffff
    return h - (1 << 32) if h >> 31 else h


def solta(s):
    return re.sub(r'\\(.)', lambda m: {'n': '\n', 's': ' ', '\\': '\\', 't': '\t'}[m.group(1)], s)


def le(codigo):
    d = {}
    for n, l in enumerate(open(f'{RAIZ}/lingua/{codigo}.txt', encoding='utf-8'), 1):
        l = l.rstrip('\n')
        if not l or l.startswith('#'):
            continue
        a = l.split('\t')
        if len(a) != 2:
            erros.append(f'{codigo}.txt, linha {n}: falta a tabulação ou há duas')
            continue
        k, v = solta(a[0]), solta(a[1])
        if k in d:
            erros.append(f'{codigo}.txt, linha {n}: repetida: {k!r}')
        d[k] = v
    return d


def do_codigo():
    """As frases que o código pede, com o lugar de cada uma."""
    out = {}
    for f in sorted(glob.glob(f'{RAIZ}/src/**/*.java', recursive=True)):
        t = open(f, encoding='utf-8').read()
        for m in re.finditer(r'\bT\.s\((.)', t):
            onde = f'{os.path.basename(f)}:{t.count(chr(10), 0, m.start()) + 1}'
            s = re.match(r'T\.s\(("(?:[^"\\]|\\.)*")\s*([,)])', t[m.start():])
            if not s:
                erros.append(f'{onde}: T.s pede uma frase escrita ali mesmo')
                continue
            k = json.loads(s.group(1))
            out.setdefault(k, (onde, s.group(2) == ','))
    # O que está escrito nos botões dos jogos que vêm no app.
    for jogo, c in json.load(open(f'{RAIZ}/assets/jogos/controles.json', encoding='utf-8')).items():
        for x in [c['tip'], c['full_push_label']] + [b[k] for b in c['buttons'] for k in ('label', 'does')]:
            if x:
                out.setdefault(x, (jogo, False))
    return out


def nomes():
    """Os que o app guarda em português: os pincéis e os conjuntos deles."""
    out = ['=Meus pincéis']
    for l in open(f'{RAIZ}/assets/pinceis.txt', encoding='utf-8'):
        if l.strip() and not l.startswith('#'):
            a = l.split('|')
            out += [x for x in ('=' + a[0], '=' + a[1]) if x not in out]
    return out


def lugares(s):
    return sorted(set(re.findall(r'\{(\d+)\}', s.replace('{{', ''))))


def pontas(s):
    return (len(s) - len(s.lstrip(' \n')), len(s) - len(s.rstrip(' \n')))


def main():
    pede, proprios = do_codigo(), nomes()
    todos = set()
    for codigo in IDIOMAS:
        if not os.path.exists(f'{RAIZ}/lingua/{codigo}.txt'):
            erros.append(f'falta lingua/{codigo}.txt')
            continue
        d = le(codigo)
        # O português já é o que está guardado, e o inglês já é o que está no código.
        quer = ([] if codigo == 'en' else list(pede)) + ([] if codigo == 'pt' else proprios)
        falta, sobra = [k for k in quer if k not in d], [k for k in d if k not in set(quer)]
        if falta:
            # FALTA=1, só nos ensaios rápidos: o que ainda não foi traduzido sai em inglês.
            (avisos if os.environ.get('FALTA') and codigo != 'pt' else erros).append(f'{codigo}: faltam {len(falta)}: ' + '; '.join(f'{k!r} ({pede[k][0] if k in pede else "pincéis"})' for k in falta[:12]))
        if sobra:
            (avisos if os.environ.get('FALTA') and codigo != 'pt' else erros).append(f'{codigo}: sobram {len(sobra)}, que o código não usa mais: ' + '; '.join(map(repr, sobra[:12])))
        for k, v in d.items():
            if k.startswith('=') or k not in pede:
                continue
            en = re.sub(r'~\d$', '', k)
            if pede[k][1] and lugares(en) != lugares(v):
                erros.append(f'{codigo}: os lugares não batem em {k!r}: {v!r}')
            if pontas(en) != pontas(v):
                erros.append(f'{codigo}: os espaços das pontas não batem em {k!r}: {v!r}')
            if en.count('%') != v.count('%'):
                erros.append(f'{codigo}: o % não bate em {k!r}: {v!r}')
            if not v.strip() and en.strip():
                erros.append(f'{codigo}: vazia: {k!r}')
        # O app acha pela conta da frase, e não a guarda: duas não podem dar o mesmo número.
        contas = {}
        for k in list(d) + ([] if codigo != 'en' else list(pede)):
            h = java_hash(k)
            if contas.setdefault(h, k) != k:
                erros.append(f'{codigo}: {k!r} e {contas[h]!r} dão o mesmo número: mude uma palavra')
        if len(sys.argv) > 1 and not erros:
            ks = sorted(d, key=java_hash)
            vs = [d[k].encode('utf-8') for k in ks]
            onde, starts = 0, []
            for v in vs:
                starts.append(onde)
                onde += len(v)
            starts.append(onde)
            os.makedirs(sys.argv[1] + '/lingua', exist_ok=True)
            with open(f'{sys.argv[1]}/lingua/{codigo}.bin', 'wb') as f:
                f.write(struct.pack(f'>i{len(ks)}i{len(starts)}i', len(ks), *map(java_hash, ks), *starts) + b''.join(vs))
        todos.add(codigo)
    if erros:
        sys.exit('\n'.join(erros))
    print('\n'.join(a[:160] for a in avisos), end='\n' if avisos else '')
    print(f'idiomas: {len(todos)}, com {len(pede)} frases e {len(proprios)} nomes')


main()
