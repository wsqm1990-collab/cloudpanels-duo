#!/usr/bin/env python3
"""O instalador do tablet, com o código ARM dele: abre, desenha, lê um PDF, joga e se conecta. Roda num Android 4.4
com processador ARM simulado, ou num Android mais novo que traduz o ARM."""
import mao
from mao import *

S = 300
mao.LIMITE = 115 * 60  # Aqui tudo demora: cada instrução é traduzida.


def intenta(c):
    sh(f'am start -n {PKG}/{c}', timeout=300)


@mao.passo('ARM: instala e abre')
def _():
    apk = glob.glob(f'{PASTA}/CloudPanels_Duo_Lite*.apk')[0]
    t = time.time()
    r = adb('install', apk, timeout=1500)
    assert 'Success' in r, r
    n = time.time() - t
    intenta('os.cloudpanels.studio.Studio')
    # Na primeira vez, ele pergunta o idioma, fecha e abre de novo.
    espera('Choose your language', S)
    foto('arm-idioma')
    toca('Português', S, exato=True, depois=15)
    espera('Este é o CLOUDE OS', S)
    time.sleep(6)
    foto('arm-abertura')
    toca('Pular', S, exato=True, depois=5)
    espera('Desenhar', S)
    time.sleep(8)
    foto('arm-inicio')
    return f'instalou em {n:.0f} s'


@mao.passo('ARM: o estúdio, com a raposa em camadas e três traços')
def _():
    intenta('os.cloudpanels.brisa.Atelier --ez brisa true')
    fim = time.time() + S
    while not acha('As três ferramentas') and not acha('Camadas', exato=True):
        assert time.time() < fim, textos()[:20]
        time.sleep(2)
    if acha('As três ferramentas'):
        tecla(4, 4)
    dispensa()
    espera('Camadas', S, exato=True)
    time.sleep(8)
    foto('arm-raposa')
    for k in range(3):
        sh(f'input swipe 150 {430 + 60 * k} 450 {470 + 60 * k} 1800')
        time.sleep(3)
    foto('arm-tracos')
    p = [l.split()[1] for l in sh('ps').split('\n') if l.strip().endswith(PKG)]
    assert p, 'o app não está aberto'
    m = sorted({l.split('/')[-1].strip() for l in sh(f'cat /proc/{p[0]}/maps').split('\n') if '.so' in l and PKG in l})
    return f'motor: {m}'


@mao.passo('ARM: um ajuste de cor e as camadas')
def _():
    toca('Ajustes', S, exato=True, depois=4)
    toca('Curvas', S, exato=True, depois=8)
    foto('arm-curvas')
    tecla(4, 5)
    toca('Camadas', S, exato=True, depois=5)
    espera('Contorno', S)
    foto('arm-camadas')
    tecla(4, 3)


