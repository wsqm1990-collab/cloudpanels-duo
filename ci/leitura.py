"""A leitura: a cor certa em todo tipo de página, de longe e de perto; e a página que acompanha o dedo, com embalo, sem pular."""
import zipfile
from mao import *
from gestos import DEDO, POLEGAR
from conta import biblioteca, sem_queda

# Os oito quadrados da página de ensaio: onde fica o meio de cada um, em partes dela, e a cor.
COR = [(214, 40, 40), (40, 170, 70), (40, 80, 210), (240, 200, 40), (150, 50, 170), (30, 180, 190), (245, 130, 30), (120, 80, 50)]
QUADRO = [((60 + i % 4 * 330 + 145) / 1400, (560 + i // 4 * 330 + 145) / 2152, c) for i, c in enumerate(COR)]


def poe():
    """A HQ de ensaio: uma página de cada tipo de JPEG que se acha por aí."""
    f = f'{OUT}/Cores.cbz'
    with zipfile.ZipFile(f, 'w', zipfile.ZIP_STORED) as z:
        for x in sorted(glob.glob('tests/folha/cores/*.jpg')):
            z.write(x, os.path.basename(x))
    d = f'/data/data/{PKG}/files/Imports'
    dono = [c for l in sh('ls -l /data/data').split('\n') if l.strip().endswith(PKG) for c in l.split() if re.match(r'u\d+_a\d+$', c)][0]
    sh(f'mkdir -p {d}')
    adb('push', f, f'{d}/Cores.cbz')
    os.remove(f)
    sh(f"chown {dono}:{dono} {d} {d}/Cores.cbz; chmod 700 {d}; chmod 600 {d}/Cores.cbz; restorecon -R {d}")


def cores(f, q):
    """A cor de cada quadrado que está na tela: quantos se viram, e a maior diferença."""
    from PIL import Image, ImageStat
    im = Image.open(f).convert('RGB')
    vistos, pior = 0, 0
    for px, py, c in QUADRO:
        x, y = q['cx'] + (px - .5) * q['w'] * q['z'], q['cy'] + (py - .5) * q['h'] * q['z']
        r = max(6, min(26, 60 * q['z'] * q['w'] / 1400))
        if r < x < im.width - r and r < y < im.height - r:
            m = ImageStat.Stat(im.crop((int(x - r), int(y - r), int(x + r), int(y + r)))).mean
            vistos += 1
            pior = max(pior, *[abs(a - b) for a, b in zip(m, c)])
    return vistos, pior


def nitida(s=6):
    """Espera a página inteira ficar nítida; diz em quanto tempo."""
    t = time.time()
    while True:
        q = folha()
        if q.get('nitida') == 1:
            return time.time() - t, q
        assert time.time() < t + s * LENTO, f'a página não ficou nítida: {q}'
        time.sleep(.1)


def aproxima(de=60, ate=190, x=300, y=520, ms=420):
    mexe((0, ms, DEDO, vai(x - de, y, -(ate - de) * 1000 / ms, 0)), (12, ms + 12, DEDO, vai(x + de, y, (ate - de) * 1000 / ms, 0)))


def inteira():
    """De volta ao tamanho em que ela abre."""
    q = folha()
    if q['z'] > q['base'] * 1.03:
        sh('input tap 300 520; input tap 300 520')
        time.sleep(1.2)
        q = folha()
    assert q['z'] < q['base'] * 1.03, q
    return q


def passos(passo):
    @passo('leitura: uma HQ com todo tipo de JPEG, e a cor certa em cada página, de longe e de perto', 'leitura')
    def _():
        fecha()
        poe()
        biblioteca()
        toca('Todas as histórias   ', 40)
        toca('Cores', 40, exato=False, depois=3)
        if acha('Ler agora'):
            toca('Ler agora', depois=3)
        ponto(300, 960, 1.2)  # O guia da primeira leitura.
        ruins, tempos = [], []
        for n in range(6):
            t, q = nitida(12)
            assert q['first'] == n, f'era para ser a página {n + 1}: {q}'
            v, p = cores(foto(f'cores-{n + 1}-longe'), q)
            if v < 8 or p > 12:
                ruins.append(f'página {n + 1} de longe: {v} cores vistas, até {p:.0f} de diferença')
            aproxima()
            a = time.time()
            q = folha()
            assert q['z'] > q['base'] * 2, f'a pinça não aproximou: {q}'
            nitida()
            tempos.append(time.time() - a)
            q = folha()
            v, p = cores(foto(f'cores-{n + 1}-perto'), q)
            if v < 1 or p > 12:
                ruins.append(f'página {n + 1} de perto: {v} cores vistas, até {p:.0f} de diferença')
            inteira()
            if n < 5:
                ponto(580, 520, 1.2)
        assert not ruins, '; '.join(ruins)
        return 'nítida de perto em ' + ', '.join(f'{t:.1f}' for t in tempos) + ' s, já com a demora do computador'

    @passo('leitura: de perto, a página vai junto com o dedo', 'leitura')
    def _():
        aproxima(40, 200)
        nitida()
        a = folha()
        dura = 520
        mexe((0, dura, DEDO, vai(300, 760, 60, -900)))
        r = rastro()
        d, fora, parou = atraso(r, 'cy', lambda t: a['cy'] - 900 * max(0, min(t, dura)) / 1000, 60, dura - 30)
        assert d < 34 and fora < 14 and parou < 70, f'{d} ms atrás do dedo, a {fora:.0f} pontos do caminho dele, parada até {parou} ms'
        fim = [v['cy'] for t, v in r]
        assert min(fim) < a['cy'] - 900 * dura / 1000 - 60, 'solta em movimento, a página parou na hora'
        n = len([1 for t, v in r if 0 <= t <= dura])
        foto('levada')
        return f'{d} ms atrás do dedo, {n} quadros em {dura} ms, a maior parada de {parou} ms'

    @passo('leitura: o embalo segue sozinho, e um toque o segura sem virar a página', 'leitura')
    def _():
        q = inteira()
        aproxima(40, 200)
        a = folha()
        mexe((0, 130, DEDO, vai(300, 300, 0, 2300)))
        r = rastro()
        solta = [v['cy'] for t, v in r if t >= 130][0]
        assert r[-1][1]['cy'] > solta + 120, f'andou só {r[-1][1]["cy"] - solta:.0f} depois de solta'
        mexe((0, 130, DEDO, vai(300, 800, 0, -2600)), (330, 390, DEDO, parado(500, 520)))
        r = rastro()
        t0 = [v['cy'] for t, v in r if t >= 350]
        assert max(t0) - min(t0) < 6, f'o toque não a segurou: andou {max(t0) - min(t0):.0f}'
        time.sleep(.5)
        b = folha()
        assert b['first'] == q['first'] and abs(b['z'] - a['z']) < .01, f'o toque fez outra coisa: {b}'

    @passo('leitura: a pinça segue os dois dedos, e quem fica continua a levar', 'leitura')
    def _():
        q = inteira()
        # Dois dedos que se afastam e andam para baixo; um sai, e o outro ainda anda.
        mexe((0, 500, POLEGAR, lambda t: (240 - 120 * t / 500, 480 + 100 * t / 500)), (30, 900, DEDO, lambda t: (360 + 120 * min(t, 470) / 470, 480 + 100 * min(t, 470) / 470 - 260 * max(0, t - 500) / 400)))
        r = rastro()
        z = [v['z'] for t, v in r]
        assert abs(max(z) / q['z'] / (360 / 120 * .9) - 1) < .35, f'de {q["z"]:.2f} para {max(z):.2f}'
        antes = [(t, v) for t, v in r if t < 60]
        cedo = [t for t, v in r if v['z'] > q['z'] * 1.01]
        assert cedo and cedo[0] < 120, f'a pinça só começou depois de {cedo[:1]} ms'
        pulos = max(abs(b['cy'] - a['cy']) for (t, a), (u, b) in zip(r, r[1:]) if 470 < t < 620)
        assert pulos < 45, f'pulou {pulos:.0f} quando um dedo saiu'
        y = [v['cy'] for t, v in r if 620 < t < 900]
        assert y[0] - y[-1] > 90, f'o dedo que ficou não a levou: {y[0] - y[-1]:.0f}'
        t, q = nitida()
        foto('pinca')
        return f'começou em {cedo[0]} ms; de {z[0]:.2f} para {max(z):.2f}'

    @passo('leitura: deitado, da largura da tela, uma página vem depois da outra', 'leitura')
    def _():
        inteira()
        gira(1)
        ponto(512, 300, 1)
        if not acha('Aparência', exato=True) and not acha('Aparência', exato=True):
            ponto(512, 300, 1)
        toca('Aparência', exato=True, depois=1)
        toca_rolando('Ajustar à largura', 4)
        tecla(4, 1)
        q = folha()
        if acha('Aparência', exato=True):
            ponto(512, 300, 1)
        q = folha()
        assert q['h'] * q['z'] > 1200, f'não ficou da largura da tela: {q}'
        # Voltando, ele chega pelo fim de cada página; avançando, pelo alto: é do alto da segunda que isto começa.
        while q['first'] > 0:
            ponto(20, 300, 1.2)
            q = folha()
        while q['first'] < 1:
            ponto(1004, 300, 1.2)
            q = folha()
        n = q['first']
        assert abs(q['cy'] - q['h'] * q['z'] / 2) < 3, f'a página não começou no alto: {q}'
        nitida()
        foto('largura')
        # Do alto até o fim, com o dedo; e mais um pouco.
        mexe((0, 160, DEDO, vai(500, 520, 0, -2400)))
        q = folha()
        for _ in range(8):  # Parada, falta tanto; e o dedo a leva justo até o fim, sem embalo.
            time.sleep(.4)
            antes, q = q, folha()
            falta = q['cy'] + q['h'] * q['z'] / 2 - 600
            if q['first'] != n or falta < 2:
                break
            if abs(q['cy'] - antes['cy']) < 1:
                d = min(380, falta)
                mexe((0, 620, DEDO, lambda t: (500, 520 - d * min(t, 300) / 300)))
        assert q['first'] == n and abs(q['cy'] + q['h'] * q['z'] / 2 - 600) < 3, f'era para estar no fim da mesma página: {q}'
        foto('largura-fim')
        mexe((0, 300, DEDO, vai(500, 480, 0, -700)))
        time.sleep(.8)
        q = folha()
        assert q['first'] == n + 1, f'puxar no fim não trouxe a próxima: {q}'
        assert abs(q['cy'] - q['h'] * q['z'] / 2) < 3, f'a próxima não começou no alto: {q}'
        foto('largura-proxima')
        mexe((0, 300, DEDO, vai(500, 120, 0, 700)))
        time.sleep(.8)
        q = folha()
        assert q['first'] == n and abs(q['cy'] + q['h'] * q['z'] / 2 - 600) < 3, f'puxar no alto não trouxe o fim da anterior: {q}'
        foto('largura-anterior')
        gira(0)
        sem_queda()

    @passo('leitura: a luz quente e o brilho da página, sem pintar tudo duas vezes', 'leitura')
    def _():
        from PIL import Image
        gira(0)
        time.sleep(1.5)
        nitida()
        a = Image.open(foto('luz-antes')).convert('RGB')
        ponto(300, 520, 1)
        if not acha('Aparência', exato=True):
            ponto(300, 520, 1)
        toca('Aparência', exato=True, depois=1)
        p = espera('Luz quente')
        foto('luz-folha')
        x = [e for e in tela().iter('node') if (e.get('content-desc') or '').startswith('Luz quente')]
        assert x, textos()[:20]
        x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', x[-1].get('bounds')))
        ponto(x1 + (x2 - x1) * 85 // 100, (y1 + y2) // 2, 1)
        tecla(4, 1)
        if acha('Aparência', exato=True):
            ponto(300, 520, 1)
        nitida()
        b = Image.open(foto('luz-quente')).convert('RGB')
        from PIL import ImageStat
        m, n = ImageStat.Stat(a).mean, ImageStat.Stat(b).mean
        assert abs(n[0] - m[0]) < 8 and n[2] < m[2] * .75, f'a luz não esquentou: de {m} para {n}'
        return f'azul de {m[2]:.0f} para {n[2]:.0f}'

    @passo('leitura: quem já estava aqui fica sabendo do que mudou', 'leitura')
    def _():
        fecha()
        f = f'/data/data/{PKG}/shared_prefs/prefs.xml'
        x = sh(f'cat {f}')
        assert '<int name="novidade" value="190"' in x, x[-900:]
        open('/tmp/prefs.xml', 'w').write(x.replace('<int name="novidade" value="190"', '<int name="novidade" value="170"'))
        adb('push', '/tmp/prefs.xml', '/data/local/tmp/prefs.xml')
        sh(f'cat /data/local/tmp/prefs.xml > {f}')
        abre()
        espera('Novo: tudo vai junto com o seu dedo', 15, exato=True)
        time.sleep(1.1)
        foto('novidade-dedo')
        toca('Depois', exato=True, depois=1)
        for x in ('Novo: um controle montado por você',):  # As novidades seguintes, uma em cada vez.
            fecha()
            abre()
            espera(x, 15, exato=True)
            toca('Depois', exato=True, depois=1)
        fecha()
        abre()
        time.sleep(3)
        assert not acha('Novo: '), textos()[:12]
        fecha()
