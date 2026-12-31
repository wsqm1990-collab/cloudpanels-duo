"""Onde cada palavra pode ser dividida: das listas do hyph-utf8 para assets/livros, um pedaço por linha, na ordem das letras.
silabas.py <pasta do tex-hyphen> <saída>"""
import os, re, sys
A = os.path.join(sys.argv[1], 'hyph-utf8/tex/generic/hyph-utf8/patterns/txt')
for sai, entra in (('pt', 'pt'), ('en', 'en-us'), ('es', 'es'), ('fr', 'fr'), ('it', 'it'), ('de', 'de-1996')):
    def le(que):
        f = os.path.join(A, f'hyph-{entra}.{que}.txt')
        return [x.strip() for x in open(f, encoding='utf-8') if x.strip()] if os.path.exists(f) else []
    pedacos = sorted(set(le('pat')), key=lambda s: re.sub(r'\d', '', s))
    open(os.path.join(sys.argv[2], f'silabas-{sai}.txt'), 'w', encoding='utf-8').write('\n'.join(pedacos + ['=' + x for x in le('hyp')]) + '\n')
    print(sai, len(pedacos))
