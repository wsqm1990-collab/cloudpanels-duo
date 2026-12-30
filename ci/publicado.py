#!/usr/bin/env python3
"""O caminho do dono do tablet, com os arquivos publicados: a versão de antes em uso, atualizada pelo próprio
app, num Android 4.4 com processador ARM. publicado.py pasta saída — a pasta tem antes/*.apk e agora/*.apk."""
import mao
from mao import *

S = 300
ANTES = glob.glob(f'{PASTA}/antes/*.apk')[0]
AGORA = glob.glob(f'{PASTA}/agora/*.apk')[0]


def versao():
    return re.findall(r'versionName=(\S+)', sh(f'dumpsys package {PKG}'))[0]


def cresce():
    sh(f'am start -n {PKG}/os.cloudpanels.studio.Studio', timeout=300)


@mao.passo('publicado: a versão de antes, com um desenho')
def _():
    r = adb('install', ANTES, timeout=900)
    assert 'Success' in r, r
    cresce()
    fim = time.time() + S
    while not re.search('Choose your language|Este é o CLOUDE OS', ' '.join(textos())):
        assert time.time() < fim, textos()[:14]
        time.sleep(2)
    if acha('Choose your language', exato=True):  # Desde a 0.9.0, ela pergunta o idioma antes de tudo.
        toca('Português', S, exato=True, depois=15)
    espera('Este é o CLOUDE OS', S)
    toca('Pular', S, exato=True, depois=4)
    espera('Desenhar', S)
    toca('Galeria', S, exato=True, depois=4)
    toca('Brisa, a raposa', S, exato=True, depois=8)
    fim = time.time() + S
    while not re.search('As três ferramentas|Treine os gestos|Camadas', ' '.join(textos())):
        assert time.time() < fim, textos()[:20]
        time.sleep(2)
    if acha('As três ferramentas'):
        tecla(4, 5)
    # A ajuda e o convite para o treino abrem por cima da folha, um de cada vez, e no ARM demoram a aparecer.
    for _ in range(4):
        time.sleep(6)
        if acha('As três ferramentas') or acha('Treine os gestos com os dedos'):
            tecla(4, 6)
    espera('Camadas', S, exato=True)
    for k in range(3):
        sh(f'input swipe 150 {430 + 60 * k} 450 {470 + 60 * k} 1800')
        time.sleep(3)
    foto('pub-antes-desenho')
    toca('Galeria', S, exato=True, depois=8)
    foto('pub-antes-galeria')
    tecla(4, 5)
    espera('Ajustes', S, exato=True)
    foto('pub-antes-inicio')
    return versao()


@mao.passo('publicado: Ajustes, Atualizar o CLOUDE OS, Baixar e instalar')
def _():
    antes = versao()
    sh('settings put global install_non_market_apps 1')
    toca('Ajustes', S, exato=True, depois=5)
    espera('Tela e som', S)
    toca_rolando('Atualizar o CLOUDE OS', depois=5)
    espera('Baixar e instalar', S)
    foto('pub-atualizar')
    toca('Baixar e instalar', S)
    fim = time.time() + 600
    while 'packageinstaller' not in sh('dumpsys window windows | grep mCurrentFocus'):
        assert time.time() < fim, textos()[:14]
        time.sleep(2)
    time.sleep(4)
    foto('pub-android-pergunta')
    fim = time.time() + 600
    while versao() == antes:
        assert time.time() < fim, textos()[:14]
        for b in ('Next', 'Install', 'OK'):
            if acha(b, exato=True):
                toca(b, 10, exato=True, depois=3)
                break
        time.sleep(3)
    time.sleep(5)
    foto('pub-instalado')
    return f'{antes} para {versao()}'


