#!/usr/bin/env python3
"""Os gestos com os dedos, como numa tela de verdade: a caneta é fina, o dedo é largo, e todo toque encosta fino e se espalha.
Foi assim que, no tablet do dono, a pinça e os toques de dois e três dedos nunca funcionavam."""
import mao
from mao import *

CANETA, DEDO, POLEGAR, MAO = 22, 52, 66, 150


def caneta(x0, y0, x1, y1, ms=320, chega=0):
    return (chega, chega + ms, CANETA, vai(x0, y0, (x1 - x0) * 1000 / ms, (y1 - y0) * 1000 / ms))


def risco(y, x0=140, x1=460):
    """Um traço da caneta, de lado a lado."""
    mexe(caneta(x0, y, x1, y))


def tem(f, y):
    """O traço dessa altura está na folha?"""
    return tinta(f, (150, y - 8, 450, y + 8)) > 300


def toque(n, y=520, atraso=30, dura=130):
    """n dedos encostam quase juntos e saem quase juntos."""
    mexe(*[(atraso * i, dura + atraso * i // 2 + 9 * (i % 2), DEDO + 4 * (i % 3), parado(170 + 90 * i, y + 22 * (i % 2))) for i in range(n)])


def passos(passo):
    @passo('gestos: a folha, e a caneta fina que o app aprende', 'gestos')
    def _():
        fecha()
        abre()
        toca('Galeria', exato=True)
        espera('Brisa, a raposa')
        toca('Novo', exato=True)
        toca('Tablet em pé', exato=True, depois=2)
        if acha('As três ferramentas'):
            toca('Pular', exato=True, depois=1)
        dispensa()
        espera('Camadas', exato=True)
        time.sleep(.6)
        for i in range(5):
            risco(220 + 60 * i)
        time.sleep(1)
        f = foto('cinco-tracos')
        assert all(tem(f, 220 + 60 * i) for i in range(5)), 'a caneta sozinha não desenhou os cinco traços'

    @passo('gestos: o treino reconhece cada um, do primeiro ao último', 'gestos')
    def _():
        toca('Ações', exato=True, depois=1)
        toca('Ajustes', depois=1)
        toca_rolando('Treino dos gestos', depois=2)
        espera('Faça três riscos com a caneta')
        foto('treino-1')
        # O de cima fica na folha de treino, entre a barra e o cartão de baixo.
        for i in range(3):
            mexe(caneta(150, 470 + 40 * i, 420, 460 + 40 * i))
        foto('treino-certo')
        espera('Toque com dois dedos juntos', 8)
        toca('Números', exato=True)
        toque(2, y=440)
        espera('Agora, com três dedos juntos', 8)
        t = ' '.join(textos())
        assert 'Encostou: 2 pontos, larguras' in t and 'Dois dedos juntos' in t, t[:600]
        foto('treino-numeros')
        toca('Números', exato=True)
        toque(3, y=440)
        espera('Aproxime com dois dedos', 8)
        mexe((0, 620, POLEGAR, parado(220, 480)), (70, 640, DEDO, vai(330, 400, 220, -160, 80)))
        espera('Gire com dois dedos', 8)
        foto('treino-girar')
        mexe((0, 640, POLEGAR, lambda t: (300 + 110 * math.cos(math.radians(160 + 50 * t / 640)), 420 + 110 * math.sin(math.radians(160 + 50 * t / 640)))), (50, 650, DEDO, lambda t: (300 + 110 * math.cos(math.radians(-20 + 50 * t / 600)), 420 + 110 * math.sin(math.radians(-20 + 50 * t / 600)))))
        espera('Belisque bem depressa', 8)
        mexe((0, 190, DEDO, vai(130, 440, 900, -80, 20)), (20, 200, DEDO, vai(470, 400, -900, 80, 10)))
        espera('Apoie a mão e risque', 8)
        mexe((0, 1300, MAO, parado(450, 640)), (60, 1290, MAO * .6, parado(520, 560)), caneta(140, 330, 390, 330, 420, 520))
        espera('Os gestos estão funcionando', 8)
        foto('treino-pronto')
        toca('Começar a desenhar', exato=True, depois=1.2)
        espera('Camadas', exato=True)

    @passo('gestos: um toque com dois dedos desfaz, com três refaz, dez vezes', 'gestos')
    def _():
        erros = []
        for v, (atraso, dura) in enumerate([(12, 90), (35, 130), (60, 180), (95, 200), (0, 240)]):
            toque(2, atraso=atraso, dura=dura)
            time.sleep(.5)
            f = foto(f'desfez-{v + 1}')
            if tem(f, 460):
                erros.append(f'dois dedos, com {atraso} ms entre eles, não desfez')
            elif not tem(f, 400):
                erros.append(f'dois dedos, com {atraso} ms entre eles, desfez demais')
            toque(3, atraso=max(5, atraso * 2 // 3), dura=dura)
            time.sleep(.5)
            f = foto(f'refez-{v + 1}')
            if not tem(f, 460):
                erros.append(f'três dedos, com {atraso * 2 // 3} ms entre eles, não refez')
        assert not erros, '; '.join(erros)

    @passo('gestos: a pinça aproxima, com o polegar parado ou com os dois dedos', 'gestos')
    def _():
        antes = folha()
        mexe((0, 620, POLEGAR, parado(220, 640)), (70, 640, DEDO, vai(330, 560, 260, -200, 80)))
        um = folha()
        assert um['zoom'] > antes['zoom'] * 1.4, f"polegar parado: de {antes['zoom']:.2f} para {um['zoom']:.2f}"
        mexe((0, 420, DEDO, vai(250, 560, -180, 60, 60)), (40, 440, DEDO, vai(350, 540, 180, -60, 40)))
        dois = folha()
        assert dois['zoom'] > um['zoom'] * 1.4, f"os dois dedos: de {um['zoom']:.2f} para {dois['zoom']:.2f}"
        foto('aproximada')
        mexe((0, 700, DEDO, vai(130, 620, 170, -40, 50)), (55, 720, DEDO, vai(470, 480, -170, 40, 50)))
        volta = folha()
        assert volta['zoom'] < dois['zoom'] * .6, f"afastar: de {dois['zoom']:.2f} para {volta['zoom']:.2f}"
        return f"{antes['zoom']:.2f} → {um['zoom']:.2f} → {dois['zoom']:.2f} → {volta['zoom']:.2f}"

    @passo('gestos: dois dedos giram a folha, e o beliscão rápido a põe inteira', 'gestos')
    def _():
        def volta(cx, cy, r, de, graus, ms):
            return lambda t: (cx + r * math.cos(math.radians(de + graus * t / ms)), cy + r * math.sin(math.radians(de + graus * t / ms)))
        antes = folha()
        mexe((0, 640, POLEGAR, volta(300, 560, 120, 160, 50, 640)), (50, 650, DEDO, volta(300, 560, 120, -20, 50, 600)))
        g = folha()
        assert abs(g['turn'] - antes['turn']) > 25, f"girou só de {antes['turn']:.0f}° para {g['turn']:.0f}°"
        foto('girada')
        mexe((0, 190, DEDO, vai(130, 620, 900, -80, 20)), (20, 200, DEDO, vai(470, 580, -900, 80, 10)))
        time.sleep(.6)
        f = folha()
        assert abs(f['turn']) < 1, f"o beliscão rápido não endireitou: {f['turn']:.0f}°"
        q = foto('inteira')
        assert all(tem(q, 220 + 60 * i) for i in range(5)), 'algum traço sumiu, ou a folha não voltou inteira'
        return f"girou {g['turn'] - antes['turn']:.0f}°"

    @passo('gestos: a folha vai junto com os dedos, quadro a quadro, e um toque não a tira do lugar', 'gestos')
    def _():
        fala = []

        def dois(a, b, dura):
            """Dois dedos por estes caminhos: quando a folha começa a ir com eles, e quanto anda atrás."""
            antes = folha()
            mexe((0, dura, POLEGAR, a), (28, dura, DEDO, b))
            r = rastro()

            def entre(t):
                (ax, ay), (bx, by) = a(max(0, min(t, dura))), b(max(0, min(t, dura) - 28))
                return math.hypot(bx - ax, by - ay), math.degrees(math.atan2(by - ay, bx - ax))
            # A conta começa quando os dois estão na folha.
            abre0, vira0 = entre(28)

            def onde(t):
                abre, vira = entre(max(28, t))
                return abre / abre0 * antes['zoom'], (vira - vira0 + 180) % 360 - 180
            return antes, r, onde
        # A pinça, sem pausa nenhuma antes.
        antes, r, onde = dois(vai(260, 560, -170, 40), vai(340, 540, 200, -50), 640)
        d, fora, parou = atraso(r, 'zoom', lambda t: onde(t)[0], 130, 620)
        cedo = [t for t, v in r if abs(v['zoom'] / antes['zoom'] - 1) > .02]
        n = len([1 for t, v in r if 130 <= t <= 620])
        assert d < 45 and fora < .12 and cedo and cedo[0] < 150, f'pinça: {d} ms atrás, a {fora:.2f} do caminho, começou em {cedo[:1]}, {n} quadros, parada até {parou} ms'
        fala.append(f'pinça: começou em {cedo[0]} ms, {d} ms atrás dos dedos, {n} quadros em meio segundo')
        mexe((0, 190, DEDO, vai(130, 620, 900, -80, 20)), (20, 200, DEDO, vai(470, 580, -900, 80, 10)))
        time.sleep(.6)

        def roda(de, graus, ms):
            return lambda t: (300 + 120 * math.cos(math.radians(de + graus * t / ms)), 560 + 120 * math.sin(math.radians(de + graus * t / ms)))
        antes, r, onde = dois(roda(180, 60, 640), roda(0, 60, 640), 640)
        d, fora, parou = atraso(r, 'turn', lambda t: onde(t)[1], 250, 620)
        cedo = [t for t, v in r if abs(v['turn'] - antes['turn']) > .5]
        assert d < 45 and fora < 3 and cedo and cedo[0] < 200, f'giro: {d} ms atrás, a {fora:.1f}° do caminho, começou em {cedo[:1]}, parada até {parou} ms'
        fala.append(f'giro: começou em {cedo[0]} ms, {d} ms atrás dos dedos')
        mexe((0, 190, DEDO, vai(130, 620, 900, -80, 20)), (20, 200, DEDO, vai(470, 580, -900, 80, 10)))
        time.sleep(.6)
        # Um toque com dois dedos que tremem um pouco: ela volta exatamente ao lugar.
        a = folha()
        mexe((0, 150, DEDO, vai(210, 520, 60, 20)), (15, 160, DEDO, vai(330, 505, 70, -30)))
        time.sleep(.4)
        b = folha()
        assert abs(a['zoom'] - b['zoom']) < 1e-4 and abs(a['turn'] - b['turn']) < 1e-3, f'o toque deixou a folha torta: {a} → {b}'
        toque(3)
        time.sleep(.6)
        q = foto('depois-do-toque')
        assert all(tem(q, 220 + 60 * i) for i in range(5)), 'algum traço sumiu, ou a folha saiu do lugar'
        # Parados no meio do caminho, a folha fica nítida sem ninguém soltar.
        mexe((0, 700, POLEGAR, parado(250, 620)), (20, 700, DEDO, lambda t: (350 + 110 * min(t, 300) / 300, 540 - 90 * min(t, 300) / 300)))
        r = rastro()
        assert r[-1][1]['zoom'] > a['zoom'] * 1.4, r[-1]
        foto('nitida')
        mexe((0, 190, DEDO, vai(130, 620, 900, -80, 20)), (20, 200, DEDO, vai(470, 580, -900, 80, 10)))
        time.sleep(.6)
        return '; '.join(fala)

    @passo('gestos: três dedos para baixo abrem copiar e colar', 'gestos')
    def _():
        mexe(*[(25 * i, 460 + 10 * i, DEDO, vai(180 + 95 * i, 380 + 15 * (i % 2), 0, 700, 90)) for i in range(3)])
        espera('Copiar', 8)
        foto('copiar-e-colar')
        tecla(4)

    @passo('gestos: com a mão apoiada a caneta escreve, e a mão não vira gesto', 'gestos')
    def _():
        antes = folha()
        # A mão encosta em duas partes e fica; a caneta risca três vezes ao lado dela.
        mexe((0, 2600, MAO, parado(440, 830)), (60, 2590, MAO * .6, parado(500, 740)), *[caneta(130, 540 + 50 * i, 400, 540 + 50 * i, 420, 500 + 650 * i) for i in range(3)])
        time.sleep(.8)
        f = foto('com-a-mao-apoiada')
        faltam = [540 + 50 * i for i in range(3) if tinta(f, (150, 532 + 50 * i, 390, 548 + 50 * i)) < 240]
        assert not faltam, f'faltaram traços nas alturas {faltam}'
        assert tinta(f, (425, 700, 560, 900)) == 0, 'a mão riscou'
        d = folha()
        assert abs(d['zoom'] - antes['zoom']) < .01 and abs(d['turn'] - antes['turn']) < .5, 'a mão moveu a folha'
        # A mão encosta e sai, sem caneta: nada acontece.
        mexe((0, 260, MAO, parado(300, 420)), (40, 250, MAO * .5, parado(380, 480)))
        time.sleep(.6)
        g = foto('a-mao-saiu')
        assert tinta(g, (150, 532, 390, 548)) > 240 and all(tem(g, 220 + 60 * i) for i in range(5)), 'a mão, ao encostar e sair, desfez ou riscou'

    @passo('gestos: o treino com o tablet deitado', 'gestos')
    def _():
        gira(1)
        try:
            toca('Ações', exato=True, depois=1)
            toca('Ajustes', depois=1)
            toca_rolando('Treino dos gestos', depois=2)
            espera('Faça três riscos com a caneta')
            for i in range(3):
                mexe(caneta(120, 420 + 30 * i, 420, 410 + 30 * i))
            espera('Toque com dois dedos juntos', 8)
            foto('treino-deitado')
            tecla(4, 1.5)
            espera('Camadas', exato=True)
        finally:
            gira(0)
