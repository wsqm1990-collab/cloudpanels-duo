#!/usr/bin/env python3
"""O estúdio de desenho, do jeito que o dono usaria: cada ferramenta, com fotos e conferência.
No ramo vistas, com [desenho] na mensagem, roda só esta parte; no roteiro, entra como os outros passos."""
import math
import mao
from mao import *

EXTERNO = '/sdcard'


def curva(pontos, passo_ms=9, largura=14, comeco=0):
    """Um traço de um dedo por estes pontos."""
    p = [(comeco, 'D', 0, [(0, *pontos[0], largura)])]
    for i, q in enumerate(pontos[1:], 1):
        p.append((comeco + i * passo_ms, 'M', 0, [(0, *q, largura)]))
    p.append((comeco + len(pontos) * passo_ms, 'U', 0, [(0, *pontos[-1], largura)]))
    return p


def onda(x0, x1, y, alto=26, n=34, voltas=1.5):
    return [(round(x0 + (x1 - x0) * i / n), round(y + alto * math.sin(i / n * voltas * 2 * math.pi))) for i in range(n + 1)]


def roda(cx, cy, r, n=44, treme=0, de=-1.2):
    return [(round(cx + (r + treme * math.sin(i * 1.9)) * math.cos(de + i / n * 2 * math.pi)), round(cy + (r + treme * math.cos(i * 2.3)) * math.sin(de + i / n * 2 * math.pi))) for i in range(n + 1)]


def risca(pontos, **k):
    dedos(*curva(pontos, **k))


def segurando(pontos, ms=900, mais=None):
    """O traço, e o dedo parado no fim. mais: outro dedo toca no fim da espera."""
    p = curva(pontos)[:-1]
    fim, t = pontos[-1], len(pontos) * 9
    if mais:
        p += [(t + ms, 'P', 1, [(0, *fim, 14), (1, *mais, 14)]), (t + ms + 120, 'L', 1, [(0, *fim, 14), (1, *mais, 14)])]
        ms += 200
    p.append((t + ms + 60, 'U', 0, [(0, *fim, 14)]))
    dedos(*p)


def cores(f, caixa):
    """As cores que mais aparecem numa parte da foto."""
    from PIL import Image
    im = Image.open(f).convert('RGB').crop(caixa)
    return [c for _, c in sorted(im.getcolors(1 << 24), reverse=True)[:4]]


def ponto_cor(f, x, y):
    from PIL import Image
    return Image.open(f).convert('RGB').getpixel((x, y))


def barra(nome):
    """Um botão de cima do estúdio."""
    toca(nome, exato=True, depois=.8)


def pincel(conjunto, nome):
    """Abre a biblioteca da ferramenta em uso e troca o pincel."""
    barra('Pincel')
    if not acha(conjunto, exato=True):
        barra('Pincel')
    toca(conjunto, exato=True)
    toca(nome, exato=True, depois=.8)


def novo(tamanho):
    toca('Novo', exato=True)
    toca(tamanho, exato=True, depois=1.5)


def traz(padrao):
    """Copia para fora do emulador o que o app exportou, e devolve o caminho."""
    achados = [l.strip() for l in sh(f'ls {EXTERNO}/{padrao}').split('\n') if l.strip() and 'No such' not in l]
    assert achados, f'nada em {padrao}: ' + sh(f'ls -R {EXTERNO}/Pictures {EXTERNO}/Movies {EXTERNO}/Download')[:600]
    para = f'{OUT}/exp-' + re.sub(r'[^A-Za-z0-9.]+', '-', achados[-1].split('/')[-1])
    adb('pull', achados[-1], para, timeout=120)
    assert os.path.getsize(para) > 100, para
    return para


def exporta(nome, espera_s=60):
    barra('Ações')
    if not acha('PNG', exato=True):
        toca('Enviar', exato=True)
    toca_rolando(nome, exato=True, depois=1)
    espera('Pronto', espera_s, exato=True)
    time.sleep(.4)


