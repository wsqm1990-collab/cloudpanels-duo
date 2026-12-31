#!/usr/bin/env python3
"""Um livro curto em inglês, escrito para o ensaio: o Android simulado só tem voz nesse idioma, e é com ele que se ouve um livro.
ingles.py pasta"""
import os, sys, zipfile

CAPS = [
    ('Chapter I', 'The Lamp', [
        'The lamp had gone out at a quarter past nine, and nobody in Harrow Point had noticed except Marta Quill. She was mending a net by the window, as she did every night, and she put it down without a word.',
        '“Mr. Hale!” she called up the stairs. “The light is gone.”',
        'There was no answer. Mr. Hale had kept that lamp for thirty-one years, and in all that time he had never let it die before the morning. Marta took the lantern from its hook, tied her scarf, and went out into the wind.',
        'The path to the tower was steep and slippery. Below it the sea was black, and it made a sound like someone turning the pages of an enormous book. She counted the steps, because counting kept her from being afraid: one hundred and twelve, one hundred and thirteen, one hundred and fourteen.',
        'The door was open. That was wrong, too. Mr. Hale was a careful man; he locked the door, tried the handle, and then locked it again.',
    ]),
    ('Chapter II', 'What the Old Man Kept', [
        'Inside, the air smelled of oil and salt. Marta held the lantern high and saw the old man sitting on the last step, quite well, with a small brass box on his knees.',
        '“I let it go out,” he said. “I wanted to see who would come.”',
        '“You wanted to see?” Marta was so angry that her voice shook. “There are three boats out tonight, Mr. Hale. My brother is on one of them.”',
        'He looked at her for a long moment, and then he gave her the box. It was heavier than it seemed. “Then light it yourself,” he said. “It is your lamp now. I am seventy-nine years old, and I have been waiting for somebody who would climb that path in the dark.”',
    ]),
    ('Chapter III', 'Morning', [
        'The three boats came home before the sun did. Her brother, Daniel Quill, said that they had lost the light for no more than twenty minutes, and that twenty minutes is a very long time at sea.',
        'Marta did not tell him about the box. She had opened it at dawn, when the lamp no longer needed her. There was nothing in it but a match, a single one, and a note in a careful hand.',
        '“For the night when you are tired,” it said. She read it twice, folded it, and put it back where it belonged.',
    ]),
]

pasta = sys.argv[1]
os.makedirs(pasta, exist_ok=True)
doc = lambda corpo: f'<?xml version="1.0" encoding="utf-8"?><html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><head><title></title></head><body>{corpo}</body></html>'
with zipfile.ZipFile(f'{pasta}/The Lamp at Harrow Point.epub', 'w', zipfile.ZIP_DEFLATED) as z:
    z.writestr(zipfile.ZipInfo('mimetype'), 'application/epub+zip')
    z.writestr('META-INF/container.xml', '<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="livro.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
    for i, (c, n, ps) in enumerate(CAPS, 1):
        z.writestr(f'c{i}.xhtml', doc(f'<h2>{c}<br/>{n}</h2>' + ''.join(f'<p>{p}</p>' for p in ps)))
    z.writestr('nav.xhtml', doc('<nav epub:type="toc"><ol>' + ''.join(f'<li><a href="c{i}.xhtml">{c}. {n}</a></li>' for i, (c, n, _) in enumerate(CAPS, 1)) + '</ol></nav>'))
    z.writestr('livro.opf', '<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">ensaio-lampada</dc:identifier><dc:title>The Lamp at Harrow Point</dc:title><dc:creator>Autora do Ensaio</dc:creator><dc:language>en</dc:language></metadata><manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>'
               + ''.join(f'<item id="c{i}" href="c{i}.xhtml" media-type="application/xhtml+xml"/>' for i in range(1, 4)) + '</manifest><spine>' + ''.join(f'<itemref idref="c{i}"/>' for i in range(1, 4)) + '</spine></package>')
print('feito')
