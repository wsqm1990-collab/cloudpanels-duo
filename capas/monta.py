#!/usr/bin/env python3
"""A lista das capas verdadeiras dos jogos: que nomes há na coleção pública do libretro, e qual é a de cada arquivo conhecido.
O app leva só esta lista. As imagens ficam lá, e cada tablet busca as dos jogos que tem.

Uso: monta.py <pasta com as cópias> <saída>. As cópias, só com os nomes, sem as imagens:
  git clone --filter=blob:limit=400 --no-checkout --depth 1 https://github.com/libretro-thumbnails/<videogame>
  git clone --filter=blob:none --no-checkout --depth 1 https://github.com/libretro/libretro-database
Para cada videogame saem dois arquivos: <id>.txt, com um título por linha e, depois dele, separadas por tabulações, as capas que
ele tem (região, versão), a mais comum primeiro; e <id>.bin, em ordem: o número do arquivo (CRC-32), a linha e qual das capas dela.
Nos fliperamas o jogo é conhecido pelo nome curto do arquivo, que nunca muda: o número é o CRC-32 desse nome, e as capas são os
folhetos de propaganda. Quem é quem vem de assets/capas/placas.txt, que ci/placas.py faz.

A libretro-database é CC BY-SA 4.0 (creativecommons.org/licenses/by-sa/4.0), e a lista que sai daqui também."""
import collections, os, re, struct, subprocess, sys, unicodedata, zlib

SISTEMAS = {'snes': 'Nintendo - Super Nintendo Entertainment System', 'md': 'Sega - Mega Drive - Genesis', 'gba': 'Nintendo - Game Boy Advance'}
REGIOES = ['USA', 'World', 'Brazil', 'Europe', 'United Kingdom', 'Australia', 'Canada']  # O que se conhece por aqui primeiro.
ROMANOS = {'ii': '2', 'iii': '3', 'iv': '4', 'vi': '6', 'vii': '7', 'viii': '8', 'ix': '9', 'xi': '11', 'xii': '12', 'xiii': '13', 'xiv': '14', 'xv': '15'}
SEM = {'the', 'a', 'an', 'and', 'n', 'version'}


def git(d, *a):
    return subprocess.run(['git', '-C', d, *a], capture_output=True, check=True, env={**os.environ, 'GIT_NO_LAZY_FETCH': '1'}).stdout


def palavras(s):
    """O mesmo que Covers.words, no app: um tem de concordar com o outro."""
    s = ''.join(c for c in unicodedata.normalize('NFD', s.lower()) if not unicodedata.combining(c))
    s = re.sub(r"['’`]", '', s)
    r = []
    for n, p in enumerate(re.findall(r'[^\W\d_]+|\d+', s)):
        p = ROMANOS.get(p, '5' if p == 'v' and n else p)
        if p not in SEM:
            r.append(p)
    return r


def chave(s):
    return ''.join(palavras(s))


def parte(nome):
    i = nome.find(' (')
    return (nome, '') if i < 0 else (nome[:i], nome[i + 1:])


COMUM = re.compile(r'\((Rev|v\d|V\d|Disc|Disk|Alt|EDC|NTSC|PAL|Unl|(CGB\+)?SGB Enhanced|GB Compatible|Rumble Version|Made in|[A-Z][a-z](-[A-Z]+)?([,+][A-Z][a-z](-[A-Z]+)?)*\))')


def peso(marca):
    """Quanto menor, antes ela vem: a região que se conhece, sem nada de especial, e curta."""
    m = re.match(r'\(([^)]*)\)', marca)
    regioes = m.group(1).split(', ') if m else []
    r = min([REGIOES.index(x) for x in regioes if x in REGIOES] or [len(REGIOES) + ('Japan' in regioes) + 2 * (not regioes)])
    fora = bool(re.search(r'\((Beta|Proto|Demo|Sample|Kiosk|Program|Test|Aftermarket|Pirate|Hack|Possible)|T-En', marca))
    # As de coletâneas e relançamentos têm outra arte, e vêm depois.
    outra = any(not COMUM.match(x) for x in re.findall(r'\([^)]*\)', marca)[1:]) or '[' in marca
    return (fora, outra, r, len(marca), marca)