def passos(passo):
    @passo('desenho: a galeria e a folha nova', 'desenho')
    def _():
        fecha()
        abre()
        toca('Galeria', exato=True)
        espera('Brisa, a raposa')
        time.sleep(1.2)
        foto('galeria')
        toca('Novo', exato=True)
        espera('Tablet em pé')
        time.sleep(.4)
        foto('folha-nova')
        toca('Tablet em pé', exato=True)
        espera('As três ferramentas', 25)
        time.sleep(1.2)
        foto('ajuda-1')
        for i in range(2, 6):
            toca('Próximo', exato=True, depois=2.1)
            foto(f'ajuda-{i}')
        toca('Desenhar', exato=True)
        espera('Treine os gestos com os dedos')
        time.sleep(.5)
        foto('convite-do-treino')
        toca('Depois', exato=True)
        espera('Camadas', exato=True)
        time.sleep(.6)
        foto('folha')

    @passo('desenho: a mão apoiada não apaga nem risca', 'desenho')
    def _():
        # Quatro traços comuns, para o app aprender a largura do toque.
        for k in range(4):
            y = 220 + k * 40
            risca([(150 + 12 * j, y) for j in range(20)], passo_ms=16)
        # Um traço longo; no meio dele, a palma encosta e fica.
        p = [(0, 'D', 0, [(0, 120, 450, 14)])]
        for j in range(1, 40):
            ponta = (0, 120 + 9 * j, 450, 14)
            if j == 15:
                p.append((16 * j, 'P', 1, [ponta, (1, 420, 640, 70)]))
            p.append((16 * j + 4, 'M', 0, [ponta] + ([(1, 420, 640, 70)] if j >= 15 else [])))
        p += [(660, 'L', 0, [(0, 471, 450, 14), (1, 420, 640, 70)]), (760, 'U', 0, [(1, 420, 640, 70)])]
        dedos(*p)
        # A palma vem antes; depois a caneta desenha com ela apoiada.
        p = [(0, 'D', 0, [(0, 430, 700, 75)]), (300, 'P', 1, [(0, 430, 700, 75), (1, 130, 560, 13)])]
        for j in range(1, 30):
            p.append((300 + 16 * j, 'M', 0, [(0, 430, 700, 75), (1, 130 + 9 * j, 560, 13)]))
        p += [(800, 'L', 1, [(0, 430, 700, 75), (1, 391, 560, 13)]), (900, 'U', 0, [(0, 430, 700, 75)])]
        dedos(*p)
        time.sleep(1.3)
        f = foto('tracos-com-a-palma')
        longo, antes, palma1, palma2 = tinta(f, (120, 436, 475, 464)), tinta(f, (130, 546, 395, 574)), tinta(f, (380, 600, 470, 680)), tinta(f, (390, 665, 475, 740))
        assert longo > 500, f'o traço longo foi cortado: {longo}'
        assert antes > 350, f'a caneta não riscou com a palma apoiada: {antes}'
        assert palma1 == 0 and palma2 == 0, f'a palma riscou: {palma1} {palma2}'
        return f'traço inteiro ({longo} pontos), palma sem riscar'

    @passo('desenho: dois dedos desfazem, três refazem, e a pinça aproxima', 'desenho')
    def _():
        dois = ((0, 'D', 0, [(0, 200, 600, 14)]), (40, 'P', 1, [(0, 200, 600, 14), (1, 330, 620, 14)]), (120, 'L', 1, [(0, 200, 600, 14), (1, 330, 620, 14)]), (140, 'U', 0, [(0, 200, 600, 14)]))
        dedos(*dois)
        time.sleep(1.2)
        f = foto('desfeito')
        assert tinta(f, (130, 546, 395, 574)) < 60, 'o toque com dois dedos não desfez'
        assert tinta(f, (120, 436, 475, 464)) > 500, 'desfez demais'
        tres = [(0, 200, 600, 14), (1, 300, 620, 14), (2, 400, 600, 14)]
        dedos((0, 'D', 0, tres[:1]), (20, 'P', 1, tres[:2]), (40, 'P', 2, tres), (120, 'L', 2, tres), (130, 'L', 1, tres[:2]), (140, 'U', 0, tres[:1]))
        time.sleep(1.2)
        f = foto('refeito')
        assert tinta(f, (130, 546, 395, 574)) > 350, 'o toque com três dedos não refez'
        dedos(*dois)
        dedos((0, 'D', 0, [(0, 260, 600, 14)]), (50, 'P', 1, [(0, 260, 600, 14), (1, 340, 600, 14)]), *[(60 + 16 * j, 'M', 0, [(0, 260 - 5 * j, 600, 14), (1, 340 + 5 * j, 600, 14)]) for j in range(1, 24)], (460, 'L', 1, [(0, 145, 600, 14), (1, 455, 600, 14)]), (480, 'U', 0, [(0, 145, 600, 14)]))
        foto('aproximado')
        z = [t for t in textos() if re.match(r'\d+%', t)]
        # Um beliscão rápido volta à folha inteira.
        dedos((0, 'D', 0, [(0, 120, 600, 14)]), (20, 'P', 1, [(0, 120, 600, 14), (1, 480, 600, 14)]), *[(30 + 10 * j, 'M', 0, [(0, 120 + 16 * j, 600, 14), (1, 480 - 16 * j, 600, 14)]) for j in range(1, 10)], (130, 'L', 1, [(0, 264, 600, 14), (1, 336, 600, 14)]), (150, 'U', 0, [(0, 264, 600, 14)]))
        time.sleep(.5)
        foto('folha-inteira')
        return 'zoom ' + (z[0] if z else '?')

    @passo('desenho: a biblioteca de pincéis e a oficina', 'desenho')
    def _():
        barra('Pincel')
        time.sleep(1.5)
        foto('pinceis')
        print('     pincéis:', textos()[:60], flush=True)
        toca('Pintura', exato=True, depois=1.5)
        foto('pinceis-pintura')
        toca('Ajustar Aquarela', exato=True, depois=1.5)
        foto('oficina')
        print('     oficina:', textos()[:40], flush=True)
        tecla(4)
        assert acha('Camadas', exato=True), textos()[:10]

    @passo('desenho: traços com vários pincéis', 'desenho')
    def _():
        for i, (c, n) in enumerate((('Esboço', 'Lápis 6B'), ('Nanquim', 'Pena'), ('Pintura', 'Óleo'), ('Aerógrafo', 'Macio'), ('Caligrafia', None), ('Texturas', None), ('Luz', None))):
            barra('Pincel')
            if not acha(c, exato=True):
                barra('Pincel')
            toca(c, exato=True, depois=.8)
            nomes = [x[8:] for x in textos() if x.startswith('Ajustar ')]
            toca(n if n in nomes else nomes[0], exato=True, depois=.6)
            risca(onda(110, 540, 560 + i * 58, 18), passo_ms=11)
        time.sleep(1.5)
        foto('varios-pinceis')

    @passo('desenho: cores, em cinco jeitos', 'desenho')
    def _():
        barra('Cor')
        time.sleep(1)
        foto('cores-disco')
        for n in ('Clássico', 'Harmonia', 'Valor', 'Paletas'):
            toca(n, exato=True, depois=1)
            foto('cores-' + n.lower())
        ponto(300, 560, .5)
        tecla(4)

    @passo('desenho: esperar no fim do traço acerta a forma', 'desenho')
    def _():
        segurando(roda(300, 330, 90, treme=5))
        foto('forma-circulo')
        toca('Editar', depois=.6)
        foto('forma-editar')
        ponto(520, 900, .6)
        segurando([(140 + 8 * i, 480 + round(7 * math.sin(i))) for i in range(36)])
        time.sleep(.3)
        foto('forma-linha')
        ponto(520, 900, .6)

    @passo('desenho: arrastar a cor preenche', 'desenho')
    def _():
        barra('Cor')
        toca('Paletas', exato=True, depois=.8)
        ponto(330, 330, .5)
        tecla(4)
        c = espera('Cor', exato=True)
        p = [(0, 'D', 0, [(0, c[0], c[1], 14)])] + [(12 * i, 'M', 0, [(0, round(c[0] + (300 - c[0]) * i / 20), round(c[1] + (367 - c[1]) * i / 20), 14)]) for i in range(1, 21)] + [(900, 'U', 0, [(0, 300, 367, 14)])]
        dedos(*p)
        time.sleep(1.2)
        f = foto('preenchido')
        return f'no meio do círculo: {ponto_cor(f, 300, 330)}'

    @passo('desenho: camadas, mesclagem e máscara', 'desenho')
    def _():
        barra('Camadas')
        time.sleep(.6)
        foto('camadas')
        toca('Nova camada', exato=True, depois=.8)
        toca('Mesclagem e opacidade de Camada 2', depois=.8)
        foto('mesclagem')
        toca('Multiplicar', exato=True)
        tecla(4)
        barra('Camadas')
        toca('Camada 2', exato=True, depois=.8)
        foto('camada-opcoes')
        toca('Máscara', exato=True, depois=.8)
        foto('camada-mascara')
        toca('Tirar a máscara de Camada 2')
        tecla(4)
        risca(onda(140, 500, 560, 60), passo_ms=10)
        time.sleep(1.2)
        foto('camada-2')

    @passo('desenho: ajustes de cor, desfoque e curvas', 'desenho')
    def _():
        barra('Camadas')
        toca('Camada 1', exato=True)
        tecla(4)
        barra('Ajustes')
        time.sleep(.4)
        foto('ajustes-lista')
        toca('Matiz, saturação e brilho', exato=True, depois=1)
        ponto(420, 850, 1)
        foto('ajuste-matiz')
        toca('Cancelar', exato=True)
        barra('Ajustes')
        toca('Curvas', exato=True, depois=1)
        foto('ajuste-curvas')
        toca('Cancelar', exato=True)
        barra('Ajustes')
        toca_rolando('Desfoque gaussiano', exato=True, depois=1.2)
        foto('ajuste-desfoque')
        toca('Cancelar', exato=True)
        barra('Ajustes')
        toca_rolando('Retícula', exato=True, depois=1.2)
        foto('ajuste-reticula')
        toca('Cancelar', exato=True)
        barra('Ajustes')
        toca_rolando('Liquidificar', exato=True, depois=1)
        risca([(240 + 5 * i, 330) for i in range(24)], passo_ms=20)
        foto('liquidificar')
        toca('Pronto', exato=True, depois=1.2)
        foto('liquidificado')

    @passo('desenho: transformar, distorcer e deformar', 'desenho')
    def _():
        barra('Transformar')
        time.sleep(.5)
        foto('transformar')
        toca('Distorcer', exato=True)
        foto('distorcer')
        toca('Deformar', exato=True)
        risca([(300, 330 + 4 * i) for i in range(20)], passo_ms=14)
        foto('deformar')
        toca('Cancelar', exato=True, depois=1)
        barra('Transformar')
        toca('Girar 45°', exato=True)
        risca([(300 + 3 * i, 400 + 3 * i) for i in range(20)], passo_ms=14)
        foto('girado')
        toca('Pronto', exato=True, depois=1.2)
        foto('transformado')
        dedos((0, 'D', 0, [(0, 200, 900, 14)]), (40, 'P', 1, [(0, 200, 900, 14), (1, 330, 900, 14)]), (120, 'L', 1, [(0, 200, 900, 14), (1, 330, 900, 14)]), (140, 'U', 0, [(0, 200, 900, 14)]))

    @passo('desenho: seleção', 'desenho')
    def _():
        barra('Seleção')
        time.sleep(.4)
        toca('Mão livre', exato=True)
        risca(roda(300, 330, 130), passo_ms=9)
        time.sleep(.5)
        foto('selecao')
        toca('Inverter', exato=True)
        foto('selecao-invertida')
        toca('Limpar', exato=True)
        toca('Pronto', exato=True)

    @passo('desenho: texto e balão de fala', 'desenho')
    def _():
        barra('Ações')
        time.sleep(.4)
        foto('acoes-adicionar')
        toca('Adicionar', exato=True)
        toca('Balão de quadrinhos', exato=True, depois=.8)
        escreve('a brisa chegou')
        foto('balao-escrever')
        toca('Pronto', exato=True, depois=1)
        foto('balao')
        toca('Balão', exato=True)
        time.sleep(.3)
        toca('Pensamento', exato=True)
        foto('balao-pensamento')
        toca('Grito', exato=True)
        toca('Cores', exato=True)
        foto('balao-cores')
        toca('Pronto', exato=True, depois=1.2)
        foto('balao-pronto')

    @passo('desenho: simetria e perspectiva', 'desenho')
    def _():
        barra('Ações')
        toca('Folha', exato=True)
        time.sleep(.3)
        foto('acoes-folha')
        toca('Guias de desenho', exato=True, depois=.8)
        foto('guia-grade')
        toca('Simetria', exato=True)
        toca('Radial', exato=True)
        foto('guia-radial')
        toca('Pronto', exato=True)
        risca([(300 + 4 * i, 520 - 5 * i) for i in range(26)], passo_ms=12)
        time.sleep(1)
        foto('simetria')
        barra('Ações')
        toca('Guias de desenho', exato=True)
        toca('Perspectiva', exato=True)
        ponto(120, 420, .5)
        ponto(520, 420, .5)
        foto('guia-perspectiva')
        toca('Desligada', exato=True)
        toca('Pronto', exato=True)

    @passo('desenho: cortar a folha', 'desenho')
    def _():
        barra('Ações')
        toca('Cortar ou aumentar a folha', exato=True, depois=1)
        toca('Quadrado', exato=True)
        foto('cortar')
        toca('Usar esta folha', exato=True, depois=4)
        foto('cortado')
        toca('Desfazer', exato=True)
        toca('Voltar', exato=True, depois=2)
        espera('Camadas', 40, exato=True)
        time.sleep(1.2)
        foto('corte-desfeito')
        barra('Ações')
        toca('Folha', exato=True)
        toca('Cortar ou aumentar a folha', exato=True, depois=1)
        toca('Quadrado', exato=True)
        toca('Usar esta folha', exato=True, depois=4)

    @passo('desenho: animação quadro a quadro', 'desenho')
    def _():
        barra('Ações')
        toca('Animação: desligado', depois=.8)
        tecla(4)
        time.sleep(1)
        foto('animacao')
        p = espera('Tocar a animação')
        ponto(p[0], p[1], 1.2)
        foto('animacao-tocando')
        ponto(p[0], p[1], .8)
        toca('Ajustes da animação', depois=.6)
        foto('animacao-ajustes')
        toca('Fechar a animação', exato=True)

    @passo('desenho: exportar PNG, PSD, GIF, PDF e o filme', 'desenho')
    def _():
        saiu = []
        for n, p in (('PNG', 'Pictures/CLOUDE*OS/*.png'), ('PSD com camadas', 'Download/CLOUDE*OS/*.psd'), ('PDF', 'Download/CLOUDE*OS/*.pdf'), ('GIF das camadas', 'Pictures/CLOUDE*OS/*.gif')):
            exporta(n)
            if n == 'PNG':
                foto('exportado')
            tecla(4)
            f = traz(p)
            saiu.append(f'{n}: {os.path.getsize(f) // 1024} KB')
        barra('Ações')
        toca('Filme', exato=True)
        time.sleep(.4)
        foto('acoes-filme')
        toca('Assistir', exato=True, depois=2.5)
        foto('filme')
        toca('Fechar o filme')
        barra('Ações')
        toca('Vídeo inteiro', exato=True)
        espera('Pronto', 90, exato=True)
        tecla(4)
        f = traz('Movies/CLOUDE*OS/*.mp4')
        saiu.append(f'vídeo: {os.path.getsize(f) // 1024} KB')
        return ', '.join(saiu)

    @passo('desenho: fica salvo, abre igual e aparece no início', 'desenho')
    def _():
        antes = foto('antes-de-sair')
        toca('Galeria', exato=True, depois=2.5)
        espera('Desenho 1', 15)
        time.sleep(1)
        foto('galeria-com-desenho')
        toca('Desenho 1', exato=True, depois=2)
        espera('Camadas', 20, exato=True)
        time.sleep(1.5)
        depois = foto('aberto-de-novo')
        from PIL import Image, ImageChops
        a, b = (Image.open(x).convert('RGB').crop((60, 120, 560, 900)) for x in (antes, depois))
        dif = sum(1 for p in ImageChops.difference(a, b).convert('L').getdata() if p > 40)
        toca('Galeria', exato=True, depois=1.5)
        tecla(4, 2)
        foto('inicio-com-desenho')
        assert not acha('Comece um desenho novo'), textos()[:20]
        assert dif < 900, f'mudou ao abrir de novo: {dif} pontos'
        return f'{dif} pontos diferentes'

    @passo('desenho: o PSD volta com as camadas, vindo de outro app', 'desenho')
    def _():
        psd = [l.strip() for l in sh(f'ls {EXTERNO}/Download/CLOUDE*OS/*.psd').split('\n') if l.strip().endswith('.psd')][-1]
        sh(f"am start -a android.intent.action.VIEW -t application/octet-stream -d 'file://{psd.replace(' ', '%20')}' -n {PKG}/os.cloudpanels.brisa.Gallery")
        espera('Camadas', 60, exato=True)
        time.sleep(1.5)
        foto('psd-de-volta')
        barra('Camadas')
        time.sleep(.6)
        foto('psd-camadas')
        t = textos()
        assert 'Camada 2' in t and 'A BRISA CHEGOU' not in t, t[:30]
        tecla(4)
        toca('Galeria', exato=True, depois=2)

    @passo('desenho: uma pilha com dois desenhos, na galeria', 'desenho')
    def _():
        espera('Selecionar vários')
        toca('Selecionar vários')
        antes = [x for x in dict.fromkeys(textos()) if x.startswith('Desenho 1')]
        for x in antes[:2]:
            toca(x, exato=True)
        toca('Pilha', exato=True)
        toca('Pilha nova', exato=True)
        espera('Nome da pilha')
        toca('Criar', exato=True, depois=1.5)
        espera('Pilha Pilha 1', exato=True)
        foto('pilha')
        t = textos()
        assert not any(x in t for x in antes[:2]), t[:30]
        toca('Pilha Pilha 1', exato=True, depois=1.2)
        foto('pilha-aberta')
        t = textos()
        assert all(x in t for x in antes[:2]) and 'Brisa, a raposa' not in t, t[:30]
        tecla(4, 1)
        segura('Pilha Pilha 1')
        toca('Desfazer a pilha', exato=True, depois=1)
        t = textos()
        assert all(x in t for x in antes[:2]) and 'Pilha Pilha 1' not in t, t[:30]

    @passo('desenho: dois desenhos viram uma HQ na biblioteca', 'desenho')
    def _():
        espera('Selecionar vários')
        toca('Selecionar vários')
        for x in [x for x in dict.fromkeys(textos()) if x.startswith('Desenho 1')][:2]:
            toca(x, exato=True)
        time.sleep(.4)
        foto('selecionados')
        toca('Virar HQ', exato=True)
        toca('Escolher o título', exato=True)
        espera('Título da HQ')
        for _ in range(12):
            sh('input keyevent 67')
        escreve('a raposa')
        tecla(66, 1)
        espera('Sua HQ está na biblioteca', 60)
        foto('virou-hq')
        toca('Ler agora', exato=True, depois=2)
        toca('Todas as histórias   ', depois=1)
        espera('a raposa')
        foto('hq-na-biblioteca')
        toca('a raposa', depois=3)
        foto('hq-aberta')
        tecla(4, 1.5)

    @passo('desenho: a raposa de exemplo, com tudo', 'desenho')
    def _():
        if not acha('Brisa, a raposa'):
            fecha()
            abre()
            toca('Galeria', exato=True)
        toca('Brisa, a raposa', depois=2)
        espera('Camadas', 25, exato=True)
        time.sleep(1.5)
        foto('raposa')
        barra('Camadas')
        time.sleep(.6)
        foto('raposa-camadas')
        tecla(4)
        barra('Pincel')
        if not acha('Pintura', exato=True):
            barra('Pincel')
        toca('Pintura', exato=True, depois=1.2)
        foto('raposa-pinceis')
        tecla(4)
        barra('Cor')
        toca('Disco', exato=True, depois=.8)
        foto('raposa-cores')
        tecla(4)


    @passo('desenho: a janela de referência mostra a folha inteira e dá a cor', 'desenho')
    def _():
        barra('Ações')
        toca('Folha', exato=True)
        toca_rolando('Janela de referência: desligado')
        time.sleep(.8)
        r = espera('Referência', exato=True)
        # Uma cor da raposa, tocada na janela; e a janela muda de lugar pela barra dela.
        ponto(r[0], r[1] + 10, .8)
        foto('referencia')
        sh(f'input swipe {r[4] - 80} {r[3] - 18} {r[4] - 200} {r[3] + 300} 500')
        time.sleep(.6)
        n = espera('Referência', exato=True)
        assert n[3] > r[3] + 150, (r, n)
        foto('referencia-embaixo')
        toca('Fechar a referência', exato=True)
        assert not acha('Referência', exato=True)

    @passo('desenho: menu rápido, segurando o conta-gotas', 'desenho')
    def _():
        segura('Conta-gotas')
        espera('Nova camada', exato=True)
        time.sleep(.4)
        foto('menu-rapido')
        toca('Nova camada', exato=True, depois=1)
        segura('Conta-gotas')
        segura('Colar')
        espera('O que fica aqui')
        toca_rolando('Inverter as cores', exato=True)
        espera('Inverter as cores', exato=True)
        time.sleep(.4)
        foto('menu-rapido-trocado')
        tecla(4)
        assert not acha('Inverter as cores', exato=True)
        barra('Camadas')
        time.sleep(.5)
        assert acha('Camada 1', exato=True), textos()[:20]
        tecla(4)

    @passo('desenho: deitado, as barras e as janelas cabem', 'desenho')
    def _():
        gira(1)
        espera('Camadas', exato=True)
        time.sleep(1)
        foto('estudio-deitado')
        for n in ('Pincel', 'Cor', 'Camadas', 'Ajustes', 'Ações'):
            barra(n)
            if n == 'Pincel' and not acha('Nanquim', exato=True):
                barra(n)
            time.sleep(.6)
            foto('deitado-' + n.lower())
            tecla(4)
        toca('Galeria', exato=True, depois=2)
        foto('galeria-deitada')
        gira(0)

    @passo('desenho: se o motor parar duas vezes, o início não insiste no mesmo desenho', 'desenho')
    def _():
        fecha()
        for _ in range(2):
            abre()
            toca('Desenhar', exato=True)
            espera('Camadas', 40, exato=True)
            time.sleep(1.5)
            derruba()
        abre()
        toca('Desenhar', exato=True, depois=1.5)
        espera('Selecionar vários')
        foto('nao-insiste')
        toca('Brisa', exato=True, depois=1)
        espera('Este desenho fechou o app')
        foto('avisa')
        toca('Abrir mesmo assim', exato=True)
        espera('Camadas', 40, exato=True)
        time.sleep(1)
        toca('Galeria', exato=True, depois=2)
        tecla(4, 1)

    @passo('desenho: pincéis do Procreate entram, e a forma deles sai no traço', 'desenho')
    def _():
        sys.path.insert(0, 'tests')
        import pincel as fora
        fora.conjunto(f'{OUT}/Ensaio.brushset')
        adb('push', f'{OUT}/Ensaio.brushset', f'{EXTERNO}/Download/Ensaio.brushset')
        fecha()
        sh(f"am start -W -a android.intent.action.VIEW -t application/octet-stream -d 'file://{EXTERNO}/Download/Ensaio.brushset' -n {PKG}/os.cloudpanels.brisa.Gallery")
        espera('2 pincéis novos', 40)
        assert acha('Triângulo ✎, Listrado'), textos()[:12]
        foto('pinceis-de-fora')
        toca('Entendi', exato=True)
        novo('Quadrado')
        espera('Camadas', 30, exato=True)
        barra('Pincel')
        if not acha('Meus pincéis', exato=True):
            barra('Pincel')
        toca('Meus pincéis', exato=True, depois=1.5)
        foto('meus-pinceis')
        toca('Triângulo ✎', exato=True, depois=.8)
        dedos((0, 'D', 0, [(0, 300, 400, 14)]), (60, 'U', 0, [(0, 300, 400, 14)]))
        risca(onda(120, 480, 560, alto=60))
        barra('Pincel')
        toca('Meus pincéis', exato=True) if not acha('Listrado', exato=True) else None
        toca('Listrado', exato=True, depois=.8)
        risca(onda(140, 460, 700, alto=10))
        f = foto('tracos-de-fora')
        # A cor é a que ficou do passo anterior, clara ou escura: conta tudo o que não é o papel.
        alto, baixo = tinta(f, (260, 384, 340, 392), 246), tinta(f, (260, 408, 340, 416), 246)
        assert baixo > alto * 1.6 > 0, f'a marca não tem a forma do triângulo: {alto} e {baixo}'
        barra('Pincel')
        toca('Ajustar Triângulo ✎', exato=True, depois=1.2)
        foto('oficina-de-fora')
        assert acha('A que veio'), textos()[:20]
        tecla(4)
        return f'triângulo: {alto} pontos em cima, {baixo} embaixo'

    @passo('desenho: uma paleta do Procreate entra nas cores', 'desenho')
    def _():
        import pincel as fora
        fora.paleta(f'{OUT}/Ensaio.swatches')
        adb('push', f'{OUT}/Ensaio.swatches', f'{EXTERNO}/Download/Ensaio.swatches')
        toca('Galeria', exato=True, depois=2)
        sh(f"am start -W -a android.intent.action.VIEW -t application/octet-stream -d 'file://{EXTERNO}/Download/Ensaio.swatches' -n {PKG}/os.cloudpanels.brisa.Gallery")
        espera('Pôr do sol, com 3 cores', 40)
        foto('paleta-de-fora')
        toca('Entendi', exato=True)
        toca([x for x in textos() if x.startswith('Desenho ')][0], exato=True)
        espera('Camadas', 30, exato=True)
        barra('Cor')
        toca('Paletas', exato=True)
        espera('Pôr do sol')
        foto('paletas')
        tecla(4)

    @passo('desenho: um carimbo feito de uma imagem do tablet', 'desenho')
    def _():
        from PIL import Image, ImageDraw
        im = Image.new('RGB', (600, 600), (255, 255, 255))
        ImageDraw.Draw(im).ellipse((60, 60, 540, 540), outline=(20, 20, 20), width=70)
        im.save(f'{OUT}/carimbo.png')
        # Com a hora do tablet, para ser a mais recente: o adb traria a do computador.
        adb('push', f'{OUT}/carimbo.png', '/data/local/tmp/carimbo.png')
        sh(f'cat /data/local/tmp/carimbo.png > {EXTERNO}/Pictures/carimbo.png')
        sh(f'am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://{EXTERNO}/Pictures/carimbo.png')
        time.sleep(2)
        barra('Pincel')
        toca('Novo pincel', exato=True)
        foto('novo-pincel')
        toca('Um carimbo, a partir de uma imagem', exato=True, depois=3)
        foto('android-escolher-imagem')
        # Entre as recentes, o Android 4.4 só escreve a hora de cada imagem.
        fim = time.time() + 20
        while not [x for x in textos() if re.fullmatch(r'\d+:\d\d [AP]M', x)]:
            assert time.time() < fim, textos()[:14]
        toca([x for x in textos() if re.fullmatch(r'\d+:\d\d [AP]M', x)][0], exato=True, depois=3)
        espera('Risque aqui para experimentar', 30)
        time.sleep(1)
        foto('oficina-carimbo')
        tecla(4)
        espera('Camadas', exato=True)
        dedos((0, 'D', 0, [(0, 470, 330, 14)]), (60, 'U', 0, [(0, 470, 330, 14)]))
        f = foto('carimbo-na-folha')
        meio, borda = tinta(f, (464, 324, 476, 336), 246), tinta(f, (425, 285, 515, 375), 246)
        assert meio == 0 and borda > 300, f'o anel não saiu: {meio} no meio, {borda} em volta'
        toca('Galeria', exato=True, depois=2)
        tecla(4, 1)
