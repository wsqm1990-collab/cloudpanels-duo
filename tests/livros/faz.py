#!/usr/bin/env python3
"""Os livros do ensaio, de cada tipo que o app abre, feitos aqui: o texto é de Machado de Assis, em domínio público, e o resto (capas,
figuras, notas, tabela) foi inventado. faz.py texto.txt pasta — o texto é o de Dom Casmurro, em latin-1."""
import io, os, re, struct, sys, textwrap, zipfile
from PIL import Image, ImageDraw, ImageFont

TEXTO, SAIDA = sys.argv[1], sys.argv[2]
os.makedirs(SAIDA, exist_ok=True)
t = open(TEXTO, 'rb').read().decode('cp1252').replace('\r\n', '\n')
t = t[t.index('CAPÍTULO PRIMEIRO'):t.index('CAPÍTULO XVI\n')]
paras = [re.sub(r'\s*\n\s*', ' ', p.strip()) for p in re.split(r'\n\s*\n', t) if p.strip()]
caps, k = [], 0
while k < len(paras):
    if re.match(r'CAPÍTULO', paras[k]):
        caps.append((paras[k], paras[k + 1], []))
        k += 2
    else:
        caps[-1][2].append(paras[k])
        k += 1
esc = lambda s: s.replace('&', '&amp;').replace('<', '&lt;')


def letra(n, forte=True):
    for f in ('DejaVuSerif-Bold.ttf' if forte else 'DejaVuSerif.ttf', 'LiberationSerif-Bold.ttf', 'DejaVuSans.ttf'):
        try:
            return ImageFont.truetype(f, n)
        except OSError:
            pass
    return ImageFont.load_default()


def capa(titulo, autor, fundo, sinal):
    im = Image.new('RGB', (600, 900), fundo)
    d = ImageDraw.Draw(im)
    d.rectangle((36, 36, 563, 863), outline=(250, 236, 205), width=4)
    d.ellipse((190, 430, 410, 650), fill=(250, 236, 205))
    d.polygon(sinal, fill=fundo)
    for i, l in enumerate(textwrap.wrap(titulo, 12)):
        d.text((300, 130 + i * 86), l, font=letra(66), fill=(250, 236, 205), anchor='mm')
    d.text((300, 770), autor, font=letra(34, False), fill=(250, 236, 205), anchor='mm')
    b = io.BytesIO()
    im.save(b, 'JPEG', quality=82)
    return b.getvalue()


def mapa():
    im = Image.new('RGB', (900, 600), (238, 230, 208))
    d = ImageDraw.Draw(im)
    for i in range(9):
        d.line((0, 60 * i + 30, 900, 60 * i + (90 if i % 2 else 10)), fill=(214, 200, 168), width=5)
    d.polygon([(120, 420), (260, 150), (520, 120), (760, 300), (640, 500), (300, 520)], fill=(143, 176, 138), outline=(70, 96, 70))
    for x, y, n in ((300, 260, 'Mata-cavalos'), (560, 260, 'Engenho Novo'), (470, 430, 'Glória')):
        d.ellipse((x - 9, y - 9, x + 9, y + 9), fill=(170, 52, 40))
        d.text((x + 16, y - 14), n, font=letra(26, False), fill=(40, 34, 26))
    b = io.BytesIO()
    im.save(b, 'PNG', optimize=True)
    return b.getvalue()


OLHO = [(230, 540), (300, 495), (370, 540), (300, 585)]
CSS = 'body{font-family:serif}h1{text-align:center;font-size:1.5em;margin:1.4em 0 .2em}h2{text-align:center;font-size:1.05em;font-weight:normal;letter-spacing:.08em;margin:0 0 1.6em}' \
      'p{margin:0;text-indent:1.4em;text-align:justify}h2+p{text-indent:0}h2+p::first-letter{font-size:3em;float:left}.verso{margin:1em 0 1em 3em}.verso p{text-indent:0;text-align:left;font-style:italic}' \
      '.nota{font-size:.85em}img{max-width:100%}td,th{padding:.2em .6em;text-align:left}'


