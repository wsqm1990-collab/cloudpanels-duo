#!/usr/bin/env python3
"""Roteiro do emulador: usa o app como o Walter usaria, confere e fotografa cada tela."""
import json, os, re, subprocess, sys, time, urllib.request
import xml.etree.ElementTree as ET

APK, OUT = sys.argv[1], sys.argv[2]
PKG = 'os.cloudpanels.duo.lite'
falhas, feitos = [], 0


def adb(*a, bin=False, check=False, timeout=60):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=timeout)
    if check and r.returncode:
        raise RuntimeError(r.stdout.decode(errors='replace') + r.stderr.decode(errors='replace'))
    return r.stdout if bin else r.stdout.decode(errors='replace').replace('\r', '')


def sh(c, **k):
    return adb('shell', c, **k)


def mesa(**q):
    r = urllib.request.Request('http://127.0.0.1:8765/mesa', json.dumps(q).encode(), method='POST')
    return json.loads(urllib.request.urlopen(r, timeout=20).read())


n_foto = 0


def foto(nome):
    global n_foto
    n_foto += 1
    sh('screencap -p /sdcard/f.png')
    adb('pull', '/sdcard/f.png', f'{OUT}/{n_foto:02d}-{nome}.png')


def tela():
    for _ in range(4):
        sh('uiautomator dump /sdcard/u.xml')
        x = adb('exec-out', 'cat', '/sdcard/u.xml') if False else sh('cat /sdcard/u.xml')
        i = x.find('<hierarchy')
        if i >= 0:
            try:
                return ET.fromstring(x[i:x.rindex('>') + 1])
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
                x1, y1, x2, y2 = map(int, re.findall(r'\d+', e.get('bounds')))
                if x2 > x1 and y2 > y1:
                    return ((x1 + x2) // 2, (y1 + y2) // 2, x1, y1, x2, y2)
    return None


def espera(alvo, s=20, exato=False):
    fim = time.time() + s
    while True:
        p = acha(alvo, exato=exato)
        if p:
            return p
        if time.time() > fim:
            raise AssertionError(f'não apareceu: {alvo!r}. Na tela: {textos()[:18]}')
        time.sleep(.5)


def textos():
    return [v for e in tela().iter('node') for v in (e.get('text'), e.get('content-desc')) if v]


def toca(alvo, s=20, exato=False):
    p = espera(alvo, s, exato)
    sh(f'input tap {p[0]} {p[1]}')
    time.sleep(.7)
    return p


def segura(alvo, s=20):
    p = espera(alvo, s)
    sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
    time.sleep(.7)
    return p


def tecla(k, espera_s=.7):
    sh(f'input keyevent {k}')
    time.sleep(espera_s)


def passo(nome):
    def d(f):
        global feitos
        try:
            f()
            feitos += 1
            print('ok   ', nome, flush=True)
        except Exception as e:
            falhas.append(nome)
            print('FALHA', nome, '-', str(e)[:600], flush=True)
            try:
                foto('FALHA-' + re.sub(r'\W+', '-', nome)[:40])
            except Exception:
                pass
        return f
    return d


def main():
    print(adb('install', '-r', APK, timeout=180))

    @passo('abre')
    def _():
        sh(f'am start -W -n {PKG}/os.cloudpanels.studio.Studio')
        espera('Ler')
        foto('primeira-abertura')

    print(f'{feitos} certos, {len(falhas)} falhas: {falhas}')
    open(f'{OUT}/roteiro.txt', 'w').write(f'{feitos} certos, {len(falhas)} falhas: {falhas}\n')
    sys.exit(1 if falhas else 0)


main()
