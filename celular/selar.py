#!/usr/bin/env python3
"""Depois de editar CloudPanels_QR.html: refaz os selos (CSP) do estilo e do código da página."""
import base64, hashlib, pathlib, re, sys
f = pathlib.Path(__file__).with_name('CloudPanels_QR.html'); s = f.read_text(encoding='utf-8')
def selo(tag):
    achados = re.findall(rf'<{tag}>(.*?)</{tag}>', s, re.S); assert len(achados) == 1, tag
    return 'sha256-' + base64.b64encode(hashlib.sha256(achados[0].encode()).digest()).decode()
novo = s
for tag in ('style', 'script'):
    novo, n = re.subn(rf"({tag}-src ')sha256-[^']+'", lambda m: m.group(1) + selo(tag) + "'", novo); assert n == 1, tag
if '--conferir' in sys.argv: sys.exit(0 if novo == s else 'CloudPanels_QR.html foi editado sem refazer os selos: rode celular/selar.py')
f.write_text(novo, encoding='utf-8'); print('selos em dia')
