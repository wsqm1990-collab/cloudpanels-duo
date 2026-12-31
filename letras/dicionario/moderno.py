"""From the spelling of 1913 to the one of today. A word only changes into another one that exists today; when none does, only what is sure changes."""
import re, pickle, unicodedata, functools, collections
from ler import DIC

def ao90(w):
    """The list is from before 2009."""
    w = w.replace('ü', 'u').replace('Ü', 'U')
    if re.search(r'[éó]i(?!s?$)', w) and not re.search(r'[rnlx]$', w):
        w = re.sub(r'éi(?!s?$)', 'ei', w); w = re.sub(r'ói(?!s?$)', 'oi', w)
    w = re.sub(r'ôo(s?)$', r'oo\1', w); w = re.sub(r'êem$', 'eem', w)
    w = re.sub(r'([aeo]i)ú(?=[bcdfgjlmnpqrtvxz][aeo])', r'\1u', w)
    return {'pára': 'para', 'pêlo': 'pelo', 'pêlos': 'pelos', 'pólo': 'polo', 'pólos': 'polos', 'pêra': 'pera', 'péla': 'pela', 'pélas': 'pelas', 'pélo': 'pelo'}.get(w, w)

FORMS = {}
def load():
    global FORMS
    if FORMS: return FORMS
    raw = pickle.load(open(DIC + '/simples.pickle', 'rb'))
    for w, v in raw.items():
        a = ao90(w)
        FORMS.setdefault(a, set()).update((ao90(x), k) for x, k in v)
    for w in 'à às àquele àquela àqueles àquelas àquilo dentre dalém daquém ex cujo cuja cujos cujas'.split(): FORMS.setdefault(w, {(w, 'PREP')})
    return FORMS