def lixo(marca):
    """Cópias mexidas ou estragadas, com nomes de outros catálogos: nenhum título fica só com elas."""
    return bool(re.search(r'\[(?!(GBC|SGB|C|S|rumble|Rumble)\])|\((19|20)[\dx]{2}(-\d\d){0,2}\)\(', marca))


def capas(d):
    """Nome da capa → qual imagem é, e quais nomes são só um atalho para outro. Muitas são a mesma, com outro nome."""
    imagem, liga = {}, {}
    for l in git(d, 'ls-tree', '-r', '-z', 'HEAD', 'Named_Boxarts').decode().split('\0'):
        if not l.endswith('.png'):
            continue
        como, nome = l.split('\t', 1)
        modo, _, soma = como.split(' ')
        nome = nome.split('/', 1)[1][:-4]
        (liga if modo == '120000' else imagem)[nome] = soma
    for nome, soma in liga.items():
        quem = nome
        for _ in range(6):
            alvo = git(d, 'cat-file', 'blob', liga[quem]).decode().strip()
            quem = os.path.basename(alvo)[:-4]
            if quem in imagem:
                imagem[nome] = imagem[quem]
                break
            if quem not in liga:
                break
    return imagem, liga


def catalogo(base, sistema):
    """Nome no catálogo → o número de cada arquivo que é ele."""
    for tipo in ('no-intro', 'homebrew', 'lost-level-archive', 'hacks', 'libretro-dats'):
        try:
            t = git(base, 'show', f'HEAD:metadat/{tipo}/{sistema}.dat').decode('utf-8', 'replace')
        except subprocess.CalledProcessError:
            continue
        for g in t.split('\ngame (')[1:]:
            m = re.search(r'\n\t(?:name|comment) "(.*)"', g)
            if not m:
                continue
            for x in re.findall(r' crc ([0-9A-Fa-f]{8})', g):
                yield m.group(1), int(x, 16)


def monta(copias, base, saida, quem):
    sistema = SISTEMAS[quem]
    imagem, atalho = capas(os.path.join(copias, sistema.replace(' ', '_')))
    # Um título, as imagens dele, e de cada imagem o melhor nome.
    titulos = collections.defaultdict(dict)
    for nome, soma in imagem.items():
        t, marca = parte(nome)
        if lixo(marca) or '[' in t:
            continue
        melhor = titulos[t].get(soma)
        if melhor is None or (nome in atalho, peso(marca)) < (f'{t} {melhor}' in atalho, peso(melhor)):
            titulos[t][soma] = marca
    linhas = {}
    for t, d in titulos.items():
        marcas = sorted(d.values(), key=peso)
        bons = [m for m in marcas if not peso(m)[0]] or marcas[:1]
        linhas[t] = bons[:12]
    ordem = sorted(linhas)
    onde = {t: i for i, t in enumerate(ordem)}
    por_chave = {}
    for t in ordem:
        por_chave.setdefault(chave(t), t)
    limpo = lambda n: re.sub(r'[&*/:`<>?\\|"]', '_', n)
    codigos, sem = {}, 0
    for nome, numero in catalogo(base, sistema):
        nome = limpo(nome)
        t, marca = parte(nome)
        if lixo(marca):
            continue
        if t not in linhas:
            t = por_chave.get(chave(t))
            if t is None:
                sem += 1
                continue
        ms = linhas[t]
        certa = titulos[t].get(imagem.get(nome)) if nome in imagem else None
        if certa not in ms:
            # A imagem dela não ficou, ou não há: a da mesma região, ou a mais conhecida.
            regiao = re.match(r'\(([^)]*)\)', marca)
            regiao = regiao.group(1).split(', ') if regiao else []
            certa = next((m for r in regiao for m in ms if re.match(r'\(([^)]*, )?' + re.escape(r) + r'(, [^)]*)?\)', m)), ms[0])
        codigos.setdefault(numero, (onde[t], ms.index(certa)))
    guarda(saida, quem, ordem, linhas, codigos)
    print(f'  {len(imagem)} nomes, {sem} arquivos sem capa')


