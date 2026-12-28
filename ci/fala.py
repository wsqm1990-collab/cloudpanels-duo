#!/usr/bin/env python3
"""Os ensaios foram escritos em português. Com o app noutro idioma (IDIOMA=en), cada texto da tela é levado de volta ao
português pelos arquivos de lingua/, e o mesmo roteiro serve para todos. Aqui também se procura o que ficou por traduzir."""
import functools, itertools, os, re

IDIOMA = os.environ.get('IDIOMA') or 'pt'
RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
LETRA = re.compile(r'[^\W\d_]')


def _solta(s):
    return re.sub(r'\\(.)', lambda m: {'n': '\n', 's': ' ', '\\': '\\', 't': '\t'}[m.group(1)], s)


def _le(codigo):
    d = {}
    for l in open(f'{RAIZ}/lingua/{codigo}.txt', encoding='utf-8'):
        l = l.rstrip('\n')
        if l and not l.startswith('#'):
            k, v = l.split('\t')
            d[_solta(k)] = _solta(v)
    return d


class Dito(str):
    """Um texto da tela, que responde pelo que ele seria em português. Às vezes há mais de uma possibilidade."""

    def __new__(cls, visto, todos):
        s = super().__new__(cls, todos[0])
        s.visto, s.todos = visto, todos
        return s

    def __eq__(self, o):
        return isinstance(o, str) and any(str.__eq__(a, o) for a in self.todos + [self.visto])

    def __ne__(self, o):
        return not self == o

    __hash__ = str.__hash__

    def __contains__(self, o):
        return any(o in str(a) for a in self.todos + [self.visto])

    def lower(self):
        return Dito(self.visto.lower(), [str(a).lower() for a in self.todos])

    def startswith(self, *a):
        return any(str(x).startswith(*a) for x in self.todos + [self.visto])

    def endswith(self, *a):
        return any(str(x).endswith(*a) for x in self.todos + [self.visto])


