#!/usr/bin/env python3
"""As mãos e os olhos dos testes: tocar, escrever, ler a tela e fotografar o emulador."""
import glob, json, math, os, re, subprocess, sys, time, traceback, urllib.request
import xml.etree.ElementTree as ET
import fala

PASTA, OUT = sys.argv[1], sys.argv[2]
PKG = 'os.cloudpanels.duo.lite'
falhas, feitos, linhas = [], 0, []
so = os.environ.get('SO', '')  # SO=desenho,rede roda só estes blocos
LENTO = float(os.environ.get('LENTO', '1'))  # Num emulador que traduz ARM, tudo demora mais: LENTO=2.5
if LENTO != 1:
    _dorme = time.sleep
    time.sleep = lambda s: _dorme(s * LENTO)


def adb(*a, check=False, timeout=60):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=timeout * LENTO)
    if check and r.returncode:
        raise RuntimeError(r.stdout.decode(errors='replace') + r.stderr.decode(errors='replace'))
    return r.stdout.decode(errors='replace').replace('\r', '')


def sh(c, **k):
    # O Android simulado reclama de uma biblioteca dele mesmo em alguns comandos: não é resposta.
    return '\n'.join(l for l in adb('shell', c, **k).split('\n') if 'has text relocations' not in l)


def mesa(**q):
    r = urllib.request.Request('http://127.0.0.1:8765/mesa', json.dumps(q).encode(), method='POST')
    return json.loads(urllib.request.urlopen(r, timeout=20).read())


n_foto = 0


# O que os botões da tela dizem de si a quem a ouve, com o jogo aberto, também nos idiomas em que o começo da frase fica como está.
JOGO = re.compile(r'(Controle|Controller|Manette|Mando) ?: ')


def foto(nome):
    global n_foto
    n_foto += 1
    f = f'{OUT}/{n_foto:02d}-{nome}.png'
    sh('screencap -p /data/local/tmp/f.png')
    adb('pull', '/data/local/tmp/f.png', f)
    confere(os.path.basename(f))
    return f


def rajada(comando, n, quando=''):
    """Faz, e fotografa sem parar: para ver o que dura um terço de segundo. quando: só depois que este processo nascer."""
    import shutil, struct, tempfile
    from PIL import Image
    la, aqui, r = '/data/local/tmp/rajada', tempfile.mkdtemp(), []
    sh(f'rm -r {la}; mkdir {la}')
    espera_ = f'j=0; until ps | grep -q {quando} || [ $j -gt 200 ]; do j=$((j+1)); done; ' if quando else ''
    sh(f'({comando}) & {espera_}i=100; while [ $i -lt {100 + n} ]; do screencap {la}/$i; i=$((i+1)); done', timeout=120)
    adb('pull', la, aqui, timeout=120)
    for f in sorted(glob.glob(f'{aqui}/**/1*', recursive=True)):
        b = open(f, 'rb').read()
        w, h = struct.unpack('<2I', b[:8])
        if len(b) >= 12 + w * h * 4:
            r.append(Image.frombuffer('RGBA', (w, h), b[12:12 + w * h * 4], 'raw', 'RGBA', 0, 1).convert('RGB'))
    sh(f'rm -r {la}')
    shutil.rmtree(aqui)
    return r


def confere(f):
    """Em cada foto: nenhuma frase cortada e, noutro idioma, nenhuma que tenha ficado em português."""
    m = re.search(r'data="(.*)"', sh('am broadcast -a duo.cabe'), re.S)
    cortes = [x for x in (m.group(1) if m else '').split('|') if x]
    fora = fala.sobrou([v.visto if isinstance(v, fala.Dito) else v for v in textos_ja()])
    for nome, lista in (('cortes', cortes), ('sobrou', fora)):
        if lista:
            with open(f'{OUT}/{nome}.txt', 'a') as g:
                g.write(f + ''.join('\n    ' + x for x in lista) + '\n')


