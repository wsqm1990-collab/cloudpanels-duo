"""From Dicionario Aberto to the file that goes in the app: the spelling of today, whole words where there were abbreviations, no quotations."""
import sys, re, html, collections, struct, zlib, pickle
from ler import DIC
from ler import entries
import moderno
from moderno import low, text, load, bare
load()

CLASS = {'m': 'substantivo masculino', 'f': 'substantivo feminino', 'adj': 'adjetivo', 'adv': 'advérbio', 'v': 'verbo', 't': 'transitivo', 'i': 'intransitivo', 'p': 'pronominal', 'pl': 'plural', 'loc': 'locução', 'interj': 'interjeição', 'pref': 'prefixo', 'suf': 'sufixo', 'pron': 'pronome', 'prep': 'preposição', 'conj': 'conjunção', 'art': 'artigo', 'part': 'particípio', 'num': 'numeral', 'fem': 'feminino', 'sing': 'singular'}
def kind(g):
    g = re.sub(r'\s+', ' ', g).strip().lower().replace(' ,', ',')
    if not g: return ''
    f = {'m.': 'substantivo masculino', 'f.': 'substantivo feminino', 'adj.': 'adjetivo', 'v. t.': 'verbo transitivo', 'v. i.': 'verbo intransitivo', 'v. p.': 'verbo pronominal', 'adv.': 'advérbio', 'm. e adj.': 'substantivo masculino e adjetivo', 'f. e adj.': 'substantivo feminino e adjetivo', 'm. pl.': 'substantivo masculino, no plural', 'f. pl.': 'substantivo feminino, no plural', 'pl.': 'no plural', 'm. e f.': 'substantivo masculino e feminino', 'm. ou f.': 'substantivo masculino ou feminino',
         'loc. adv.': 'locução adverbial', 'loc.': 'locução', 'loc. prep.': 'locução prepositiva', 'loc. conj.': 'locução conjuntiva', 'loc. interj.': 'locução interjetiva', 'loc. pron.': 'locução pronominal', 'interj.': 'interjeição', 'adj. f.': 'adjetivo feminino', 'adj. pl.': 'adjetivo, no plural', 'pref.': 'prefixo', 'suf.': 'sufixo', 'pron.': 'pronome', 'prep.': 'preposição', 'conj.': 'conjunção', 'v.': 'verbo', 'art.': 'artigo', 'v. t. e i.': 'verbo transitivo e intransitivo', 'v. i. e t.': 'verbo intransitivo e transitivo', 'v. i. e p.': 'verbo intransitivo e pronominal', 'v. t. e p.': 'verbo transitivo e pronominal', 'v. t., i. e p.': 'verbo transitivo, intransitivo e pronominal', 'm., f. e adj.': 'substantivo masculino e feminino, e adjetivo', 'm. f. e adj.': 'substantivo masculino e feminino, e adjetivo', 'm. f.': 'substantivo masculino e feminino', 'adv. e conj.': 'advérbio e conjunção'}
    if not g.endswith('.'): g += '.'
    if g in f: return f[g]
    if 'loc. adv' in g: return 'locução adverbial'
    # Anything else, piece by piece.
    out = re.sub(r'([a-z]+)\.', lambda m: CLASS.get(m.group(1), m.group(1)), g)
    out = out.replace('substantivo masculino substantivo feminino', 'substantivo masculino e feminino').replace('locução adjetivo', 'locução adjetiva').replace('impess', 'impessoal').replace('sufixo substantivo', 'sufixo de substantivo').replace('sufixo adjetivo', 'sufixo de adjetivo')
    return re.sub(r'\s+', ' ', out).strip(' .')

