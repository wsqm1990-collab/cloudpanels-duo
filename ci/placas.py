#!/usr/bin/env python3
"""A lista das placas de fliperama que o motor conhece, tirada do que ele mesmo escreve de si (mame2003-plus-roms.xml).
Uso: placas.py <roms.xml> [saída]. Uma linha por placa, em ordem: nome · de quem ela tira o que falta · ano · o que ela tem · título.
O que ela tem: quantos botões; v, de pé; g pistola, d botão que gira, t bola, p volante; x, não anda direito nem no motor; z, pesada demais
para um tablet de 2013; c, precisa de um disco que não vai aqui; b, não é um jogo, é o que várias placas têm em comum."""
import html, re, sys

PESADAS = set('''namcos10 namcos11 namcos12 namcos21 namcos22 zn konamigq model1 model2 stv kinst cojag seattle midvunit harddriv taitoair
 konamigx cps3 cv1k pgm2 seibuspi psikyosh psikyo4 suprnova vamphalf eolith limenko dgpix dreamwld gstream'''.split())
COMO = {'lightgun': 'g', 'dial': 'd', 'trackball': 't', 'paddle': 'p'}


def main(de, para='assets/capas/placas.txt'):
    t = open(de, encoding='utf-8', errors='replace').read()
    linhas = []
    for a, b in re.findall(r'<game (.*?)>(.*?)</game>', t, re.S):
        q = dict(re.findall(r'(\w+)="([^"]*)"', a))
        um = lambda tag: dict(re.findall(r'(\w+)="([^"]*)"', (re.search(r'<%s ([^>]*)' % tag, b) or [0, ''])[1]))
        nome = html.unescape(re.search(r'<description>(.*?)</description>', b, re.S)[1]).replace('\t', ' ').strip()
        ano = (re.search(r'<year>(.*?)</year>', b) or [0, ''])[1]
        v, i, d = um('video'), um('input'), um('driver')
        como = str(min(9, int(i.get('buttons', 0)))) + ('v' if v.get('orientation') == 'vertical' else '') + COMO.get(i.get('control', ''), '')
        if d.get('status') in ('preliminary', 'protection'): como += 'x'
        if q.get('sourcefile', '')[:-2] in PESADAS: como += 'z'
        if '<disk ' in b: como += 'c'
        if q.get('runnable') == 'no': como += 'b'
        linhas.append('\t'.join((q['name'], q.get('romof', ''), ano if ano.isdigit() else '', como, nome)))
    linhas.sort(key=lambda l: l.split('\t')[0].encode())
    open(para, 'w', encoding='utf-8').write('\n'.join(linhas) + '\n')
    print(len(linhas), 'placas,', sum(map(len, linhas)), 'letras')


if __name__ == '__main__':
    main(*sys.argv[1:])
