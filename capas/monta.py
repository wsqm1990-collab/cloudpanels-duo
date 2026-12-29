#!/usr/bin/env python3
"""A lista das capas verdadeiras dos jogos: que nomes há na coleção pública do libretro, e qual é a de cada arquivo conhecido.
O app leva só esta lista. As imagens ficam lá, e cada tablet busca as dos jogos que tem.

Uso: monta.py <pasta com as cópias> <saída>. As cópias, só com os nomes, sem as imagens:
  git clone --filter=blob:limit=400 --no-checkout --depth 1 https://github.com/libretro-thumbnails/<videogame>
  git clone --filter=blob:none --no-checkout --depth 1 https://github.com/libretro/libretro-database
Para cada videogame saem dois arquivos: <id>.txt, com um título por linha e, depois dele, separadas por tabulações, as capas que
ele tem (região, versão), a mais comum primeiro; e <id>.bin, em ordem: o número do arquivo (CRC-32, ou o código do disco), a
linha e qual das capas dela.

A libretro-database é CC BY-SA 4.0 (creativecommons.org/licenses/by-sa/4.0), e a lista que sai daqui também."""
import collections, os, re, struct, subprocess, sys, unicodedata

SISTEMAS = {
    'nes': 'Nintendo - Nintendo Entertainment System', 'snes': 'Nintendo - Super Nintendo Entertainment System',
    'md': 'Sega - Mega Drive - Genesis', 'sms': 'Sega - Master System - Mark III', 'sg': 'Sega - SG-1000', 'gg': 'Sega - Game Gear',
    'gb': 'Nintendo - Game Boy', 'gbc': 'Nintendo - Game Boy Color', 'gba': 'Nintendo - Game Boy Advance', 'atari': 'Atari - 2600',
    'ps1': 'Sony - PlayStation',
}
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


def catalogo(base, sistema, disco):
    """Nome no catálogo → o número de cada arquivo que é ele."""
    for tipo in ('redump',) if disco else ('no-intro', 'homebrew', 'lost-level-archive', 'hacks', 'libretro-dats'):
        try:
            t = git(base, 'show', f'HEAD:metadat/{tipo}/{sistema}.dat').decode('utf-8', 'replace')
        except subprocess.CalledProcessError:
            continue
        for g in t.split('\ngame (')[1:]:
            m = re.search(r'\n\t(?:name|comment) "(.*)"', g)
            if not m:
                continue
            if disco:
                for s in re.findall(r'serial "([^"]+)"', g):
                    for x in re.findall(r'([A-Z]{4})-?(\d{5})', s):
                        yield m.group(1), codigo(*x)
            else:
                for x in re.findall(r' crc ([0-9A-Fa-f]{8})', g):
                    yield m.group(1), int(x, 16)


def codigo(letras, numero):
    """O código de um disco num número só: as quatro letras, em base 26, e os cinco algarismos não cabem em 32 bits; as contas são feitas com sobra, como em Covers.serial."""
    n = 0
    for c in letras:
        n = n * 26 + ord(c) - 65
    return (n * 100003 + int(numero)) & 0xffffffff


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
    for nome, numero in catalogo(base, sistema, quem == 'ps1'):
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
    os.makedirs(saida, exist_ok=True)
    with open(f'{saida}/{quem}.txt', 'w', encoding='utf-8') as f:
        for t in ordem:
            f.write('\t'.join([t, *linhas[t]]) + '\n')
    with open(f'{saida}/{quem}.bin', 'wb') as f:
        for n, (l, m) in sorted(codigos.items()):
            f.write(struct.pack('>IHB', n, l, m))
    print(f'{quem}: {len(imagem)} nomes, {len(ordem)} títulos com {sum(map(len, linhas.values()))} capas; {len(codigos)} arquivos conhecidos, {sem} sem capa; {os.path.getsize(f"{saida}/{quem}.txt") >> 10} + {os.path.getsize(f"{saida}/{quem}.bin") >> 10} KB')


if __name__ == '__main__':
    for q in SISTEMAS:
        monta(sys.argv[1], os.path.join(sys.argv[1], 'libretro-database'), sys.argv[2], q)