USE = {'prov.': 'regional, de Portugal', 'ant.': 'antigo', 'bras': 'Brasil', 'fig.': 'figurado', 'trasm.': 'Trás-os-Montes', 'pop.': 'popular', 'des.': 'fora de uso', 'bot.': 'botânica', 'med.': 'medicina', 'minh.': 'Minho', 'fam.': 'familiar', 'neol.': 'palavra nova em 1913', 'bras. do n': 'norte do Brasil', 'bras do n': 'norte do Brasil', 'zool.': 'zoologia', 'gír.': 'gíria', 'beir.': 'Beira', 'alent.': 'Alentejo', 'anat.': 'anatomia', 'ext.': 'por extensão', 'chím.': 'química', 'náut.': 'náutica', 'alg.': 'Algarve', 'miner.': 'mineralogia', 'p. us.': 'pouco usado', 'poét.': 'poético', 'bras. do s': 'sul do Brasil', 'gram.': 'gramática', 'chul.': 'grosseiro', 'mús.': 'música', 'dur.': 'Douro', 'deprec.': 'depreciativo', 'geol.': 'geologia', 'açor': 'Açores', 'jur.': 'direito', 'pleb.': 'popular', 'gal': 'do francês', 'angl': 'do inglês', 'phýs.': 'física', 'heráld.': 'brasões', 'pesc.': 'pesca', 'pharm.': 'farmácia', 'mad': 'Madeira', 'mathem.': 'matemática', 'burl.': 'por brincadeira', 'constr.': 'construção', 'geom.': 'geometria', 'bras. do rio': 'Brasil, Rio de Janeiro', 'terat.': 'medicina', 'cir.': 'cirurgia', 'hist. nat.': 'história natural', 'carp.': 'carpintaria', 'marn.': 'salinas', 'agr.': 'agricultura', 'physiol.': 'fisiologia', 'philol.': 'filologia', 'restrict.': 'em sentido restrito', 'rhet.': 'retórica', 'veter.': 'veterinária', 'espir.': 'espiritismo', 'infant.': 'infantil', 'archit.': 'arquitetura', 'arith.': 'aritmética', 'astron.': 'astronomia', 'taur.': 'touradas', 'typ.': 'tipografia', 'phot.': 'fotografia', 'escol.': 'escola', 'irón.': 'irônico', 'philos.': 'filosofia', 'serralh.': 'serralheria', 'geogr.': 'geografia', 'ichthyol.': 'peixes', 'obsol.': 'fora de uso', 'cyn.': 'caça', 'artilh.': 'artilharia', 'anthrop.': 'antropologia', 'theol.': 'teologia', 'prolóq.': 'provérbio', 'mil.': 'militar', 'chapel.': 'chapelaria', 'entom.': 'insetos', 'pint.': 'pintura', 'marcen.': 'marcenaria', 'biol.': 'biologia', 'eccles.': 'igreja', 'gymn.': 'ginástica', 'veloc.': 'ciclismo', 'topogr.': 'topografia', 'mod.': 'moderno', 'polit.': 'política', 'archeol.': 'arqueologia', 'mecan.': 'mecânica', 'techn.': 'técnica', 'marit.': 'marítimo', 'improp.': 'impróprio', 'bras. de minas': 'Brasil, Minas Gerais', 'extrem.': 'Estremadura', 'gír. lisb.': 'gíria de Lisboa', 'bras. riograndense': 'Brasil, Rio Grande do Sul', 'bras. do amaz': 'Brasil, Amazonas', 'bras. dos sertões do n': 'sertões do norte do Brasil', 'port': 'Portugal', 't. eccles': 'igreja', 't. de pare -de-coira': 'Paredes de Coura', 't. de pare-de-coira': 'Paredes de Coura'}
PLACES = {'Lisbôa': 'Lisboa', 'Pôrto': 'Porto', 'Nazareth': 'Nazaré', 'Baía': 'Bahia', 'Baia': 'Bahia', 'Coímbra': 'Coimbra', 'Vianna': 'Viana', 'Gôa': 'Goa', 'San-Paulo': 'São Paulo', 'S. Paulo': 'São Paulo', 'San-Thomé': 'São Tomé', 'Mato-Grosso': 'Mato Grosso', 'Cabo-Verde': 'Cabo Verde', 'Raínha': 'Rainha', 'Amaz': 'Amazonas', 'Áfr. Or. Port': 'África Oriental', 'Áfr. Occid. Port': 'África Ocidental', 'África Port': 'África portuguesa', 'África port': 'África portuguesa', 'Índia port': 'Índia portuguesa', 'Índia Port': 'Índia portuguesa', 'Índ. Port': 'Índia portuguesa', 'Rio-Grande-do-Sul': 'Rio Grande do Sul', 'Rio-Grande-do-Norte': 'Rio Grande do Norte', 'Espírito-Santo': 'Espírito Santo'}
REGIONS = ('Trás-os-Montes', 'Minho', 'Alentejo', 'Beira', 'Algarve', 'Douro', 'Estremadura', 'Açores', 'Madeira')
def use(kinds, g):
    g = re.sub(r'\s+', ' ', g).strip()
    if kinds == 'obs': return ''
    l = g.lower()
    for x in (l, l + '.', l.rstrip('.'), re.sub(r'^t\. ', '', l)):
        if x in USE: return USE[x]
    m = re.match(r'^(T|t|Bras|bras|Loc)\. (?:de|do|da|dos|das) (.+)$', g)
    if m:
        p = m.group(2).rstrip('.')
        p = PLACES.get(p, p)
        return ('Brasil, ' if m.group(1).lower() == 'bras' else 'regional, ' if p[:1].isupper() else 'palavra de ') + p
    m = re.match(r'^[Gg]ír\. (ant\. )?(de|do|da|dos|das) (.+)$', g)
    if m: return 'gíria ' + ('antiga ' if m.group(1) else '') + m.group(2) + ' ' + PLACES.get(m.group(3).rstrip('.'), m.group(3).rstrip('.'))
    return PLACES.get(g, text(g)).rstrip('.') if len(g) > 6 else text(g)