def epub(nome, titulo, autor, serie=None, numero=0, preso=False):
    pag = lambda corpo, t='': f'<?xml version="1.0" encoding="utf-8"?>\n<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><head><title>{esc(t)}</title><link rel="stylesheet" href="../estilo.css" type="text/css"/></head><body>{corpo}</body></html>'
    itens, linhas = [], []
    with zipfile.ZipFile(f'{SAIDA}/{nome}', 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr(zipfile.ZipInfo('mimetype'), 'application/epub+zip')
        z.writestr('META-INF/container.xml', '<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/livro.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
        if preso:
            z.writestr('META-INF/encryption.xml', '<encryption xmlns="urn:oasis:names:tc:opendocument:xmlns:container" xmlns:enc="http://www.w3.org/2001/04/xmlenc#"><enc:EncryptedData><enc:EncryptionMethod Algorithm="http://www.w3.org/2001/04/xmlenc#aes128-cbc"/><enc:CipherData><enc:CipherReference URI="OEBPS/texto/c1.xhtml"/></enc:CipherData></enc:EncryptedData></encryption>')
        z.writestr('OEBPS/estilo.css', CSS)
        z.writestr('OEBPS/img/capa.jpg', capa(titulo, autor, (58, 36, 72) if numero != 2 else (28, 70, 78), OLHO))
        z.writestr('OEBPS/img/mapa.png', mapa())
        for i, (c, n, ps) in enumerate(caps, 1):
            corpo = f'<h1 id="c{i}">{esc(c)}</h1><h2>{esc(n)}</h2>'
            for j, p in enumerate(ps):
                p = esc(p)
                if i == 2 and j == 1:
                    p += ' <a epub:type="noteref" href="notas.xhtml#n1"><sup>1</sup></a>'
                if i == 2 and j == 2:
                    corpo += '<div class="figura"><img src="../img/mapa.png" alt="Um mapa inventado"/></div>'
                if i == 1 and j == 0:
                    p = p.replace('no trem da Central', '<i>no trem da Central</i>', 1).replace('conheço', '<b>conheço</b>', 1)
                corpo += f'<p>{p}</p>'
            if i == 3:
                corpo += '<div class="verso"><p>Aí vindes outra vez,</p><p>inquietas sombras?...</p></div><table><tr><th>Quem</th><th>Idade</th><th>Onde mora</th></tr><tr><td>Bentinho</td><td>quinze anos</td><td>Mata-cavalos</td></tr><tr><td>Capitu</td><td>quatorze anos</td><td>ao pé, na casa do Pádua</td></tr></table>'
            z.writestr(f'OEBPS/texto/c{i}.xhtml', pag(corpo, c))
            itens.append(f'c{i}')
            linhas.append((c, n, f'texto/c{i}.xhtml#c{i}'))
        z.writestr('OEBPS/texto/notas.xhtml', pag('<h1>Notas</h1><p class="nota" id="n1">1. Esta nota foi inventada para o ensaio: ela aparece por cima da página, sem tirar ninguém do lugar.</p><p class="nota" id="n2">2. Esta é outra nota.</p>'))
        z.writestr('OEBPS/nav.xhtml', pag('<nav epub:type="toc"><ol>' + ''.join(f'<li><a href="{u}">{esc(c)} · {esc(n)}</a></li>' for c, n, u in linhas) + '<li><a href="texto/notas.xhtml">Notas</a></li></ol></nav>').replace('../estilo', 'estilo'))
        meta = f'<meta name="calibre:series" content="{serie}"/><meta name="calibre:series_index" content="{numero}"/>' if serie else ''
        z.writestr('OEBPS/livro.opf', f'<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">ensaio-{nome}</dc:identifier><dc:title>{esc(titulo)}</dc:title><dc:creator>{esc(autor)}</dc:creator><dc:language>pt-BR</dc:language><dc:description>Um livro do ensaio, com quinze capítulos de um romance em domínio público.</dc:description><meta name="cover" content="capa"/>{meta}</metadata><manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/><item id="css" href="estilo.css" media-type="text/css"/><item id="capa" href="img/capa.jpg" media-type="image/jpeg" properties="cover-image"/><item id="mapa" href="img/mapa.png" media-type="image/png"/>'
                   + ''.join(f'<item id="{i}" href="texto/{i}.xhtml" media-type="application/xhtml+xml"/>' for i in itens) + '<item id="notas" href="texto/notas.xhtml" media-type="application/xhtml+xml"/></manifest><spine>' + ''.join(f'<itemref idref="{i}"/>' for i in itens) + '<itemref idref="notas"/></spine></package>')


def mobi(nome, titulo, autor):
    corpo = '<html><head><guide></guide></head><body>' + ''.join(f'<mbp:pagebreak/><h2 align="center">{esc(c)}</h2><h3 align="center">{esc(n)}</h3>' + ''.join(f'<p width="1em">{esc(p)}</p>' for p in ps) + ('<p align="center"><img recindex="00002"/></p>' if i == 1 else '') for i, (c, n, ps) in enumerate(caps[:8])) + '</body></html>'
    b = corpo.encode('utf-8')
    texto = [b[i:i + 4096] for i in range(0, len(b), 4096)]
    figuras = [capa(titulo, autor, (112, 44, 40), OLHO), mapa()]
    par = lambda k, v: struct.pack('>II', k, len(v) + 8) + v
    ex = par(100, autor.encode()) + par(503, titulo.encode()) + par(201, struct.pack('>I', 0)) + par(524, b'pt')
    exth = b'EXTH' + struct.pack('>II', len(ex) + 12, 4) + ex
    exth += b'\0' * (-len(exth) % 4)
    nm = titulo.encode('utf-8')
    h = bytearray(232)
    primeira = 1 + len(texto)
    struct.pack_into('>4sIIIII', h, 0, b'MOBI', 232, 2, 65001, 7, 6)
    for i in range(24, 64, 4):
        struct.pack_into('>I', h, i, 0xffffffff)
    struct.pack_into('>IIII', h, 64, primeira, 16 + 232 + len(exth), len(nm), 0x0416)
    struct.pack_into('>I', h, 88, 6)
    struct.pack_into('>I', h, 92, primeira)
    struct.pack_into('>I', h, 112, 0x50)
    struct.pack_into('>I', h, 152, 0xffffffff)
    struct.pack_into('>II', h, 156, 0xffffffff, 0)
    struct.pack_into('>I', h, 228, 0xffffffff)
    r0 = struct.pack('>HHIHHHH', 1, 0, len(b), len(texto), 4096, 0, 0) + bytes(h) + exth + nm + b'\0' * 4
    regs = [r0, *texto, *figuras, b'\xe9\x8e\r\n']
    o = 78 + 8 * len(regs) + 2
    cab = struct.pack('>32sHHIIIIII4s4sIIH', b'Ensaio', 0, 6, 0, 0, 0, 0, 0, 0, b'BOOK', b'MOBI', len(regs) * 2, 0, len(regs))
    ind = b''
    for i, r in enumerate(regs):
        ind += struct.pack('>II', o, i * 2)
        o += len(r)
    open(f'{SAIDA}/{nome}', 'wb').write(cab + ind + b'\0\0' + b''.join(regs))


epub('Dom Casmurro - Machado de Assis.epub', 'Dom Casmurro', 'Machado de Assis')
epub('O Farol 2.epub', 'O Farol, volume dois', 'Autora do Ensaio', 'O Farol', 2)
epub('O Farol 1.epub', 'O Farol, volume um', 'Autora do Ensaio', 'O Farol', 1)
epub('Trancado da loja.epub', 'Um livro trancado', 'Loja do Ensaio', preso=True)
mobi('Contos de Machado.mobi', 'Contos de um Agregado', 'Machado de Assis')
open(f'{SAIDA}/Quincas de Ensaio.txt', 'wb').write('\r\n\r\n'.join(c + '\r\n\r\n' + n + '\r\n\r\n' + '\r\n\r\n'.join(textwrap.fill(p, 66).replace('\n', '\r\n') for p in ps) for c, n, ps in caps[:6]).encode('cp1252', 'replace'))
print({f: os.path.getsize(f'{SAIDA}/{f}') for f in sorted(os.listdir(SAIDA))})