if IDIOMA != 'pt':
    PT = _le('pt')
    EM = {k: re.sub(r'~\d$', '', k) for k in PT} if IDIOMA == 'en' else _le(IDIOMA)
    nomes = {k[1:]: v for k, v in _le(IDIOMA).items() if k.startswith('=')}
    MES = '|'.join(re.escape(EM[k]) for k in ('January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December', 'Jan', 'Feb', 'Mar', 'Apr', 'May~2', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'))
    DIA = '|'.join(re.escape(EM[k]) for k in ('Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'))
    N, ANO = r'\d{1,2}(?:º|er)?', r'\d{4}'
    # Os modelos que são quase só lugares serviriam para qualquer coisa: estes dizem o que cabe em cada um.
    CABE = {'{1} {0}': (N, MES), '{0} {1}': (MES, ANO), '{0}, {1}~2': ('.+', ANO), '{0}, {1}': (DIA, '.+'), '{1}/{0}': (r'\d{1,2}', r'\d{1,2}'), '{1} {0} to {3} {2}': (N, MES, N, MES), '{2} {0} to {1}': (N, N, MES)}
    exato, modelos, abrem = {}, [], []

    def _poe(v, p):
        if p not in exato.setdefault(v, []):
            exato[v].append(p)

    for k, v in EM.items():
        if k.startswith('=') or k not in PT:
            continue
        if not re.search(r'\{\d+\}|%,d|%\.1f', v.replace('{{', '')):
            _poe(v, PT[k])
            continue
        p, vistos, qualquer = '', set(), '.*?' if '\n' in v else '[^\n]*?'
        for x in re.split(r'(\{\d+\}|%,d|%\.1f)', v.replace('{{', '\x01')):
            m = re.fullmatch(r'\{(\d+)\}', x)
            if x in ('%,d', '%.1f'):
                p += r'(?P<g99>[\d.,\u00a0\u202f]+)'
            elif not m:
                p += re.escape(x.replace('\x01', '{'))
            elif m.group(1) in vistos:
                p += f'(?P=g{m.group(1)})'
            else:
                vistos.add(m.group(1))
                p += f'(?P<g{m.group(1)}>{CABE[k][int(m.group(1))] if k in CABE else qualquer})'
        solto = re.sub(r'\{\d+\}', '', v)
        if k in CABE or LETRA.search(solto):
            for q in dict.fromkeys((p, p.replace('*?', '*'))):  # Onde há mais de um jeito de dividir, os dois.
                modelos.append((re.compile(q, re.S | (re.I if k in CABE else 0)), re.sub(r'%,d|%\.1f', '{99}', PT[k]), len(solto)))
            if v.endswith(' ') and len(solto) > 9:  # O app completa a frase com o que vem depois.
                abrem.append((re.compile(p + '(?P<g98>.+)', re.S), re.sub(r'%,d|%\.1f', '{99}', PT[k]) + '{98}', len(solto)))
    for p, v in nomes.items():
        _poe(v, p)
    _poe({'en': 'English', 'es': 'Español', 'fr': 'Français', 'it': 'Italiano', 'de': 'Deutsch'}[IDIOMA], 'Português')  # O idioma do app, onde ele se mostra.
    modelos.sort(key=lambda m: -m[2])
    modelos += sorted(abrem, key=lambda m: -m[2])
    _pal = lambda s: re.findall(r'[a-zà-ÿ]{2,}', s.lower())
    _do_outro = {x for v in EM.values() for x in _pal(v)} - {x for v in PT.values() for x in _pal(v)}
    _faltam = lambda l: not l or min(sum(p in _do_outro for p in _pal(x)) for x in l) > 0
    comecos = sorted((v for v in exato if v.endswith(' ') and LETRA.search(v)), key=len, reverse=True)
    meios = sorted((v for v in exato if v[:1].isspace() and v.endswith(' ') and LETRA.search(v)), key=len, reverse=True)
    fins = sorted((v for v in exato if v[:1].isspace() and LETRA.search(v)), key=len, reverse=True)


@functools.lru_cache(None)
def volta(t, n=0):
    """O que este texto pode ser em português."""
    if IDIOMA == 'pt' or not LETRA.search(t):
        return (t,)
    if '\u200a' in t:  # As letras afastadas das linhas pequenas.
        return tuple('\u200a'.join(x) for x in volta(t.replace('\u200a', ''), n))
    m = re.fullmatch(r'(.*\S)( +›)', t)  # A seta de seguir em frente.
    if m and t not in exato:
        return tuple(x + m.group(2) for x in volta(m.group(1), n))
    m = re.match(r'[·•✓✦] +', t)
    if m and t not in exato:
        return tuple(m.group(0) + x for x in volta(t[m.end():], n))
    out = list(exato.get(t, ()))
    if t[0].isupper():
        out += [x[0].upper() + x[1:] for x in exato.get(t[0].lower() + t[1:], ()) if x[0].upper() + x[1:] not in out]
    if t == t.lower() and not out:
        out += [x.lower() for v, l in exato.items() if v.lower() == t for x in l][:3]
    if t.isupper() and not out:
        out += [x.upper() for v, l in exato.items() if v.upper() == t for x in l][:3]
    if n < 7:
        for rx, pt, _ in modelos:
            m = rx.fullmatch(t)
            if not m:
                continue
            g = {k[1:]: volta(v, n + 1)[:3] for k, v in m.groupdict().items()}
            for c in itertools.islice(itertools.product(*g.values()), 6):
                com = dict(zip(g, c))
                x = re.sub(r'\{(\d+)\}', lambda q: com.get(q.group(1), q.group(0)), pt.replace('{{', '\x01')).replace('\x01', '{')
                if x not in out:
                    out.append(x)
            if len(out) > 9:
                break
        inteiro = bool(out) and not _faltam(out)
        for s in ('\n\n', '\n', '   ·   ', '  ·  ', ' · ', ': ', '. ', ', ', '   '):
            if inteiro:
                break
            if s in t.strip():
                partes = t.split(s)
                cada = [list(volta(p, n + 1)[:3]) if p else [''] for p in partes]
                if s == ', ':  # Alguns pedaços já trazem a vírgula.
                    cada = [[volta(s + p, n + 1)[0][2:]] if i and x == [p] and volta(s + p, n + 1)[0].startswith(s) else x for i, (p, x) in enumerate(zip(partes, cada))]
                if len(partes) > 2:  # A própria frase pode ter esse sinal: só no primeiro, e só no último.
                    for a, b in (t.split(s, 1), t.rsplit(s, 1)):
                        x = volta(a, n + 1)[0] + s + volta(b, n + 1)[0] if a and b else t
                        if x != t:
                            out.append(x)
                    if not _faltam(out):
                        break
                if [x[0] for x in cada] != partes:
                    out += [s.join(v) for v in itertools.islice(itertools.product(*cada), 9)]
                    if not _faltam(out):
                        break
        # As frases que o app monta com um pedaço no começo, no fim ou no meio.
        if not inteiro:
            for v in meios:
                a, _, b = t.partition(v)
                if a and b:
                    out += [volta(a, n + 1)[0] + x + volta(b, n + 1)[0] for x in exato[v]]
            for v in fins:
                if t.endswith(v) and len(t) > len(v):
                    out += [volta(t[:-len(v)], n + 1)[0] + x for x in exato[v]]
            for v in comecos:
                if t.startswith(v) and len(t) > len(v):
                    out += [x + volta(t[len(v):], n + 1)[0] for x in exato[v]]
    # Primeiro a que ficou com menos palavras do outro idioma.
    return tuple(sorted(dict.fromkeys(out), key=lambda x: sum(p in _do_outro for p in _pal(x)))) or (t,)


def dito(t):
    if IDIOMA == 'pt' or not t:
        return t
    return Dito(t, list(volta(t)))


_so = None


def sobrou(textos):
    """Os textos que ainda têm palavras que só existem em português."""
    global _so
    if IDIOMA == 'pt':
        return []
    pal = lambda s: set(re.findall(r'[a-zà-ÿ]{3,}', s.lower()))
    if _so is None:
        de = set().union(*(pal(v) for v in PT.values()))
        em = set().union(*(pal(v) for v in EM.values()), *(pal(k) for k in PT), *(pal(v) for v in nomes.values()))
        _so = de - em
    return [t for t in textos if pal(t) & _so]