def tela():
    for _ in range(5):
        sh('rm -f /data/local/tmp/u.xml; uiautomator dump /data/local/tmp/u.xml')
        x = sh('cat /data/local/tmp/u.xml')
        i = x.find('<hierarchy')
        if i >= 0:
            try:
                r = ET.fromstring(x[i:x.rindex('>') + 1])
                if fala.IDIOMA != 'pt':
                    for e in r.iter('node'):
                        for k in ('text', 'content-desc'):
                            if e.get(k):
                                e.set(k, fala.dito(e.get(k)))
                return r
            except ET.ParseError:
                pass
        time.sleep(.6)
    return ET.fromstring('<hierarchy/>')


def acha(alvo, raiz=None, exato=False):
    raiz = tela() if raiz is None else raiz
    for e in raiz.iter('node'):
        for k in ('text', 'content-desc'):
            v = e.get(k) or ''
            if (v == alvo) if exato else (alvo.lower() in v.lower()):
                x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
                if x2 > x1 and y2 > y1:
                    return ((x1 + x2) // 2, (y1 + y2) // 2, x1, y1, x2, y2, v)
    return None


def espera(alvo, s=20, exato=False):
    fim = time.time() + s * LENTO
    while True:
        p = acha(alvo, exato=exato)
        if p:
            return p
        if time.time() > fim:
            raise AssertionError(f'não apareceu: {alvo!r}. Na tela: {textos()[:22]}')
        time.sleep(.4)


def textos():
    return [v for e in tela().iter('node') for v in (e.get('text'), e.get('content-desc')) if v]


def textos_ja():
    """O mesmo, perguntado ao próprio app: serve para uma tela que não para de mudar, como a de uma contagem."""
    x = sh('am broadcast -a duo.textos')
    m = re.search(r'data="(.*)"', x, re.S)
    return [fala.dito(v) for v in (m.group(1) if m else '').split('|') if v]


def toca(alvo, s=20, exato=False, depois=.6):
    p = espera(alvo, s, exato)
    sh(f'input tap {p[0]} {p[1]}')
    time.sleep(depois)
    return p


def ponto(x, y, depois=.5):
    sh(f'input tap {x} {y}')
    time.sleep(depois)


def segura(alvo, s=20):
    p = espera(alvo, s)
    sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
    time.sleep(.8)
    return p


def tecla(k, depois=.6):
    sh(f'input keyevent {k}')
    time.sleep(depois)


def escreve(t):
    sh("input text '" + t.replace(' ', '%s') + "'")
    time.sleep(.4)


def abre():
    sh(f'am start -W -n {PKG}/os.cloudpanels.studio.Studio')
    time.sleep(1)


def fecha():
    sh(f'am force-stop {PKG}')
    time.sleep(.6)


def prefere(arquivo, **novo):
    """Muda o que está guardado, com o app fechado: o caminho até um lugar do app sem passar pelas telas. None: tira."""
    f = f'/data/data/{PKG}/shared_prefs/{arquivo}.xml'
    x = sh(f'cat {f}')
    novo_ = '<map' not in x
    x = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n</map>\n" if novo_ else x.replace('<map />', '<map>\n</map>')
    for k, v in novo.items():
        k = k.replace('_', '-')
        x = re.sub(rf'\s*<string name="{re.escape(k)}">[^<]*</string>|\s*<(?:int|boolean|long|float) name="{re.escape(k)}"[^>]*/>', '', x)
        if v is not None:
            n = f'<string name="{k}">{v}</string>' if isinstance(v, str) else f'<boolean name="{k}" value="{str(v).lower()}" />' if isinstance(v, bool) else f'<int name="{k}" value="{v}" />'
            x = x.replace('</map>', f'    {n}\n</map>')
    with open('/tmp/prefere.xml', 'w') as o:
        o.write(x)
    adb('push', '/tmp/prefere.xml', '/data/local/tmp/prefere.xml')
    sh(f'cat /data/local/tmp/prefere.xml > {f}')  # Assim o arquivo continua sendo do app.
    if novo_:
        dono = sh(f'ls -l -d /data/data/{PKG}').split()[1:3]
        sh(f'chown {dono[0]}.{dono[1]} {f}; chmod 660 {f}')


def derruba():
    """O app some de repente, como quando o motor de desenho falha ou a memória acaba."""
    for l in sh('ps').split('\n'):
        c = l.split()
        if c and c[-1] == PKG:
            sh('kill -9 ' + c[1])
    time.sleep(1.5)


def gira(n):
    """0: em pé. 1: deitado."""
    sh('content insert --uri content://settings/system --bind name:s:accelerometer_rotation --bind value:i:0')
    sh(f'content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:{n}')
    time.sleep(2.5)


def dispensa():
    """O convite para treinar os gestos, que aparece uma vez no estúdio."""
    if acha('Treine os gestos com os dedos'):
        toca('Depois', exato=True, depois=.8)


def frente():
    return sh('dumpsys window windows | grep mCurrentFocus').strip()


def religa():
    """O Android recomeça como ao ligar o tablet, e ninguém abre app nenhum."""
    sh('setprop sys.boot_completed 0; stop; sleep 2; start')
    fim = time.time() + 150
    while sh('getprop sys.boot_completed').strip() != '1':
        assert time.time() < fim, 'o Android não voltou'
        time.sleep(2)
    time.sleep(5)


COMECO, LIMITE = time.time(), 40 * 60 * LENTO


def passo(nome, bloco=''):
    def d(f):
        global feitos
        if so and bloco and bloco not in so.split(','):
            return f
        # Para olhar de novo só uma parte: SO_PASSOS diz os nomes.
        if os.environ.get('SO_PASSOS') and not re.search(os.environ['SO_PASSOS'], nome):
            return f
        if time.time() - COMECO > LIMITE:
            falhas.append(nome)
            linhas.append(f'SEM TEMPO {nome}')
            return f
        t = time.time()
        try:
            extra = f()
            feitos += 1
            linha = f'ok    {nome}' + (f' · {extra}' if extra else '') + f'  [{time.time() - t:.0f} s]'
        except Exception as e:
            falhas.append(nome)
            linha = f'FALHA {nome} - {type(e).__name__}: {str(e)[:900]}'
            try:
                foto('FALHA-' + re.sub(r'\W+', '-', nome)[:40])
            except Exception:
                pass
            if not isinstance(e, AssertionError):
                traceback.print_exc()
        print(linha, flush=True)
        linhas.append(linha)
        open(f'{OUT}/roteiro.txt', 'w').write('\n'.join(linhas) + '\n')
        return f
    return d


def dedos(*passos, topo=False):
    """Cada passo: (ms, ação, índice, [(id, x, y, largura)…]). topo: na janela que está por cima, e não na tela."""
    mais = ' --ez topo true' if topo else ''
    p = ';'.join(f"{ms},{a},{i}," + '/'.join(f'{q}:{x}:{y}:{w}' for q, x, y, w in fs) for ms, a, i, fs in passos)
    if len(p) < 3000:
        sh(f"am broadcast -a duo.toque --es p '{p}'{mais}")
    else:  # O adb deste Android não aceita um comando tão comprido.
        with open('/tmp/filme.txt', 'w') as f:
            f.write(p)
        adb('push', '/tmp/filme.txt', '/data/local/tmp/filme.txt')
        sh('chmod 666 /data/local/tmp/filme.txt; am broadcast -a duo.toque --es f /data/local/tmp/filme.txt' + mais)
    time.sleep(passos[-1][0] / 1000 + .7)


def mexe(*quem, ritmo=14):
    """Dedos como os de verdade: cada um encosta fino e se espalha em alguns centésimos de segundo.
    Cada um: (quando chega, quando sai, largura, por onde anda a partir da chegada), em milissegundos."""
    p, agora, foi = [], [], set()

    def estes(t):
        r = []
        for i in agora:
            chega, sai, w, onde = quem[i]
            x, y = onde(max(0, min(t, sai) - chega))
            r.append((i, round(x, 1), round(y, 1), round(w * (1 - .65 * math.exp(-(t - chega) / 25)), 1)))
        return r

    for t in range(0, max(q[1] for q in quem) + 2 * ritmo, ritmo):
        for i, q in enumerate(quem):
            if q[0] <= t < q[1] and i not in agora:
                agora = sorted(agora + [i])
                p.append((t, 'D' if len(agora) == 1 else 'P', agora.index(i), estes(t)))
        if agora:
            p.append((t + 1, 'M', 0, estes(t + 1)))
        for i, q in enumerate(quem):
            if i in agora and q[1] <= t:
                p.append((t + 2, 'U' if len(agora) == 1 else 'L', agora.index(i), estes(t + 1)))
                agora = [k for k in agora if k != i]
    dedos(*p)


def parado(x, y):
    return lambda t: (x, y)


def vai(x, y, vx, vy, espera_ms=0):
    """Fica um pouco e anda: vx e vy em pontos por segundo."""
    return lambda t: (x + vx * max(0, t - espera_ms) / 1000, y + vy * max(0, t - espera_ms) / 1000)


def folha():
    """O que a folha diz de si, na versão de ensaio: aproximação, giro e o que mais ela tiver."""
    m = re.search(r'data="([^"]*)"', sh('am broadcast -a duo.folha'))
    assert m, 'a folha não respondeu'
    return {k: float(v) for k, v in (q.split('=') for q in m.group(1).split(';') if q)}


def rastro():
    """Por onde a folha andou durante o último gesto: (ms, {z, cx, cy, …}) a cada quadro."""
    m = re.search(r'data="([^"]*)"', sh('am broadcast -a duo.rastro'))
    assert m and m.group(1), 'a folha não deixou rastro'
    nomes, r = ('z', 'cx', 'cy', 'slide', 'zoom', 'turn', 'ox', 'oy'), []
    for q in m.group(1).split():
        t, v = q.split(':')
        r.append((int(t), {n: float(x) for n, x in zip(nomes, v.split(',')) if x != '-'}))
    return r


def atraso(r, qual, onde, de, ate):
    """Quantos milissegundos a folha anda atrás do dedo: a diferença de tempo em que os dois caminhos mais se parecem.
    onde(t): o que ela devia marcar com o dedo naquele momento. Também o maior tempo sem ela sair do lugar."""
    p = [(t, v[qual]) for t, v in r if de <= t <= ate]
    assert len(p) > 5, f'só {len(p)} quadros'
    melhor = min(range(-20, 260), key=lambda d: sum((v - onde(t - d)) ** 2 for t, v in p))
    fora = (sum((v - onde(t - melhor)) ** 2 for t, v in p) / len(p)) ** .5
    parou, ultimo = 0, p[0]
    for t, v in p[1:]:
        if abs(v - ultimo[1]) > .4:
            parou = max(parou, t - ultimo[0])
            ultimo = (t, v)
    return melhor, fora, parou


def tinta(f, caixa, escuro=110):
    """Quantos pontos escuros há numa parte da foto."""
    from PIL import Image
    im = Image.open(f).convert('L').crop(caixa)
    return sum(1 for v in im.getdata() if v < escuro)


def pagina():
    """A página que o leitor diz estar mostrando, pelos controles."""
    for _ in range(3):  # Se um balão estiver perto, o primeiro toque só o devolve ao lugar.
        if acha('Marcar', exato=True):
            break
        ponto(300, 800, .9)
    m = None
    t = textos()
    for x in t:
        m = m or re.fullmatch(r'(\d+) / (\d+|…)', x)
    assert m, f'sem número de página: {t[:20]}'
    ponto(300, 800, .9)
    return int(m.group(1)), m.group(2)


def aberta(minha, s=40):
    """Espera o leitor chegar na página."""
    fim = time.time() + s
    while True:
        try:
            if pagina()[0] == minha:
                return
        except AssertionError:
            pass
        assert time.time() < fim, f'não chegou à página {minha}: {textos()[:20]}'
        time.sleep(1)


def toca_ultimo(alvo, depois=.6):
    """O mesmo nome pode estar no título e num botão: toca no que está mais embaixo."""
    melhor = None
    for e in tela().iter('node'):
        if alvo in ((e.get('text') or ''), (e.get('content-desc') or '')):
            x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
            if melhor is None or y1 > melhor[1]:
                melhor = ((x1 + x2) // 2, (y1 + y2) // 2)
    assert melhor, f'não achei {alvo!r}: {textos()[:20]}'
    ponto(*melhor, depois)


def rola(vezes=1):
    for _ in range(vezes):
        sh('input swipe 300 850 300 330 260')
        time.sleep(.7)


def acha_rolando(alvo, vezes=5, exato=False):
    antes, i = None, 0
    while i <= vezes:
        raiz = tela()
        p = acha(alvo, raiz, exato=exato)
        if p and (p[1] < 940 or p[1] == antes and p[1] < 1010):  # Já não rola mais: é ali mesmo.
            return p
        antes = p and p[1]
        # O menu de um jogo só tem a metade de baixo da tela: rolar tudo de uma vez passaria por cima de alguma coisa.
        if any(e.get('scrollable') == 'true' and int(re.findall(r'-?\d+', e.get('bounds'))[1]) > 300 for e in raiz.iter('node')):
            sh('input swipe 300 900 300 660 500')
            time.sleep(.7)
            i += .34
        else:
            rola()
            i += 1
    raise AssertionError(f'não achei rolando: {alvo!r}. Na tela: {textos()[:30]}')


def toca_rolando(alvo, vezes=5, exato=False, depois=.6):
    p = acha_rolando(alvo, vezes, exato)
    sh(f'input tap {p[0]} {p[1]}')
    time.sleep(depois)
    return p


_alfabeto = {}


def letras(texto, x, y, alto=30):
    """Os traços de uma linha escrita à mão, letra de forma, um pouco tremida. y: a linha em que se escreve."""
    import random
    if not _alfabeto:
        _alfabeto.update(json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'alfabeto.json'), encoding='utf-8')))
    r, sorte = [], random.Random(len(texto) * 7 + int(y))
    for l in texto:
        if l == ' ':
            x += alto * .75
            continue
        t = _alfabeto.get(l) or _alfabeto.get(l.lower())
        if not t:
            continue
        sobe, cresce = sorte.uniform(-1.5, 1.5), sorte.uniform(.94, 1.06)
        for s in t:
            r.append([(x + (px + .16 * py) * alto * cresce, y - py * alto * cresce + sobe) for px, py in s])
        x += (max(p[0] for s in t for p in s) + .3) * alto
    return r


def escreve_a_mao(texto, x, y, alto=30, largura=22):
    """Escreve com a caneta, letra por letra, no ritmo de uma mão depressa."""
    lote, t = [], 0
    for s in letras(texto, x, y, alto):
        lote.append((t, 'D', 0, [(0, round(s[0][0], 1), round(s[0][1], 1), round(largura * .5))]))
        for q in s[1:]:
            t += 8
            lote.append((t, 'M', 0, [(0, round(q[0], 1), round(q[1], 1), largura)]))
        t += 8
        lote.append((t, 'U', 0, [(0, round(s[-1][0], 1), round(s[-1][1], 1), largura)]))
        t += 45
    dedos(*lote)