TO = {'á': 'à', 'ás': 'às', 'áquele': 'àquele', 'áquelle': 'àquele', 'áquella': 'àquela', 'áquelles': 'àqueles', 'áquellas': 'àquelas', 'áquillo': 'àquilo',
      'quási': 'quase', 'quasi': 'quase', 'deante': 'diante', 'adeante': 'adiante', 'deminuir': 'diminuir', 'deminuição': 'diminuição', 'deminuido': 'diminuído', 'deminutivo': 'diminutivo', 'deminuto': 'diminuto', 'menór': 'menor',
      'egreja': 'igreja', 'egrejas': 'igrejas', 'edade': 'idade', 'edades': 'idades', 'egual': 'igual', 'eguaes': 'iguais', 'mêsa': 'mesa', 'cousa': 'coisa', 'cousas': 'coisas',
      'oiro': 'ouro', 'oiros': 'ouros', 'toiro': 'touro', 'toiros': 'touros', 'coiro': 'couro', 'coiros': 'couros', 'loiro': 'louro', 'loira': 'loura', 'loiros': 'louros', 'moiro': 'mouro', 'moiros': 'mouros', 'moira': 'moura', 'loiça': 'louça', 'loiças': 'louças', 'thesoiro': 'tesouro', 'tesoiro': 'tesouro', 'doirado': 'dourado', 'doirada': 'dourada', 'doirar': 'dourar', 'vassoira': 'vassoura', 'tesoira': 'tesoura', 'lavoira': 'lavoura', 'cenoira': 'cenoura', 'manjadoira': 'manjedoura',
      'proprio': 'próprio', 'pratíca': 'prática', 'intimo': 'íntimo', 'mê': 'me', 'ha': 'há', 'dahi': 'daí', 'ahi': 'aí', 'alli': 'ali', 'aqui': 'aqui', 'dalli': 'dali', 'sinão': 'senão', 'sí': 'si', 'ti': 'ti', 'pé': 'pé', 'só': 'só', 'pera': 'pera', 'atraz': 'atrás', 'traz': 'traz', 'detraz': 'detrás', 'apóz': 'após', 'mez': 'mês', 'mezes': 'meses',
      'francez': 'francês', 'portuguez': 'português', 'inglez': 'inglês', 'hespanhol': 'espanhol', 'hespanha': 'espanha', 'brasil': 'brasil', 'europêu': 'europeu', 'todavia': 'todavia', 'êlle': 'ele', 'elle': 'ele', 'ella': 'ela', 'céo': 'céu', 'véo': 'véu', 'chapéo': 'chapéu', 'páo': 'pau', 'páu': 'pau', 'máo': 'mau', 'máu': 'mau', 'máo-': 'mau', 'nús': 'nus', 'nú': 'nu', 'crú': 'cru', 'crús': 'crus', 'tabú': 'tabu',
      'taboleiro': 'tabuleiro', 'chícara': 'xícara', 'chícaras': 'xícaras', 'chiça': 'chiça', 'chicada': 'chicada', 'endiche': 'endiche', 'egreja': 'igreja', 'isófago': 'esôfago', 'isóphago': 'esôfago', 'enarmonia': 'enarmonia', 'morphea': 'morfeia', 'patulea': 'patuleia', 'teixugo': 'texugo', 'teixugos': 'texugos', 'coleitor': 'coletor', 'colleitor': 'coletor', 'infieis': 'infiéis', 'aneis': 'anéis', 'gerarchia': 'hierarquia', 'gerarquia': 'hierarquia', 'gerárchico': 'hierárquico', 'gerárchica': 'hierárquica', 'cosedura': 'cosedura', 'azinha': 'azinha', 'azinhas': 'azinhas', 'bdéllio': 'bdélio', 'recábdo': 'recado', 'súbtil': 'sutil', 'obuzes': 'obuses', 'subtilmente': 'sutilmente', 'taboleiros': 'tabuleiros', 'taboleta': 'tabuleta', 'epitheto': 'epíteto', 'epithetos': 'epítetos', 'pharmácia': 'farmácia', 'san': 'são', 'alter': 'alter', 'des': 'des', 'days': 'days', 'comm': 'comm', 'bras': 'bras', 'hispano': 'hispano', 'álem': 'além', 'eio': 'eio', 'horal': 'horal', 'reptis': 'répteis', 'reptís': 'répteis', 'volcão': 'vulcão', 'volcões': 'vulcões', 'volcoens': 'vulcões', 'ceremónia': 'cerimônia', 'ceremónias': 'cerimônias', 'quaesquer': 'quaisquer', 'gôa': 'goa', 'engulir': 'engolir', 'deshonra': 'desonra', 'deshonesto': 'desonesto', 'deshumano': 'desumano', 'adherente': 'aderente', 'baccho': 'baco', 'viterbo': 'viterbo', 'minho': 'minho', 'timor': 'timor', 'carcunda': 'corcunda', 'frauta': 'flauta', 'escárneo': 'escárnio', 'póde': 'pode', 'pódem': 'podem', 'fórma': 'forma', 'fórmas': 'formas', 'mãi': 'mãe', 'mãis': 'mães', 'pae': 'pai', 'paes': 'pais', 'dansa': 'dança', 'dansar': 'dançar', 'dansas': 'danças', 'pêssego': 'pêssego', 'ruído': 'ruído', 'veneravel': 'venerável', 'facto': 'fato', 'factos': 'fatos', 'acto': 'ato', 'actos': 'atos', 'contacto': 'contato', 'contactos': 'contatos', 'aspecto': 'aspecto', 'súbdito': 'súdito', 'súbditos': 'súditos', 'subtil': 'sutil', 'subtis': 'sutis', 'subtileza': 'sutileza', 'registo': 'registro', 'connosco': 'conosco', 'comnosco': 'conosco', 'húmido': 'úmido', 'húmida': 'úmida', 'húmidos': 'úmidos', 'húmidas': 'úmidas', 'humidade': 'umidade', 'humedecer': 'umedecer', 'hombro': 'ombro', 'hombros': 'ombros', 'herva': 'erva', 'hervas': 'ervas', 'hervário': 'ervário', 'planície': 'planície', 'quere': 'quer', 'comtudo': 'contudo', 'comquanto': 'conquanto', 'emquanto': 'enquanto', 'tambem': 'também', 'porêm': 'porém', 'alêm': 'além', 'dalêm': 'dalém', 'aquêm': 'aquém', 'alguem': 'alguém', 'ninguem': 'ninguém', 'refém': 'refém', 'óptimo': 'ótimo', 'óptima': 'ótima', 'baptismo': 'batismo', 'baptizar': 'batizar', 'baptista': 'batista'}

