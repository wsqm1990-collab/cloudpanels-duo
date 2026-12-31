#!/usr/bin/env python3
"""Desenha as duas páginas de ensaio com balões que têm nomes, e com letras miúdas: letreiro.py. Tudo aqui é inventado."""
import os
from PIL import Image, ImageDraw, ImageFont

AQUI = os.path.dirname(os.path.abspath(__file__))
LETRA = f'{AQUI}/../../assets/balaoforte.ttf'
NOITE, FIO, PAPEL = (14, 22, 34), 6, (251, 248, 240)


def texto(d, cx, cy, linhas, corpo, cor=NOITE):
    f = ImageFont.truetype(LETRA, corpo)
    alto = round(corpo * 1.12)
    y = cy - alto * len(linhas) / 2
    for l in linhas:
        w = d.textlength(l, font=f)
        d.text((cx - w / 2, y), l, font=f, fill=cor)
        y += alto


def balao(d, cx, cy, linhas, corpo, rabo=None, fio=5):
    f = ImageFont.truetype(LETRA, corpo)
    w = max(d.textlength(l, font=f) for l in linhas) * .5 * 1.42 + corpo * .6
    h = len(linhas) * corpo * 1.12 * .5 * 1.42 + corpo * .8
    if rabo:
        d.polygon([(cx - corpo * .6, cy + h * .8), (cx + corpo * .5, cy + h * .8), rabo], fill='white', outline=NOITE)
    d.ellipse((cx - w, cy - h, cx + w, cy + h), fill='white', outline=NOITE, width=fio)
    if rabo:
        d.polygon([(cx - corpo * .52, cy + h * .74), (cx + corpo * .42, cy + h * .74), (rabo[0], rabo[1] - corpo * .5)], fill='white')
    texto(d, cx, cy, linhas, corpo)


def rosto(d, x, y, r, pele):
    d.ellipse((x - r, y - r * 1.1, x + r, y + r * 1.1), fill=pele, outline=NOITE, width=FIO)
    for s in (-1, 1):
        d.ellipse((x + s * r * .4 - r * .13, y - r * .2, x + s * r * .4 + r * .13, y + r * .08), fill=NOITE)
    d.arc((x - r * .4, y + r * .05, x + r * .4, y + r * .6), 20, 160, fill=NOITE, width=FIO - 1)


def quadro(d, c, cor):
    d.rectangle(c, fill=cor, outline=NOITE, width=FIO)


def nomes():
    im = Image.new('RGB', (1040, 1600), PAPEL)
    d = ImageDraw.Draw(im)
    quadro(d, (40, 40, 1000, 500), (38, 74, 112))
    d.rectangle((70, 70, 470, 150), fill=(255, 243, 200), outline=NOITE, width=5)
    texto(d, 270, 110, ['THREE NIGHTS', 'AFTER THE FIRE.'], 26)
    balao(d, 690, 230, ['ONDINA VALE IS BACK', 'IN PORT CINNABAR!'], 28, (640, 400))
    rosto(d, 600, 420, 52, (232, 178, 142))
    quadro(d, (40, 530, 500, 1000), (124, 52, 80))
    balao(d, 270, 650, ['THEN THE TIN CHOIR', 'ALREADY KNOWS.'], 25, (290, 790))
    rosto(d, 270, 870, 62, (200, 142, 106))
    quadro(d, (530, 530, 1000, 1000), (62, 108, 94))
    balao(d, 765, 650, ['SHE WILL NEED US,', 'TOMAS.'], 25, (760, 790))
    rosto(d, 770, 870, 62, (232, 178, 142))
    quadro(d, (40, 1030, 1000, 1560), (74, 56, 122))
    balao(d, 340, 1170, ['NOBODY SAYS THAT', 'NAME IN THIS HOUSE.'], 27, (330, 1310))
    rosto(d, 330, 1400, 66, (200, 142, 106))
    balao(d, 750, 1300, ['THIS TIME', 'I WILL.'], 27, (730, 1430))
    im.save(f'{AQUI}/paginas/nomes.jpg', quality=88)


def miudos():
    im = Image.new('RGB', (1400, 2150), PAPEL)
    d = ImageDraw.Draw(im)
    quadro(d, (40, 40, 1360, 700), (52, 88, 126))
    for x, y, l in ((210, 150, ['THE LIGHTHOUSE HAS', 'BEEN DARK FOR A WEEK.']), (600, 210, ['AND NOBODY WENT UP', 'TO SEE WHY?']), (1000, 150, ['THE KEEPER ASKED US', 'NOT TO.']), (1130, 420, ['THAT IS EXACTLY WHY', 'WE ARE GOING.'])):
        balao(d, x, y, l, 20, (x + 10, y + 120), 4)
    for x in (230, 610, 1010, 1130):
        rosto(d, x, 600, 44, (232, 178, 142))
    quadro(d, (40, 740, 680, 1400), (128, 70, 52))
    for x, y, l in ((210, 850, ['WATCH THE THIRD STEP.']), (470, 990, ['WHAT IS WRONG', 'WITH IT?'])):
        balao(d, x, y, l, 20, (x + 10, y + 110), 4)
    quadro(d, (720, 740, 1360, 1400), (56, 112, 98))
    for x, y, l in ((900, 850, ['IT IS NOT THERE.']), (1150, 1010, ['YOU COULD HAVE', 'SAID THAT FIRST.'])):
        balao(d, x, y, l, 20, (x + 10, y + 110), 4)
    for x in (360, 1040):
        rosto(d, x, 1250, 70, (200, 142, 106))
    quadro(d, (40, 1440, 1360, 2110), (44, 52, 92))
    d.ellipse((560, 1560, 840, 1840), fill=(246, 214, 140))
    d.rectangle((640, 1800, 760, 2107), fill=(214, 206, 190), outline=NOITE, width=FIO)
    im.save(f'{AQUI}/paginas/miudos.jpg', quality=88)


nomes()
miudos()