def guarda(saida, quem, ordem, linhas, codigos):
    os.makedirs(saida, exist_ok=True)
    with open(f'{saida}/{quem}.txt', 'w', encoding='utf-8') as f:
        for t in ordem:
            f.write('\t'.join([t, *linhas[t]]) + '\n')
    with open(f'{saida}/{quem}.bin', 'wb') as f:
        for n, (l, m) in sorted(codigos.items()):
            f.write(struct.pack('>IHB', n, l, m))
    print(f'{quem}: {len(ordem)} títulos com {sum(map(len, linhas.values()))} capas; {len(codigos)} arquivos conhecidos; {os.path.getsize(f"{saida}/{quem}.txt") >> 10} + {os.path.getsize(f"{saida}/{quem}.bin") >> 10} KB')


def fliperama(copia, placas, saida):
    """Os folhetos dos fliperamas: só os dos títulos que o motor conhece."""
    imagem, atalho = capas(copia)
    titulos, nomes = collections.defaultdict(dict), collections.defaultdict(dict)
    for nome, soma in imagem.items():
        t, marca = parte(nome)
        nomes[t][marca] = soma
        melhor = titulos[t].get(soma)
        if melhor is None or (nome in atalho, len(marca), marca) < (f'{t} {melhor}'.strip() in atalho, len(melhor), melhor):
            titulos[t][soma] = marca
    por_chave = {}
    for t in sorted(titulos, key=lambda t: (len(t), t)):
        por_chave.setdefault(chave(t), t)
    limpo = lambda n: re.sub(r'[&*/:`<>?\\|"]', '_', n)
    placa, usa = {}, {}
    for l in open(placas, encoding='utf-8'):
        nome, de, ano, como, titulo = l.rstrip('\n').split('\t')
        if 'b' in como:
            continue
        placa[nome] = titulo
        base, marca = parte(limpo(titulo))
        # O nome todo; o que vem antes do segundo nome, que é o de outro país; e o que vem antes do subtítulo.
        for x in [base, *re.split(r' _ ', titulo.replace(' / ', ' _ '))[:2], base.split(' - ')[0] if len(base.split(' - ')[0]) > 6 else base]:
            x = parte(limpo(x))[0].strip()
            t = x if x in titulos else por_chave.get(chave(x)) if len(chave(x)) > 2 else None
            if t:
                usa[nome] = (t, marca)
                break
    ordem = sorted({t for t, _ in usa.values()})
    onde = {t: i for i, t in enumerate(ordem)}
    linhas = {t: sorted(titulos[t].values(), key=lambda m: (bool(re.search(r'bootleg|hack|prototype', m)), 'Japan' in m, len(m), m))[:12] for t in ordem}
    codigos = {}
    for nome, (t, marca) in usa.items():
        soma = nomes[t].get(marca)
        certa = titulos[t].get(soma) if soma else None
        codigos[zlib.crc32(nome.encode())] = (onde[t], linhas[t].index(certa) if certa in linhas[t] else 0)
    guarda(saida, 'mame', ordem, linhas, codigos)
    print(f'  {len(placa)} placas, {len(placa) - len(usa)} sem folheto')
    return placa, usa


if __name__ == '__main__':
    for q in SISTEMAS:
        if os.path.isdir(os.path.join(sys.argv[1], SISTEMAS[q].replace(' ', '_'))):
            monta(sys.argv[1], os.path.join(sys.argv[1], 'libretro-database'), sys.argv[2], q)
    fliperama(os.path.join(sys.argv[1], 'MAME'), os.path.join(os.path.dirname(__file__), '../assets/capas/placas.txt'), sys.argv[2])