BACK = {'á': 'a', 'à': 'a', 'â': 'a', 'é': 'e', 'è': 'e', 'ê': 'e', 'í': 'i', 'ì': 'i', 'î': 'i', 'ó': 'o', 'ò': 'o', 'ô': 'o', 'ú': 'u', 'ù': 'u', 'û': 'u', 'ý': 'i', 'ỳ': 'i', 'ÿ': 'i', 'ï': 'i', 'ü': 'u', 'ë': 'e', 'ö': 'o'}
MARK = {'a': 'áâ', 'e': 'éê', 'i': 'í', 'o': 'óô', 'u': 'ú'}

def bare(w): return ''.join(BACK.get(c, c) for c in w)

def shapes(w):
    """The ways that the letters may be today, without looking at accents. From the most to the least likely."""
    SURE = [('ph', 'f'), ('th', 't'), ('rrh', 'rr'), ('rh', 'r'), ('y', 'i'), ('ý', 'í'), ('ll', 'l'), ('ff', 'f'), ('tt', 't'), ('nn', 'n'), ('mm', 'm'), ('pp', 'p'), ('dd', 'd'), ('gg', 'g'), ('bb', 'b'), ('kh', 'c')]
    for a, b in SURE: w = w.replace(a, b)
    w = re.sub(r'cc(?=[aou lr])', 'c', w); w = re.sub(r'^sc(?=[eiéíêy])', 'c', w)
    w = re.sub(r'(?<=[aeiouáéíóúâêô])h(?=[aeiouáéíóúâêô])', '', w)
    w = re.sub(r'mpt', 'nt', w);     out = [w]
    def also(rx, to):
        for x in list(out):
            for m in re.finditer(rx, x):
                y = x[:m.start()] + m.expand(to) + x[m.end():]
                if y not in out and len(out) < 400: out.append(y)
    also(r'aes$', 'ais'); also(r'óes$', 'óis'); also(r'oes$', 'óis'); also(r'ues$', 'uis'); also(r'ue$', 'ui'); also(r'áe$', 'ai'); also(r'ae$', 'ai'); also(r'óe$', 'ói'); also(r'oe$', 'ói'); also(r'éo(s?)$', r'éu\1'); also(r'eo(s?)$', r'eu\1'); also(r'áo(s?)$', r'au\1'); also(r'ao(s?)$', r'au\1'); also(r'io(s?)$', r'iu\1')
    also(r'cç', 'ç'); also(r'cc(?=[eiéíêy])', 'c'); also(r'pç', 'ç'); also(r'pc(?=[eiéí])', 'c'); also(r'ct', 't'); also(r'ct', 't'); also(r'pt', 't'); also(r'gm', 'm'); also(r'mn', 'n'); also(r'(?<=si)gn', 'n'); also(r'(?<=x)c(?=ept)', 'c'); also(r'^ps', 's')
    also(r'(?<=[xsdb])h', ''); also(r'(?<=^in)h', '')
    also(r'ch(?=[aoulrnáóôâú])', 'c'); also(r'ch(?=[eiéíêy])', 'qu')
    also(r'an(s?)$', r'ã\1'); also(r'êz$', 'ês'); also(r'ez$', 'ês'); also(r'iz$', 'is')
    if re.search(r'[áéíóú].*z$', w): also(r'z$', 's')
    also(r'oi(?=[rç])', 'ou'); also(r'êa$', 'eia'); also(r'êo$', 'eio'); also(r'k', 'c'); also(r'k', 'qu'); also(r'm(?=[^pbaeiouáéíóúâêôãõ])', 'n'); also(r'n(?=[pb])', 'm')
    # What follows is less sure: only one of these at a time, and never in a small word.
    sure = list(out)
    if len(w) > 5:
        for rx, to in ((r'^h(?=um|om|on|ir|esp|ar[ep]|er)', ''), (r'h$', ''), (r'en(s?)$', 'ém'), (r's$', 'z'), (r'z', 's'), (r's', 'z'), (r'ss', 'ç'), (r'ç', 'ss'), (r'ou', 'oi'), (r'g(?=[ei])', 'j'), (r'j(?=[ei])', 'g'), (r'^en', 'in'), (r'^in', 'en'), (r'^em', 'im'), (r'^im', 'em'), (r'^de', 'di'), (r'^di', 'de'), (r'x', 'cs')):
            for x in sure:
                for m in re.finditer(rx, x):
                    y = x[:m.start()] + m.expand(to) + x[m.end():]
                    if y not in out and len(out) < 700: out.append(y)
    return out