@mao.passo('publicado: a nova abre com o que é novo, e o desenho de antes continua')
def _():
    if acha('Open', exato=True):
        toca('Open', exato=True, depois=8)
    else:
        cresce()
    # A nova pergunta o idioma antes de tudo.
    fim = time.time() + S
    while not re.search('Choose your language|Página 6 de 11|Escrever|Novo: ', ' '.join(textos())):
        assert time.time() < fim, textos()[:14]
        time.sleep(2)
    if acha('Choose your language', exato=True):
        foto('pub-idioma')
        toca('Português', S, exato=True, depois=15)
    # De uma versão antiga, o tutorial abre no que é novo. De uma recente, vem direto o início.
    fim = time.time() + S
    while not re.search('Página 6 de 11|Escrever|Novo: ', ' '.join(textos())):
        assert time.time() < fim, textos()[:14]
        time.sleep(2)
    if acha('Página 6 de 11'):
        foto('pub-novidades')
        while acha('Avançar', exato=True):
            toca('Avançar', S, exato=True, depois=3)
        toca('Começar', S, exato=True, depois=6)
    time.sleep(3)
    if any(acha(x) for x in ('Novo: o seu MEGA', 'Novo: tela de bloqueio', 'Novo: jogue os clássicos', 'Novo: PlayStation', 'Novo: economia de bateria', 'Novo: botões que você sente', 'Novo: as capas verdadeiras', 'Novo: todos os seus jogos do MEGA', 'Novo: você escolhe como andar', 'Novo: tudo vai junto com o seu dedo', 'Novo: um controle montado por você', 'Novo: botões feitos para cada jogo')):
        foto('pub-novidade')
        toca('Depois', S, exato=True, depois=4)
    espera('Escrever', S)
    foto('pub-depois-inicio')
    toca('Desenhar', S, exato=True, depois=10)
    fim = time.time() + S
    while not re.search('As três ferramentas|Treine os gestos|Camadas', ' '.join(textos())):
        assert time.time() < fim, textos()[:20]
        time.sleep(2)
    time.sleep(6)
    if acha('As três ferramentas'):
        tecla(4, 5)
    if acha('Treine os gestos com os dedos'):
        foto('pub-convite')
        toca('Treinar agora', S, exato=True, depois=8)
        espera('Números', S)
        foto('pub-treino')
        tecla(4, 6)
    toca('Camadas', S, exato=True, depois=5)
    foto('pub-depois-desenho')
    t = textos()
    for x in ('Contorno', 'Cores', 'Cenário'):
        assert x in t, t[:30]
    tecla(4, 3)
    toca('Galeria', S, exato=True, depois=8)
    foto('pub-depois-galeria')


@mao.passo('publicado: a caneta azul da agenda')
def _():
    tecla(4, 5)
    if not acha('Escrever', exato=True):
        tecla(4, 5)
    toca('Escrever', S, exato=True, depois=8)
    if acha('Começar', exato=True):
        toca('Começar', S, exato=True, depois=5)
    toca('Agenda', S, exato=True, depois=5)
    toca('Marcar com a caneta', S, exato=True, depois=6)
    espera('Pelo teclado do tablet', S)
    foto('pub-caneta')
    tecla(4, 4)


@mao.passo('publicado: a economia de bateria baixa a luz, e devolve')
def _():
    for _ in range(4):
        if acha('Ajustes', exato=True) and acha('Desenhar', exato=True):
            break
        tecla(4, 5)
    sh('settings put system screen_brightness_mode 0; settings put system screen_brightness 200')
    toca('Ajustes', S, exato=True, depois=5)
    espera('Tela e som', S)
    toca_rolando('Economia de bateria', exato=True, depois=5)
    espera('Automática', S, exato=True)
    toca('Ligada', S, exato=True, depois=6)
    n = int(sh('settings get system screen_brightness'))
    foto('pub-bateria')
    toca('Desligada', S, exato=True, depois=6)
    depois = int(sh('settings get system screen_brightness'))
    assert 40 < n < 110 and depois == 200, (n, depois)
    tecla(4, 4)
    tecla(4, 4)
    return f'luz 200 → {n} → {depois}'