def uses(l):
    l = list(dict.fromkeys(l))
    if any(x in REGIONS for x in l):
        l = [x for x in l if x != USE['prov.']]
        l = ['regional, ' + x if x in REGIONS and not any(y in REGIONS for y in l[:i]) else x for i, x in enumerate(l)]
    if any(x.startswith('Brasil, ') for x in l): l = [x for x in l if x != 'Brasil']
    return ', '.join(l)

def clean(s):
    s = re.sub(r'<ref>\s*\(V\.\s*<term>(.*?)</term>\s*\)\s*</ref>', r'Ver _\1_.', s, flags=re.S)
    s = re.sub(r'<cit>.*?</cit>', ' ', s, flags=re.S)
    s = html.unescape(re.sub(r'<[^>]+>', ' ', s))
    return s

ETYM = re.compile(r'^\(?\s*(?:De|Do|Da|Dos|Por|Cp\.|Lat\.|Gr\.|Cast\.|Fr\.|It\.|Ingl\.|Ár\.|T\. |Contr\.|Cont\.|Metáth\.|Corr\.|B\. lat\.|Al\.|Do\.|Alter[.,]).{0,200}\)\s*\.?$')
SHORT = [(r'\bDo gr\.', 'Do grego'), (r'\bDo\. gr\.', 'Do grego'), (r'\bGr\.', 'Grego'), (r'\bDo lat\.', 'Do latim'), (r'\bdo lat\.', 'do latim'), (r'\bLat\.', 'Latim'), (r'\blat\.', 'latim'), (r'\bB\. latim', 'Baixo latim'), (r'\bb\. latim', 'baixo latim'), (r'\bCast\.', 'Castelhano'), (r'\bcast\.', 'castelhano'), (r'\bFr\.', 'Francês'), (r'\bfr\.', 'francês'), (r'\bIt\.', 'Italiano'), (r'\bit\.', 'italiano'), (r'\bIngl\.', 'Inglês'), (r'\bingl\.', 'inglês'), (r'\bÁr\.', 'Árabe'), (r'\bár\.', 'árabe'), (r'\bAl\.', 'Alemão'), (r'\bal\.', 'alemão'), (r'\bgr\.', 'grego'), (r'\bhyp\.', 'hipotético'), (r'\bpriv\.', 'privativo'), (r'\bn\. p\.', 'nome próprio'), (r'\bprov\.', 'provençal'), (r'\bCont(r|)\.', 'Contração'), (r'\bcontr\.', 'contração'), (r'\bCorr\.', 'Corrupção'), (r'\bcorr\.', 'corrupção'), (r'\bMetáth\.', 'Metátese'), (r'\bAlter[.,]', 'Alteração'), (r'\balter\.', 'alteração'), (r'\bport\.', 'português'), (r'\bpref\.', 'prefixo'), (r'\bsuf\.', 'sufixo'), (r'\bgerm\.', 'germânico'), (r'\bpart\.', 'particípio'), (r'\brad\.', 'radical'), (r'\bfem\.', 'feminino'), (r'\bV\. ', 'Ver '), (r'\bCp\. ', 'Compare com '), (r'\bcp\. ', 'compare com ')]
def italic_kept(s, f):
    """f only on what is not between two of these: _ . In an etymology what is there belongs to another language."""
    p = s.split('_')
    return '_'.join(x if i % 2 else f(x) for i, x in enumerate(p))