def marks(w):
    """The ways of putting an accent on it, beginning with the one that it has."""
    out = [w]
    b = bare(w)
    at = [i for i, c in enumerate(w) if c != b[i]]
    def add(x):
        if x not in out: out.append(x)
    # The other kind of the same accent, before an m or an n: "antimónio" is "antimônio".
    for i in at:
        if b[i + 1:i + 2] in ('m', 'n'):
            for m in MARK.get(b[i], ''): add(b[:i] + m + b[i + 1:])
    add(b)
    for i in at:
        for m in MARK.get(b[i], ''): add(b[:i] + m + b[i + 1:])
    for i in at: add(w[:i] + b[i] + w[i + 1:])
    for i, c in enumerate(b):
        for m in MARK.get(c, ''): add(b[:i] + m + b[i + 1:])
    return out

SURELY = [('ph', 'f'), ('th', 't'), ('rrh', 'rr'), ('rh', 'r'), ('y', 'i'), ('ý', 'í'), ('ll', 'l'), ('ff', 'f'), ('tt', 't'), ('nn', 'n'), ('mm', 'm'), ('pp', 'p'), ('dd', 'd'), ('gg', 'g'), ('bb', 'b')]

# Written in two ways even today: here, as in Brazil.
STEMS = [(r'assumpt', 'assunt'), (r'sumptu', 'suntu'), (r'indemni', 'indeni'), (r'indemne', 'indene'), (r'^omni(?=[pscv])', 'oni'), (r'susceptí', 'suscetí'), (r'susceptib', 'suscetib'), (r'secç', 'seç'), (r'^seccion', 'secion'), (r'^tacto', 'tato'), (r'^contacto', 'contato'), (r'táctil', 'tátil'), (r'táctica', 'tática'), (r'táctico', 'tático'), (r'^jacto', 'jato'), (r'objectiv', 'objetiv'), (r'desinfect', 'desinfet'), (r'^(electro)(?=\w{3})', 'eletro'), (r'electri', 'eletri'), (r'eléctri', 'elétri'), (r'refract', 'refrat'), (r'^factura', 'fatura'), (r'manufactur', 'manufatur'), (r'lacticín', 'laticín'), (r'^céptic', 'cétic'), (r'^cepticism', 'ceticism'), (r'^victór', 'vitór'), (r'accessív', 'acessív'), (r'^ducto', 'duto'), (r'^sector', 'setor'), (r'inactiv', 'inativ'), (r'flecti', 'fleti'), (r'antárctic', 'antártic'), (r'^árctic', 'ártic'), (r'dialectal', 'dialetal'), (r'anecdot', 'anedot'), (r'^septentr', 'setentr'), (r'subtil', 'sutil'), (r'contráctil', 'contrátil'), (r'insurrecto', 'insurreto'), (r'difract', 'difrat'),
         (r'oir(?!\b)', 'our'), (r'oix', 'oux'), (r'oiç', 'ouç'), (r'^toicinh', 'toucinh'), (r'repois', 'repous'), (r'^pois(?=[aeo]\w|[ae]$)', 'pous'), (r'^(en)?lois', r'\1lous'), (r'alcoic', 'alcouc'), (r'boicel', 'boucel'), (r'lentejoil', 'lentejoul'), (r'ceroil', 'ceroul')]
