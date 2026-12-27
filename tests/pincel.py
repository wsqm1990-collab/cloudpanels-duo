#!/usr/bin/env python3
"""Pincéis de mentira, no formato dos do Procreate, para os ensaios: pincel.py saída.brushset"""
import io, plistlib, sys, zipfile
from plistlib import UID


def arquivo(nome, **mais):
    f = {'$class': UID(3), 'name': UID(2), 'bundledShapePath': UID(0), 'plotSpacing': .9, 'maxSize': .5, 'minSize': 0.0, 'paintSize': .6, 'plotJitter': 0.0,
         'plotSmoothing': .4, 'shapeCount': 1, 'shapeRoundness': 1.0, 'shapeScatter': 0.0, 'shapeInverted': False, 'grainDepth': 1.0, 'textureScale': .3, 'dynamicsGlazedFlow': 1.0, 'maxOpacity': 1.0}
    f.update(mais)
    o = ['$null', f, nome, {'$classname': 'SilicaBrush', '$classes': ['SilicaBrush', 'NSObject']}]
    return plistlib.dumps({'$version': 100000, '$archiver': 'NSKeyedArchiver', '$top': {'root': UID(1)}, '$objects': o}, fmt=plistlib.FMT_BINARY)


def png(im):
    b = io.BytesIO()
    im.save(b, 'PNG')
    return b.getvalue()


def conjunto(para):
    from PIL import Image, ImageDraw
    casa = Image.new('L', (512, 512), 0)  # Branco no preto, como eles guardam: um telhado em cima, estreito.
    ImageDraw.Draw(casa).polygon([(256, 20), (490, 490), (22, 490)], fill=255)
    listras = Image.new('L', (512, 512), 0)
    for y in range(0, 512, 64):
        ImageDraw.Draw(listras).rectangle((0, y, 511, y + 31), fill=255)
    a, b = 'B7A0C1D2-0000-4000-8000-000000000001', 'A1A0C1D2-0000-4000-8000-000000000002'
    with zipfile.ZipFile(para, 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('brushset.plist', plistlib.dumps({'name': 'Ensaio', 'brushes': [a, b]}))
        z.writestr(f'{b}/Brush.archive', arquivo('Listrado', plotSpacing=.05, maxSize=.8))
        z.writestr(f'{b}/Grain.png', png(listras))
        z.writestr(f'{a}/Brush.archive', arquivo('Triângulo ✎', paintSize=1.0))
        z.writestr(f'{a}/Shape.png', png(casa))
        z.writestr(f'{a}/QuickLook/Thumbnail.png', png(casa.resize((64, 64))))
        z.writestr('C/Brush.archive', b'bplist00 estragado de proposito, para os outros entrarem assim mesmo')


def paleta(para):
    import json
    cor = lambda h, s, b: {'hue': h, 'saturation': s, 'brightness': b, 'alpha': 1, 'colorSpace': 0}
    with zipfile.ZipFile(para, 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('Swatches.json', json.dumps([{'name': 'Pôr do sol', 'swatches': [cor(.05, .8, .95), cor(.1, .6, 1), None, cor(.72, .5, .3)]}]))


if __name__ == '__main__':
    if len(sys.argv) > 2:
        open(sys.argv[2], 'wb').write(arquivo('Triângulo ✎', dynamicsJitterHue=.25, shapeCount=3))
    conjunto(sys.argv[1]) if sys.argv[1] != '-' else None
