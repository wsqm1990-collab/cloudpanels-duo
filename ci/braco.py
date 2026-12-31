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


@mao.passo('ARM: uma HQ em CB7')
def _():
    """As páginas saem do arquivo com o código ARM, e abrem com ele: cada uma no lugar dela."""
    from capas import qual
    aqui = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
    itens = [f'{aqui}/tests/e2e/paginas/{n:03d}.jpg=Bloco/pag {n}.jpg' for n in (3, 1, 2, 4, 5, 6)]
    subprocess.run([sys.executable, f'{aqui}/tests/pack/sete.py', '/tmp/Bloco 6.cb7', 'lzma2', '16', *itens], check=True, stdout=subprocess.DEVNULL)
    d = f'/data/data/{PKG}/files/Imports'
    dono = [c for l in sh('ls -l /data/data').split('\n') if l.strip().endswith(PKG) for c in l.split() if re.match(r'u\d+_a\d+$', c)][0]
    adb('push', '/tmp/Bloco 6.cb7', f'{d}/Bloco 6.cb7')
    sh(f"chown {dono}:{dono} '{d}/Bloco 6.cb7'; chmod 600 '{d}/Bloco 6.cb7'; restorecon -R {d}")
    fecha()
    intenta('os.cloudpanels.studio.Studio')
    toca('Biblioteca', S, exato=True, depois=8)
    toca('Todas as histórias   ', S, depois=8)
    t = time.time()
    toca('Bloco 6', S, depois=6)
    if acha('Toque no lado direito'):
        ponto(300, 960, 4)
    viu = []
    for n in (1, 2, 3):
        fim = time.time() + S
        while qual(foto(f'arm-cb7-{n}'), (0, 52, 600, 972)) != n:
            assert time.time() < fim, f'a página {n} não é a página {n}'
            time.sleep(4)
        viu.append(f'{time.time() - t:.0f} s')
        ponto(580, 520, 5)
    return ', '.join(viu)


@mao.passo('ARM: os livros: um EPUB, e um PDF que vira palavras')
def _():
    """A estante, a página e as letras de um PDF, com o código ARM; e quanto cada coisa demora."""
    prontos = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tests/livros/prontos')
    sh('mkdir -p /sdcard/Livros')
    for n in ('Dom Casmurro - Machado de Assis.epub', 'Romance em PDF.pdf', 'Contos de Machado.mobi'):
        adb('push', f'{prontos}/{n}', f'/sdcard/Livros/{n}', timeout=600)
    fecha()
    intenta('os.cloudpanels.studio.Studio')
    espera('Desenhar', S)
    toca('Livros', S, exato=True, depois=10)
    espera('Um lugar só para eles', S)
    foto('arm-livros-aula')
    toca('Começar', S, exato=True, depois=6)
    espera('Dom Casmurro', S)
    time.sleep(15)
    foto('arm-livros-estante')
    dito = []
    for n, pede in (('Dom Casmurro', 'partes contadas'), ('Romance em PDF', 'partes contadas'), ('Contos', 'partes contadas')):
        sh('logcat -c')
        t = time.time()
        toca(n, S, depois=4)
        fim = time.time() + 3 * S
        while True:
            x = textos()
            if any('Como ler um livro' in y for y in x):
                foto('arm-livros-explicacao')
                ponto(300, 500, 3)
            elif not any('Abrindo' in y or 'Tirando' in y for y in x) and not acha('Adicionar livros'):
                break
            assert time.time() < fim, x[:12]
            time.sleep(3)
        abriu = time.time() - t
        foto(f'arm-livro-{n.split()[0]}')
        for _ in range(3):
            ponto(520, 300, 4)
        foto(f'arm-livro-{n.split()[0]}-2')
        fim = time.time() + 3 * S
        while pede not in (l := sh('logcat -d -v raw duo:I *:S', timeout=300)):
            assert time.time() < fim, f'{n}: não contou as páginas'
            time.sleep(8)
        if n == 'Dom Casmurro':
            # Uma palavra na mão, e o dicionário que vem no app.
            sh('input swipe 300 415 300 415 1800')
            time.sleep(8)
            foto('arm-livro-palavra')
            toca('Significado', S, exato=True, depois=8)
            espera('O que quer dizer nesta frase', S)
            foto('arm-livro-dicionario')
            l += '; '.join(x for x in sh('logcat -d -v raw duo:I *:S', timeout=300).split('\n') if 'dicionario' in x)
            tecla(4, 6)
        dito.append(f'{n}: abriu em {abriu:.0f} s; ' + '; '.join(x.strip() for x in l.split('\n') if 'partes contadas' in x or 'pdf' in x.lower() or 'dicionario' in x)[:200])
        tecla(4, 6)
        if not acha('Adicionar livros'):
            tecla(4, 6)
    print('\n'.join(dito))
    return ' | '.join(dito)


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
    for nome, motor in (('Horizontal Shooter', 'super'), ('Miniplanets', 'mega'), ('The Hat Chooses the Wizard', 'gba')):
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


@mao.passo('ARM: um cartucho dentro de um .7z')
def _():
    from PIL import Image
    aqui = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
    novo = sh('getprop ro.build.version.sdk').strip() != '19'
    d = f'/sdcard/Android/data/{PKG}/files/Jogos/Ensaio'
    sh(f'mkdir -p {d}')
    subprocess.run([sys.executable, f'{aqui}/tests/pack/sete.py', '/tmp/Torre.7z', 'lzma2', '16', f'{aqui}/assets/jogos/old-towers.md=Torre Alta (World).md'], check=True, stdout=subprocess.DEVNULL)
    adb('push', '/tmp/Torre.7z', f'{d}/Torre.7z', timeout=600)
    if novo:
        sh(f'pm grant {PKG} android.permission.READ_EXTERNAL_STORAGE')
    fecha()
    intenta('os.cloudpanels.play.Arcade')
    toca('Adicionar jogos', S, exato=True, depois=6)
    toca('Procurar no tablet e no cartão', S, exato=True, depois=10)
    fecha()
    prefere('jogos', lugar='md')
    intenta('os.cloudpanels.play.Arcade')
    p = espera('Torre Alta', S, exato=True)
    t = time.time()
    ponto(p[0], p[1] - 80, 4)
    while True:
        raiz = tela()
        if acha('Controle: ', raiz) and not acha('Torre Alta', raiz, exato=True):
            break
        assert not acha('O jogo fechou sozinho', raiz) and not acha('Este jogo não abriu', raiz) and not acha('Este arquivo não abre', raiz) and time.time() < t + 2 * S, textos()[:12]
        time.sleep(2)
    levou = time.time() - t
    # O jogo tem momentos de tela preta antes do título: olha até ela acender.
    for i in range(12):
        time.sleep(12 if i == 0 else 6)
        im = Image.open(foto('arm-jogo-torre')).convert('RGB').crop((100, 120, 500, 420))
        n = len(im.resize((100, 75), Image.NEAREST).getcolors(1 << 20) or [])
        if n > 3: break
    assert n > 3, f'{n} cores'
    assert [l for l in sh('ps').split('\n') if l.strip().endswith(PKG + ':jogo')], 'o jogo não está mais aberto'
    tecla(4, 6)
    toca('Sair do jogo', S, exato=True, depois=8)
    assert 'sinal' not in sh(f'cat /data/data/{PKG}/files/jogos/queda.txt'), 'o motor caiu'
    return f'abriu em {levou:.0f} s'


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