def etym(s):
    s = re.sub(r'\s+', ' ', html.unescape(re.sub(r'<[^>]+>', ' ', s))).strip()
    s = s.strip('.').strip()
    if s.startswith('(') and s.endswith(')'): s = s[1:-1]
    for a, b in SHORT: s = re.sub(a, b, s)
    own = re.match(r'^(De|Por|Contração de|Do prefixo)\b', s) and not re.search(r'latim|grego|francês|inglês|árabe|castelhano|italiano|alemão', s)
    s = text(s) if own else italic_kept(s, text)
    s = s.strip()
    return s[:1].upper() + s[1:] if s else ''

MORE = [(r'\bdiccion\.', 'dicionários'), (r'\bdesign\.', 'designação'), (r'\bCorr\. de', 'Corrupção de'), (r'\bcorr\. de', 'corrupção de'), (r'\bAlter[.,] de', 'Alteração de'), (r'\bContr?\. de', 'Contração de'), (r'\bT\. de', 'Termo de'), (r'\bn\. p\.', 'nome próprio'), (r'\badj\.', 'adjetivo'), (r'\bpl\.', 'plural'), (r'\bsing\.', 'singular'), (r'\bport\.', 'português'), (r'\bHist\. Nat\.', 'História Natural'), (r'\bvb\.', 'verbete'), (r'\bloc\.', 'locução'), (r'\bsubst\.', 'substantivo')]
def lines(d):
    out = []; et = ''
    for l in clean(d).split('\n'):
        l = re.sub(r'\s+', ' ', l).strip()
        if not l: continue
        if ETYM.match(l) and ('_' in l or 'lat.' in l):
            et = et or etym(l); continue
        l = re.sub(r'\s*\(?\bCf\. .*$', '', l).strip()
        l = re.sub(r'\bCp\. ', 'Compare com ', l); l = l.replace('--', ' — ')
        l = re.sub(r'^\(?V\. (_[^_]+_)(?:,? etc\.?)?\)?\.?$', r'Ver \1.', l)
        for a, b in MORE: l = re.sub(a, b, l)
        m = re.match(r'^_([mfMF]\.|[aA]dj\.|[aA]dv\.|[vV]\. [tip]\.)_\s*(?:\(e der\.\)\s*\.?)?\s*(.*)$', l)
        if m:
            if not m.group(2): out.append('\x04' + kind(m.group(1))); continue
            l = m.group(2)
        l = re.sub(r'\s*\(e der\.?\)\s*\.?', '', l)
        if not re.search(r'\w{2}', l): continue
        # Whose words they are, and in which page: what matters is how the word is used.
        l = re.sub(r'(»\.?)\s*(?:\(?[A-ZÁÉÍÓÚÂÊÔÃÕ\d_]|\()[^»«]*$', r'\1', l)
        l = re.sub(r'\(O mesmo sign\.\)\.?', 'O mesmo significado.', l)
        l = re.sub(r'\s+([,;.:!?)])', r'\1', l)
        l = text(l)
        l = re.sub(r'\b([Àà]) cerca (?=d)', lambda m: 'Acerca ' if m.group(1) == 'À' else 'acerca ', l)
        l = re.sub(r'\b([dn]a|à|a) Baía\b', r'\1 Bahia', l)
        l = re.sub(r'\b(São|Santo|Santa|Rio|Mato|Minas|Cabo|Espírito|Porto|Nova|Novo)-(?=[A-ZÁÉÍÓÚd])([\w]+)(?:-([dD]\w+|[A-Z]\w+))?(?:-([A-Z]\w+))?', lambda m: ' '.join(x for x in m.groups() if x), l)
        if l.count('_') % 2: l = l.replace('_', '')
        l = l[:1].upper() + l[1:]
        if l[-1] not in '.!?…)"': l += '.'
        out.append(l)
    return out, et