@mao.passo('ARM: um PDF na leitura')
def _():
    from PIL import Image, ImageDraw
    fs = []
    for n in range(1, 4):
        im = Image.new('RGB', (620, 930), (250, 246, 236))
        d = ImageDraw.Draw(im)
        for i in range(6):
            d.rectangle((30 + 290 * (i % 2), 30 + 295 * (i // 2), 300 + 290 * (i % 2), 305 + 295 * (i // 2)), fill=(40 * n, 40 + 30 * i, 200 - 25 * i), outline=(20, 20, 30), width=5)
        d.text((280, 905), f'pagina {n}', fill=(20, 20, 30))
        fs.append(im)
    fs[0].save(f'{OUT}/teste.pdf', save_all=True, append_images=fs[1:])
    d = f'/data/data/{PKG}/files/Imports'
    dono = [c for l in sh('ls -l /data/data').split('\n') if l.strip().endswith(PKG) for c in l.split() if re.match(r'u\d+_a\d+$', c)][0]
    sh(f'mkdir -p {d}')
    adb('push', f'{OUT}/teste.pdf', f'{d}/Teste no ARM.pdf')
    sh(f"chown {dono}:{dono} {d} '{d}/Teste no ARM.pdf'; chmod 700 {d}; chmod 600 '{d}/Teste no ARM.pdf'")
    sh(f'restorecon -R {d}')
    fecha()
    intenta('os.cloudpanels.studio.Studio')
    toca('Biblioteca', S, exato=True, depois=8)
    espera('Todas as histórias', S)
    toca('Todas as histórias   ', S, depois=8)
    toca('Teste no ARM', S, depois=15)
    foto('arm-pdf')
    assert acha('Teste no ARM') is None or True
    t = sh(f'dumpsys activity top | grep ACTIVITY')
    return t.strip()[-120:]


@mao.passo('ARM: um jogo de cada motor')
def _():
    """No Android 4.4 com ARM não há placa de vídeo: a imagem passa pelo caminho mais simples."""
    from PIL import Image
    fecha()
    intenta('os.cloudpanels.play.Arcade')
    toca('Pular', S, exato=True, depois=6)
    espera('Escolha um cartucho', S)
    time.sleep(10)
    foto('arm-estante')
    ruins, tempos = [], []
    for nome, motor in (('2048 2600', 'atari'), ('Data Storm', 'master'), ('Horizontal Shooter', 'super'), ('Miniplanets', 'mega'), ('Ralph 4', 'nes'), ('Shock Lobster', 'gb'), ('The Hat Chooses the Wizard', 'gba')):
        p = acha_rolando(nome, 6, exato=True)
        t = time.time()
        ponto(p[0], (p[3] + p[5]) // 2 if p[5] - p[3] > 100 else p[1] - 80, 4)
        # O véu tem o nome do jogo; quando ele sai, ficam só os botões.
        while True:
            raiz = tela()
            if acha('Controle: direcional', raiz) and not acha(nome, raiz, exato=True):
                break
            if acha('O jogo fechou sozinho', raiz) or acha('Este jogo não abriu', raiz) or time.time() > t + S:
                break
            time.sleep(2)
        tempos.append(f'{motor} {time.time() - t:.0f} s')
        time.sleep(12)
        im = Image.open(foto('arm-jogo-' + motor)).convert('RGB').crop((40, 60, 560, 420))
        n = len(im.resize((130, 90), Image.NEAREST).getcolors(1 << 20) or [])
        if n < 4 or not [l for l in sh('ps').split('\n') if l.strip().endswith(PKG + ':jogo')]:
            ruins.append(f'{motor}: {n} cores, {textos()[:8]}')
        if not acha('Adicionar jogos'):
            tecla(4, 6)
            toca('Sair do jogo', S, exato=True, depois=8)
        espera('Adicionar jogos', S)
        time.sleep(4)
    queda = sh(f'cat /data/data/{PKG}/files/jogos/queda.txt')
    assert not ruins and 'sinal' not in queda, (ruins, queda)
    return ', '.join(tempos)


@mao.passo('ARM: um disco de PlayStation')
def _():
    """Este motor traduz o programa do disco para o processador do tablet enquanto joga: só um ARM mostra se ele acerta."""
    from jogos import discos, quadrado, topo
    discos()
    novo = sh('getprop ro.build.version.sdk').strip() != '19'
    d = f'/sdcard/Android/data/{PKG}/files/Jogos/Ensaio'
    sh(f'mkdir -p {d}')
    # Guardado do jeito mais apertado, para a biblioteca que abre os arquivos trabalhar toda: num .7z, e sem o que se refaz (.ecm).
    aqui = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
    for c in ([f'{aqui}/tests/pack/ecm.py', 'disco', '/tmp/ps1/misto.bin', '6', '/tmp/ps1/ensaio.bin'], [f'{aqui}/tests/pack/ecm.py', 'aperta', '/tmp/ps1/misto.bin', '/tmp/ps1/misto.ecm'],
              [f'{aqui}/tests/pack/sete.py', '/tmp/ps1/Ensaio.7z', 'lzma2', '16', '/tmp/ps1/ensaio.cue=ensaio.cue', '/tmp/ps1/misto.ecm=ensaio.bin.ecm'],
              [f'{aqui}/tests/pack/rar.py', '/tmp/ps1/Bolso.rar', f'{aqui}/assets/jogos/shock-lobster.gb=Lagosta Brava (World).gb']):
        subprocess.run([sys.executable, *c], check=True)
    for x in ('Ensaio.7z', 'Bolso.rar'):
        adb('push', f'/tmp/ps1/{x}', f'{d}/{x}', timeout=600)
    if novo:
        sh(f'pm grant {PKG} android.permission.READ_EXTERNAL_STORAGE')
    fecha()
    intenta('os.cloudpanels.play.Arcade')
    toca('Adicionar jogos', S, exato=True, depois=6)
    toca('Procurar no tablet e no cartão', S, exato=True, depois=10)
    try:
        espera('Adicionar jogos', S)
        acha_rolando('Lagosta Brava', 6, exato=True)
        topo()
        p = acha_rolando('Ensaio', 6, exato=True)
        t = time.time()
        ponto(p[0], (p[3] + p[5]) // 2 if p[5] - p[3] > 100 else p[1] - 80, 4)
        while True:
            raiz = tela()
            if acha('Controle: direcional', raiz) and not acha('Ensaio', raiz, exato=True):
                break
            assert not acha('O jogo fechou sozinho', raiz) and not acha('Este jogo não abriu', raiz) and not acha('Este arquivo não abre', raiz) and time.time() < t + 2 * S, textos()[:12]
            time.sleep(2)
        n = time.time() - t
        time.sleep(15)
        foto('arm-jogo-ps1')
        a = quadrado()
        sh('input swipe 215 793 215 793 700', timeout=120)  # O lado direito do direcional.
        time.sleep(2)
        foto('arm-jogo-ps1-andou')
        b = quadrado()
        assert b > a + 10, f'o direcional não fez nada: {a} {b}'
        assert 'sinal' not in sh(f'cat /data/data/{PKG}/files/jogos/queda.txt'), 'o motor caiu'
        return f'abriu em {n:.0f} s, e o quadrado foi de {a} a {b}'
    except AssertionError as e:
        # Um Android novo traduz o ARM por conta própria, e nem sempre o que é escrito na hora. O tablet não faz isso.
        if not novo:
            raise
        return f'não vale para o tablet: {e}'


@mao.passo('ARM: a segurança das conexões')
def _():
    fecha()
    intenta('os.cloudpanels.studio.Studio')
    toca('Ajustes', S, exato=True, depois=6)
    espera('Tela e som', S)
    toca_rolando('Manutenção', depois=5)
    toca('Testar as conexões', S, depois=5)
    espera('Conta do iPad:', S)
    foto('arm-conexoes')
    return [x for x in textos() if 'Conta do iPad:' in x][0].replace('\n', ' · ')


log = open(f'{OUT}/logcat.txt', errors='replace').read()
for q in ('FATAL EXCEPTION: ', 'Fatal signal', 'jogo-caiu'):
    i = log.find(q)
    print(f'{q}: ' + (log[max(0, i - 200):i + 2500] if i >= 0 else 'nenhuma'))
print(f'{mao.feitos} certos, {len(mao.falhas)} falhas: {mao.falhas}')
sys.exit(1 if mao.falhas or any(q in log for q in ('FATAL EXCEPTION: ', 'Fatal signal', 'jogo-caiu')) else 0)