def brazil(w):
    if w in ('pois', 'loire'): return w
    for a, b in STEMS:
        x = re.sub(a, b, w)
        if x != w: return x
    if re.search(r'ph|th|ll|nn', w):
        x = w
        for a, b in (('ph', 'f'), ('th', 't'), ('ll', 'l'), ('nn', 'n')): x = x.replace(a, b)
        for y in marks(x):
            if y in FORMS: return y
    return w

@functools.lru_cache(None)
def low(w):
    r, k = lower(w)
    return (ao90(brazil(r)) if k or len(r) > 5 else r), k

def lower(w):
    """w: in small letters. (the word of today, whether it is known)"""
    f = load()
    if w in TO: return TO[w], True
    w = re.sub(r'^adeant', 'adiant', re.sub(r'^egual', 'igual', re.sub(r'^crean', 'crian', w)))
    a = ao90(w)
    if a in f: return a, True
    if len(w) < 3 and w not in ('sê',): return w, False
    for s in shapes(w):
        for m in marks(s):
            m = ao90(m)
            if m in f: return m, True
    # Not one that is known: what always changes, and the accents that Brazil writes in another way.
    for x, y in SURELY: w = w.replace(x, y)
    w = re.sub(r'^sc(?=[eiéíê])', 'c', w); w = re.sub(r'aes$', 'ais', w); w = re.sub(r'cç', 'ç', w); w = re.sub(r'cc(?=[aou])', 'c', w)
    w = re.sub(r'ó(?=[mn][aeiou])', 'ô', w); w = re.sub(r'é(?=[mn][aeiou])', 'ê', w)
    w = re.sub(r'[àèìòù]', lambda m: BACK[m.group()], w)
    return ao90(w), False

FIRST = {'a': 'áâ', 'e': 'éê', 'i': 'í', 'o': 'óô', 'u': 'ú'}

def head(w, thing):
    """The word that an entry is about. thing: it is the name of something, and not a verb: some were printed there without their accents."""
    w = w.replace('ẽ', 'e').replace('ũ', 'u').replace('ĩ', 'i')
    r, k = low(w)
    f = load()
    if thing and k and not any(x == r and c in 'NA' for x, c in f.get(r, ())):
        for y in marks(r):
            if any(x == y and c in 'NA' for x, c in f.get(y, ())): return y
    return r

def word(w):
    w = w.replace('ẽ', 'e').replace('ũ', 'u').replace('ĩ', 'i')
    l = w.lower()
    if l == w: return low(w)[0]
    r = low(l)[0]
    # A capital letter was printed without its accent: "Arvore" is "Árvore".
    f = load()
    if len(r) > 3 and r[0] in FIRST and not any(x == r and k in 'NA' for x, k in f.get(r, ())):
        for a in FIRST[r[0]]:
            y = a + r[1:]
            if any(k in 'NA' for x, k in f.get(y, ())):
                r = y; break
    if w.isupper() and len(w) > 1: return r.upper() if not re.fullmatch(r'[IVXLC]+', w) else w
    return r[:1].upper() + r[1:]

def text(s):
    def one(m):
        w = m.group()
        # An abbreviation stays as it is.
        if s[m.end():m.end() + 1] == '.' and len(w) < 6 and w.lower() not in load() and low(w.lower())[0] not in load(): return w
        return word(w)
    return re.sub(r'[^\W\d_]+', one, s)