@mao.passo('publicado: as capas verdadeiras vêm da coleção, pela internet de verdade')
def _():
    for _ in range(4):
        if acha('Todos os jogos', exato=True):
            break
        tecla(4, 5)
    toca('Todos os jogos', S, exato=True, depois=6)
    if acha('Pular', exato=True):
        toca('Pular', S, exato=True, depois=6)
    espera('Adicionar jogos', S)
    casa = f'/data/data/{PKG}/files/jogos/capas'
    caixas = lambda: [x for x in sh(f'ls {casa}').split('\n') if x.endswith('-caixa.jpg')]
    # A internet do emulador diz que é a do chip: o app só a usa quando ele manda.
    toca('Mais opções', S, exato=True, depois=5)
    toca('Capas dos jogos', S, exato=True, depois=6)
    toca('Buscar agora', S, exato=True, depois=5)
    if acha('Usar a internet do chip?', exato=True):
        toca('Usar', S, exato=True, depois=5)
    if not sh(f'ls {casa}').strip():  # Este Android não deixa olhar dentro do app publicado: fica a foto.
        time.sleep(120)
    fim = time.time() + S * 2
    while sh(f'ls {casa}').strip() and len(caixas()) < 6:
        assert time.time() < fim, sh(f'ls -l {casa}')
        time.sleep(3)
    time.sleep(8)
    foto('pub-capas')
    t = [x for x in textos() if x.startswith('Capas verdadeiras na estante: ')]
    assert t and ': 6 de ' in t[0], textos()[:14]
    tecla(4, 4)
    foto('pub-estante')
    tecla(4, 4)
    return t[0].split('\n')[0]


@mao.passo('publicado: o arquivo baixado agora é o mesmo que o app instalou')
def _():
    import hashlib
    dele = [l.split(':', 1)[1].strip() for l in sh(f'pm path {PKG}').split('\n') if ':' in l][0]
    adb('pull', dele, f'{OUT}/instalado.apk', timeout=300)
    a, b = (hashlib.sha256(open(x, 'rb').read()).hexdigest() for x in (AGORA, f'{OUT}/instalado.apk'))
    os.remove(f'{OUT}/instalado.apk')
    assert a == b, f'{a} {b}'
    return a[:16]


@mao.passo('publicado: a entrada no MEGA de verdade, com uma conta que não existe')
def _():
    tecla(4, 4)
    tecla(4, 4)
    cresce()
    toca('Biblioteca', S, exato=True, depois=6)
    toca('Adicionar quadrinhos', S, depois=4)
    toca('Entrar no MEGA', S, exato=True, depois=5)
    espera('Mostrar a senha', S)
    escreve('ensaio-cloudeos@example.com')
    tecla(66, 2)
    escreve('esta conta nao existe')
    t = time.time()
    tecla(66, 1)
    # Quase sempre o MEGA pede a verificação antes de responder. Às vezes responde na hora.
    fim = time.time() + S
    while not re.search('respondendo sozinho|não conferem', ' '.join(textos())):
        assert time.time() < fim, textos()[:14]
        time.sleep(1)
    foto('pub-mega-espera')
    espera('não conferem', 1700)  # A verificação, com cada instrução traduzida, demora muito mais do que no tablet.
    foto('pub-mega')
    return f'{time.time() - t:.0f} s até a resposta'


log = open(f'{OUT}/logcat.txt', errors='replace').read()
for q in ('Process: os.cloudpanels', 'Fatal signal'):
    i = log.find(q)
    print(f'{q}: ' + (log[max(0, i - 200):i + 2500] if i >= 0 else 'nenhuma'))
print(f'{mao.feitos} certos, {len(mao.falhas)} falhas: {mao.falhas}')
sys.exit(1 if mao.falhas or 'Process: os.cloudpanels' in log or 'Fatal signal' in log else 0)
