"""Every form of every modern word, from the lists of Unitex-PB: only to check spelling and the rules of the app. It does not go in the app."""
import csv, os, sys, unicodedata, collections, pickle
from ler import DIC
B = DIC + '/unitex/'
D = B + 'dump/Inflection/'
sys.setrecursionlimit(10000)
nets = {}

def net(name):
    if name in nets: return nets[name]
    p = D + name + '.fst2'
    if not os.path.exists(p):
        nets[name] = None
        return None
    t = open(p, 'rb').read()
    for enc in ('utf-16', 'utf-8', 'latin-1'):
        try:
            s = t.decode(enc)
            if s[:3].isdigit(): break
        except UnicodeError: continue
    ls = s.split('\n')
    n = int(ls[0]); i = 1; graphs = {}
    for _ in range(n):
        g = int(ls[i].split()[0]); i += 1; st = []
        while ls[i].strip() != 'f':
            a = ls[i].split()
            if a[0] in ('t', ':'):
                v = list(map(int, a[1:]))
                st.append((a[0] == 't', [(v[j], v[j + 1]) for j in range(0, len(v) - 1, 2)]))
            i += 1
        i += 1
        graphs[g] = st
    tags = []
    while i < len(ls) and ls[i].strip() != 'f':
        if ls[i][:1] in '%@': tags.append(ls[i][1:].rstrip('\r'))
        i += 1
    nets[name] = (graphs, tags)
    return nets[name]

def paths(name):
    """All the ways through it: (what is done to the word, what it is then)."""
    n = net(name)
    if not n: return []
    graphs, tags = n
    import functools
    @functools.lru_cache(None)
    def of(g):
        st = graphs[g]; out = []
        def walk(s, ins, outs, deep):
            if deep > 40: return
            fin, tr = st[s]
            if fin: out.append((ins, outs))
            for tag, to in tr:
                if tag < 0:
                    for a, b in of(tag): walk(to, ins + a, outs + b, deep + 1)
                else:
                    x = tags[tag]; a, _, b = x.partition('/')
                    if a == '<E>': a = ''
                    walk(to, ins + (a,) if a else ins, outs + b, deep + 1)
        walk(0, (), '', 0)
        return out
    return of(-1)

def do(word, ops):
    w = list(word); at = len(w)
    for op in ops:
        for ch in ([op] if op.startswith('<') else op):
            if ch == 'L': at -= 1
            elif ch == 'R': at += 1
            elif ch == 'C':
                w.insert(at, w[at - 1] if at else ''); at += 1
            elif ch == 'D':
                if at: del w[at - 1]; at -= 1
            elif ch == 'U': w[at - 1] = w[at - 1].upper()
            elif ch == 'P': w[at - 1] = w[at - 1].lower()
            elif ch.startswith('<'): return None
            else:
                # What is written goes over what was there.
                w[at:at + 1] = [ch]; at += 1
    return ''.join(w[:at])

if __name__ == '__main__':
    miss = collections.Counter(); forms = collections.defaultdict(set)
    for r in csv.reader(open(B + 'data/mirror/DELAS.csv', encoding='utf-8')):
        if len(r) < 2 or r[0] == 'canonical_form': continue
        w, g = r[0], r[1].split('+')[0]
        kind = ''.join(c for c in g if c.isalpha())
        ps = paths(g)
        if not ps:
            miss[g] += 1; forms[w].add((w, kind[:1] if kind[:1] in 'NAV' and kind not in ('ADV',) else kind)); continue
        for ops, feat in ps:
            f = do(w, ops)
            if f: forms[f].add((w, kind[0]))
    print(len(forms), miss.most_common(20))
    pickle.dump(dict(forms), open(DIC + '/formas.pickle', 'wb'))