def plain(s):
    """As the app looks for it."""
    import unicodedata
    s = ''.join({'æ': 'a', 'ø': 'o', 'œ': 'o', 'ß': 's', 'ı': 'i', 'ł': 'l', 'ð': 'd', 'þ': 't', 'ª': 'a', 'º': 'o', '’': "'", '‘': "'", '–': '-', '—': '-'}.get(c, c) for c in s.lower())
    return ''.join(c for c in unicodedata.normalize('NFD', s) if not unicodedata.combining(c))

def main():
    book = collections.OrderedDict(); drop = 0; total = 0
    for h, e in entries():
        total += 1
        h = re.sub(r'^[*\s]+|[\s*,.]+$', '', h)
        parts = re.split(r'([-\s])', h.lower())
        g = re.search(r'<gramGrp>\s*([mf]|adj)\b', e)
        new = ''.join(moderno.head(x, bool(g) and len(parts) == 1) if re.match(r'\w', x) else x for x in parts)
        if h.endswith('...'): new = new.rstrip('.')
        head = new
        senses = []; et = ''
        for s in re.findall(r'<sense\b[^>]*>(.*?)</sense>', e, re.S):
            g = re.search(r'<gramGrp>(.*?)</gramGrp>', s, re.S)
            us = [u for u in (use(a, b) for a, b in re.findall(r'<usg type="(\w+)">(.*?)</usg>', s, re.S)) if u]
            ds = []
            for d in re.findall(r'<def>(.*?)</def>', s, re.S):
                a, b = lines(d); ds += a; et = et or b
            k = kind(g.group(1)) if g else ''
            for x in ds:
                if x[0] == '\x04' and not k: k = x[1:]
            ds = [x for x in ds if x[0] != '\x04']
            if not ds: continue
            senses.append((k, uses(us), ds))
        m = re.search(r'<etym[^>]*>(.*?)</etym>', e, re.S)
        if m: et = etym(m.group(1)) or et
        # Only another way of writing the same word.
        if len(senses) == 1 and len(senses[0][2]) == 1:
            r = re.match(r'^(?:Ver|O mesmo que|O mesmo ou melhor que|Forma antiga de|Melhor grafia que|Outra forma de) _(.+?)_', senses[0][2][0])
            if r and plain(r.group(1)) == plain(head):
                drop += 1; continue
        if not senses: drop += 1; continue
        if len(et) > 160: et = ''
        # Said before, with the same words: it was there in the old spelling too.
        def all_of(x): return {d for _, _, ds in x for d in ds}
        key = plain(head); key = key[:-3] if key.endswith('-se') and len(key) > 5 else key
        same = next((x for x in book.get(key, ()) if all_of(senses) <= all_of(x[1])), None)
        if same: drop += 1; continue
        # Nearly the same words, printed twice: the longer one stays.
        def words(x): return {w for _, _, ds in x for d in ds for w in re.findall(r'\w{3,}', d.lower())}
        mine = words(senses)
        for i, x in enumerate(book.get(key, ())):
            if x[0] != head: continue
            his = words(x[1])
            if min(len(mine), len(his)) > 5 and len(mine & his) >= .82 * min(len(mine), len(his)):
                if len(mine) > len(his): book[key][i] = (head, senses, et or x[2])
                break
        else: i = -1
        if i >= 0: drop += 1; continue
        book.setdefault(key, []).append((head, senses, et))
    from mais import MORE
    more = 0
    for h, ss in MORE:
        k = plain(h); k = k[:-3] if k.endswith('-se') else k
        if any(x[0] == h for x in book.get(k, ())): continue
        book.setdefault(k, []).insert(0, (h, ss, '')); more += 1
    print('acrescentadas', more)
    print('verbetes', total, 'sem os repetidos', drop, 'chaves', len(book))
    pickle.dump(book, open(DIC + '/livro.pickle', 'wb'))

if __name__ == '__main__': main()
