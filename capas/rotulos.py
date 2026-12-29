"""Os rótulos de três jogos livres que não têm tela de abertura: o nome e os desenhos do próprio jogo.
   python3 -I capas/rotulos.py capas/telas assets/jogos/capas"""
import os, random, sys
from PIL import Image, ImageDraw, ImageFont, ImageChops
de, para = sys.argv[1], sys.argv[2]
FONTE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../assets/impacto.ttf')


def tela(n):
    return Image.open(f'{de}/{n}.png').convert('RGB')


def recorte(i, caixa, fundo):
    """Um desenho sem o fundo dele."""
    c = i.crop(caixa).convert('RGBA')
    p = c.load()
    for y in range(c.height):
        for x in range(c.width):
            if p[x, y][:3] in fundo:
                p[x, y] = (0, 0, 0, 0)
    return c


def vezes(i, n):
    return i.resize((i.width * n, i.height * n), Image.NEAREST)


def nome(texto, tam, cima, baixo, borda, grossa=1, sombra=None):
    """O nome em quadradinhos, com duas cores e um contorno."""
    f = ImageFont.truetype(FONTE, tam)
    y0, y1 = f.getbbox(texto)[1::2]
    # Uma letra por vez, com o mesmo espaço entre todas.
    m, x = Image.new('L', (400, y1 - y0 + 2 * grossa + 2)), grossa
    for c in texto:
        a, _, b, _ = f.getbbox(c)
        l = Image.new('1', (b - a + 4, m.height))
        d = ImageDraw.Draw(l)
        d.fontmode = '1'
        d.text((2 - a, grossa - y0), c, 1, font=f)
        l = l.convert('L')
        a, _, b, _ = l.getbbox()
        l = l.crop((a, 0, b, l.height))
        m.paste(l, (x, 0))
        x += l.width + 2
    w, h = x - 2 + grossa + 2, m.height
    m = m.crop((0, 0, w, h))
    fora = m
    for dx in range(-grossa, grossa + 1):
        for dy in range(-grossa, grossa + 1):
            fora = ImageChops.lighter(fora, ImageChops.offset(m, dx, dy))
    o = Image.new('RGBA', (w, h))
    if sombra:
        s = ImageChops.offset(fora, 1, 2)
        o.paste(sombra + (255,), (0, 0), s)
    o.paste(borda + (255,), (0, 0), fora)
    cor = Image.new('RGB', (w, h), baixo)
    cor.paste(cima, (0, 0, w, h // 2))
    o.paste(cor, (0, 0), m)
    return o


def poe(o, i, x, y):
    o.paste(i, (round(x), round(y)), i if i.mode == 'RGBA' else None)


def salva(o, n, vez=3):
    vezes(o, vez).quantize(64).save(f'{para}/{n}.png', optimize=True)
    print(n, o.size)


# ---- Ralph 4: o quadro de pirâmides, o mago e o cálice.
t = tela('ralph-4.nes')
azul = (92, 148, 252)
azul = t.getpixel((60, 80))
bloco = t.crop((21, 17, 37, 33))
marrom = max(bloco.getcolors(999), key=lambda c: -sum(c[1]))[1]
for x in range(16):
    for y in range(16):
        if bloco.getpixel((x, y)) == azul or not sum(bloco.getpixel((x, y))):
            bloco.putpixel((x, y), marrom)
mago = recorte(t, (36, 80, 53, 96), {azul})
calice = recorte(t, (39, 36, 48, 47), {azul})
porta = t.crop((84, 48, 100, 64))
W, H = 96, 102
o = Image.new('RGB', (W, H), azul)
for x in range(0, W, 16):
    poe(o, bloco, x, H - 16)
for y in range(H - 32, -16, -16):
    poe(o, bloco, 0 if y > 34 else -99, y)
    poe(o, bloco, W - 16 if y > 34 else -99, y)
poe(o, bloco, 16, H - 32)
poe(o, porta, W - 32, H - 32)
poe(o, vezes(mago, 2), 31, H - 16 - 32)
poe(o, vezes(calice, 1), W - 29, H - 46)
n = nome('RALPH', 28, (255, 255, 255), (184, 226, 255), (32, 0, 140), 2, (0, 0, 0))
poe(o, n, (W - n.width) / 2, 3)
n = nome('4', 34, (255, 236, 120), (255, 164, 60), (32, 0, 140), 2, (0, 0, 0))
poe(o, n, W - n.width - 5, 21)
salva(o, 'ralph-4.nes')

# ---- Horizontal Shooter: a nave, os tiros e os anéis.
t = tela('horizontal-shooter.sfc')
fundo = t.getpixel((60, 5))
nave = recorte(t, (4, 42, 17, 58), {fundo})
anel = recorte(t, (96, 32, 112, 67), {fundo})
tiro = recorte(t, (55, 42, 62, 46), {fundo})
bico = recorte(t, (122, 2, 132, 11), {fundo})
W, H = 128, 97
o = Image.new('RGB', (W, H), fundo)
ceu = t.crop((20, 0, 95, 98)).resize((128, 167), Image.NEAREST)
z = random.Random(7)
for i in range(70):
    x, y, c = z.randrange(W), z.randrange(H), z.choice([(70, 44, 74), (96, 70, 100), (130, 104, 134), (52, 30, 56)])
    o.putpixel((x, y), c)
    if i % 9 == 0:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            o.putpixel((max(0, min(W - 1, x + dx)), max(0, min(H - 1, y + dy))), (70, 44, 74))
poe(o, vezes(nave, 2), 8, 57)
for i, (x, y) in enumerate(((44, 61), (62, 61), (44, 79), (62, 79))):
    poe(o, tiro, x, y)
poe(o, anel, 92, 55)
a = nome('HORIZONTAL', 21, (255, 255, 255), (255, 190, 160), (150, 16, 24), 1, (0, 0, 0))
b = nome('SHOOTER', 28, (255, 236, 130), (255, 128, 40), (150, 16, 24), 1, (0, 0, 0))
poe(o, a, (W - a.width) / 2, 4)
poe(o, b, (W - b.width) / 2, 4 + a.height - 2)
salva(o, 'horizontal-shooter.sfc')

# ---- Data Storm: as letras do próprio jogo, as linhas, a nave e os inimigos.
t = tela('data-storm.sms')
preto = (0, 0, 0)
W, H = 104, 81
o = Image.new('RGB', (W, H), preto)
linha = t.crop((40, 57, 144, 63))
letras = recorte(t, (88, 95, 169, 105), {preto})
nave = recorte(t, (119, 135, 137, 153), {preto})
bala = recorte(t, (233, 67, 251, 77), {preto})
torre = recorte(t, (217, 15, 235, 33), {preto})
for y in (4, 28, 52, 74):
    poe(o, t.crop((76, 57 if y < 60 else 57, 180, 63)), 0, y)
poe(o, letras, (W - letras.width) / 2, 36)
poe(o, nave, 42, 57)
poe(o, bala, 78, 14)
poe(o, bala, 82, 61)
poe(o, torre, 8, 10)
salva(o, 'data-storm.sms', 4)
