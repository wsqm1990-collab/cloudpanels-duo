"""As letras dos livros: só o que as línguas do ocidente usam, sem o que o Android 4.4 não lê, e com um nome próprio.
faz.py <pasta com literata, EBGaramond12, BitterPro, atkinson-hyperlegible e opendyslexic> <saída>. Pede fontTools."""
import os, sys
from fontTools.ttLib import TTFont
from fontTools import subset
from fontTools.varLib import instancer
F, OUT = (os.path.join(x, '') for x in sys.argv[1:3])
U = []
for a, b in ((0x20, 0x7e), (0xa0, 0x17f), (0x18f, 0x18f), (0x192, 0x192), (0x1a0, 0x1a1), (0x1af, 0x1b0), (0x1c4, 0x1cc), (0x1e6, 0x1e7), (0x1ea, 0x1eb), (0x1f4, 0x1f5), (0x1fa, 0x21b), (0x237, 0x237), (0x259, 0x259),
             (0x2bb, 0x2bd), (0x2c6, 0x2c7), (0x2c9, 0x2c9), (0x2d8, 0x2dd), (0x300, 0x304), (0x306, 0x308), (0x30a, 0x30c), (0x327, 0x328), (0x1e80, 0x1e85), (0x1e9e, 0x1e9e), (0x1ea0, 0x1ef9),
             (0x2002, 0x200b), (0x2010, 0x2015), (0x2018, 0x2022), (0x2026, 0x2026), (0x202f, 0x202f), (0x2030, 0x2030), (0x2032, 0x2033), (0x2039, 0x203a), (0x2042, 0x2044), (0x2070, 0x2070), (0x2074, 0x208e), (0x20ac, 0x20ac),
             (0x2116, 0x2117), (0x2122, 0x2122), (0x2126, 0x2126), (0x212e, 0x212e), (0x2153, 0x2154), (0x215b, 0x215e), (0x2190, 0x2193), (0x2202, 0x2202), (0x2206, 0x2206), (0x220f, 0x220f), (0x2211, 0x2212), (0x2215, 0x2215), (0x2219, 0x221a), (0x221e, 0x221e), (0x222b, 0x222b), (0x2248, 0x2248), (0x2260, 0x2260), (0x2264, 0x2265), (0x25ca, 0x25ca), (0xfb00, 0xfb06)):
    U += range(a, b + 1)
FACES = {
    'literata': ('CLOUDE Literata', [F + 'literata/fonts/ttf/Literata-%s.ttf' % s for s in ('Regular', 'Bold', 'Italic', 'BoldItalic')]),
    'garamond': ('CLOUDE Garamond', [F + 'EBGaramond12/fonts/ttf/EBGaramond-%s.ttf' % s for s in ('Regular', 'SemiBold', 'Italic', 'SemiBoldItalic')]),
    'bitter': ('CLOUDE Tijolo', [('Bitter', 400), ('Bitter', 700), ('Bitter-Italic', 400), ('Bitter-Italic', 700)]),
    'atkinson': ('CLOUDE Atkinson', [F + 'atkinson-hyperlegible/fonts/ttf/AtkinsonHyperlegible-%s.ttf' % s for s in ('Regular', 'Bold', 'Italic', 'BoldItalic')]),
    'dislexia': ('CLOUDE Leve', [F + 'opendyslexic/compiled/OpenDyslexic-%s.otf' % s for s in ('Regular', 'Bold', 'Italic', 'BoldItalic')]),
}
STYLES = ('Regular', 'Bold', 'Italic', 'Bold Italic')
total = 0
for key, (family, files) in FACES.items():
    for i, f in enumerate(files):
        if isinstance(f, tuple):
            t = TTFont(F + 'BitterPro/fonts/variable/%s[wght].ttf' % f[0])
            t = instancer.instantiateVariableFont(t, {'wght': f[1]})
        else:
            t = TTFont(f)
        o = subset.Options()
        o.layout_features = ['kern', 'liga', 'ccmp', 'locl', 'mark', 'mkmk']
        o.hinting = False
        o.name_IDs = ['*']
        o.notdef_outline = True
        o.glyph_names = False
        o.legacy_kern = True
        o.drop_tables += ['DSIG', 'STAT', 'avar', 'fvar', 'gvar', 'HVAR', 'MVAR', 'meta', 'SVG ', 'COLR', 'CPAL', 'LTSH']
        s = subset.Subsetter(o)
        s.populate(unicodes=U)
        s.subset(t)
        n = t['name']
        own = [r for r in n.names if r.nameID in (0, 13, 14)]
        n.names = own
        st = STYLES[i]
        ps = family.replace(' ', '') + '-' + st.replace(' ', '')
        for pid, eid, lid in ((3, 1, 0x409), (1, 0, 0)):
            for nid, v in ((1, family), (2, st), (3, ps + ';CLOUDE OS'), (4, family + ' ' + st), (5, 'Version 1.0'), (6, ps)):
                n.setName(v, nid, pid, eid, lid)
        if 'CFF ' in t:
            c = t['CFF '].cff
            c.fontNames = [ps]
            c.topDictIndex[0].FamilyName = family
            c.topDictIndex[0].FullName = family + ' ' + st
        ext = 'otf' if 'CFF ' in t else 'ttf'
        out = OUT + '%s-%d.%s' % (key, i, ext)
        t.save(out)
        z = os.path.getsize(out)
        total += z
        r = TTFont(out)
        os2 = r['OS/2']
        up = r['head'].unitsPerEm
        hh = r['hhea']
        print(key, i, ext, z, 'glifos', len(r.getGlyphOrder()), 'x', round(getattr(os2, 'sxHeight', 0) / up, 3), 'maiúscula', round(getattr(os2, 'sCapHeight', 0) / up, 3), 'sobe', round(hh.ascent / up, 3), 'desce', round(hh.descent / up, 3), 'GPOS' in r, 'kern' in r)
print('total', total)
