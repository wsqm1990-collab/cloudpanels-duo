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
        return any(o in str(a) for a in self.todos)

    def lower(self):
        return Dito(self.visto.lower(), [str(a).lower() for a in self.todos])

    def startswith(self, *a):
        return any(str(x).startswith(*a) for x in self.todos)

    def endswith(self, *a):
        return any(str(x).endswith(*a) for x in self.todos)


if IDIOMA != 'pt':
    PT = _le('pt')
    EM = {k: re.sub(r'~\d$', '', k) for k in PT} if IDIOMA == 'en' else _le(IDIOMA)
    nomes = {k[1:]: v for k, v in _le(IDIOMA).items() if k.startswith('=')}
    MES = '|'.join(re.escape(EM[k]) for k in ('January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December', 'Jan', 'Feb', 'Mar', 'Apr', 'May~2', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'))
    DIA = '|'.join(re.escape(EM[k]) for k in ('Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'))
    N, ANO = r'\d{1,2}(?:º|er)?', r'\d{4}'
    # Os modelos que são quase só lugares serviriam para qualquer coisa: estes dizem o que cabe em cada um.
    CABE = {'{1} {0}': (N, MES), '{0} {1}': (MES, ANO), '{0}, {1}~2': ('.+', ANO), '{0}, {1}': (DIA, '.+'), '{1}/{0}': (r'\d{1,2}', r'\d{1,2}'), '{1} {0} to {3} {2}': (N, MES, N, MES), '{2} {0} to {1}': (N, N, MES)}
    exato, modelos = {}, []

    def _poe(v, p):
        if p not in exato.setdefault(v, []):
            exato[v].append(p)

    for k, v in EM.items():
        if k.startswith('=') or k not in PT:
            continue
        if not re.search(r'\{\d+\}', v.replace('{{', '')):
            _poe(v, PT[k])
            continue
        p, vistos = '', set()
        for x in re.split(r'(\{\d+\})', v.replace('{{', '\x01')):
            m = re.fullmatch(r'\{(\d+)\}', x)
            if not m:
                p += re.escape(x.replace('\x01', '{'))
            elif m.group(1) in vistos:
                p += f'(?P=g{m.group(1)})'
            else:
                vistos.add(m.group(1))
                p += f'(?P<g{m.group(1)}>{CABE[k][int(m.group(1))] if k in CABE else ".*?"})'
        solto = re.sub(r'\{\d+\}', '', v)
        if k in CABE or LETRA.search(solto):
            modelos.append((re.compile(p, re.S | (re.I if k in CABE else 0)), PT[k], len(solto)))
    for p, v in nomes.items():
        _poe(v, p)
    modelos.sort(key=lambda m: -m[2])
    comecos = sorted((v for v in exato if v.endswith(' ') and LETRA.search(v)), key=len, reverse=True)
    fins = sorted((v for v in exato if v.startswith(' ') and LETRA.search(v)), key=len, reverse=True)


@functools.lru_cache(None)
def volta(t, n=0):
    """O que este texto pode ser em português."""
    if IDIOMA == 'pt' or not LETRA.search(t):
        return (t,)
    out = list(exato.get(t, ()))
    if t[0].isupper():
        out += [x[0].upper() + x[1:] for x in exato.get(t[0].lower() + t[1:], ()) if x[0].upper() + x[1:] not in out]
    if t.isupper() and not out:
        out += [x.upper() for v, l in exato.items() if v.upper() == t for x in l][:3]
    if n < 4:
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
        if not out:
            for s in ('\n\n', '\n', '   ·   ', '  ·  ', ' · ', ': ', '. ', ', ', '   '):
                if s in t.strip():
                    partes = t.split(s)
                    v = [volta(p, n + 1)[0] if p else '' for p in partes]
                    if v != partes:
                        out.append(s.join(v))
                        break
        if not out:
            for v in fins:
                if t.endswith(v) and len(t) > len(v):
                    out += [volta(t[:-len(v)], n + 1)[0] + x for x in exato[v]]
            for v in comecos:
                if t.startswith(v) and len(t) > len(v):
                    out += [x + volta(t[len(v):], n + 1)[0] for x in exato[v]]
    return tuple(dict.fromkeys(out)) or (t,)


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
