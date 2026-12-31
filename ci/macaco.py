#!/usr/bin/env python3
"""Dedos sem juízo: milhares de toques e arrastos ao acaso em cada parte do app, para achar o que derruba.
macaco.py apk saída [sementes [partes]]"""
import jogos
import livros
import mao
import retro
from mao import *
from brisa import curva, onda, risca
from grifos import segura

VEZES = int(sys.argv[3]) if len(sys.argv) > 3 else 2
achados, visto = {}, [0]


def olha(onde):
    """O que caiu desde a última olhada."""
    log = open(f'{OUT}/logcat.txt', errors='replace').read()
    novo = log[visto[0]:]
    visto[0] = len(log)
    for m in re.finditer(r'FATAL EXCEPTION: |Fatal signal|jogo-caiu|ANR in ' + re.escape(PKG), novo):
        if '(app_process)' in novo[m.start():m.start() + 120]:  # É o próprio macaco, não o app.
            continue
        trecho = novo[max(0, m.start() - 120):m.start() + 2600]
        # Uma queda, uma vez: pelas primeiras linhas de código que são nossas.
        chave = ' < '.join(re.findall(r'at (os\.cloudpanels[^\n]+)', trecho)[:3]) or trecho[120:260]
        if chave not in achados:
            achados[chave] = onde
            print(f'QUEDA em {onde}:\n{trecho}\n', flush=True)


def macaco(onde, n=1500, s=1):
    r = sh(f'monkey -p {PKG} -s {s} --throttle 25 --pct-touch 62 --pct-motion 30 --pct-pinchzoom 8 --pct-trackball 0 --pct-rotation 0 --pct-syskeys 0 --pct-nav 0 --pct-majornav 0 --pct-appswitch 0 --pct-flip 0 --pct-anyevent 0 --kill-process-after-error {n} > /data/local/tmp/macaco.txt 2>&1; cat /data/local/tmp/macaco.txt', timeout=400)
    time.sleep(1.5)
    foto(f'{onde}-{s}')
    print(f'      {onde} {s}: ' + ' | '.join([l.strip() for l in r.split('\n') if l.strip()][-3:])[-200:], flush=True)
    olha(f'{onde} (semente {s})')


def dentro(onde, n=900, s=1):
    """O mesmo, sem a faixa de cima, onde fica o que sai da tela: toques, toques longos e arrastos."""
    import random
    r = random.Random(s)
    l = ['type= raw events', f'count= {n}', 'speed= 1.0', 'start data >>']
    ponteiro = lambda acao, x, y, t: f'DispatchPointer({t},{t},{acao},{x:.0f},{y:.0f},1.0,0.1,0,1.0,1.0,0,0)'
    for t in range(1, 1000 * n, 1000):  # Cada toque com a hora dele: é por ela que o Android sabe que são outros.
        x, y, tipo = r.randint(16, 584), r.randint(62, 1000), r.random()
        l.append(ponteiro(0, x, y, t))
        if tipo < .12:
            l.append(f'UserWait({r.randint(520, 900)})')
        elif tipo < .45:
            u, v = r.randint(16, 584), r.randint(62, 1000)
            if r.random() < .3:
                l.append('UserWait(560)')
            for k in range(1, 7):
                l += [ponteiro(2, x + (u - x) * k / 6, y + (v - y) * k / 6, t), 'UserWait(12)']
            x, y = u, v
        l += [ponteiro(1, x, y, t), f'UserWait({r.choice((10, 40, 90, 260))})']
    f = f'{OUT}/dedos.txt'
    open(f, 'w').write('\n'.join(l) + '\n')
    adb('push', f, '/data/local/tmp/dedos.txt')
    sh(f'monkey -p {PKG} -f /data/local/tmp/dedos.txt --kill-process-after-error 1 > /data/local/tmp/macaco.txt 2>&1', timeout=590)
    time.sleep(1)
    foto(f'{onde}-dentro-{s}')
    print(f'      {onde}, dentro, {s}: terminou em ' + ' '.join(re.findall(r'cloudpanels\.\w+\.\w+', sh('dumpsys activity top | grep ACTIVITY'))[-1:]), flush=True)
    olha(f'{onde}, dentro (semente {s})')


adb('install', '-r', glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0], timeout=240)
sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk')
espera('Este é o CLOUDE OS', 40)
toca('Pular', exato=True)
espera('Desenhar')
link = mesa(get=1)['link']


def na(nome, prepara):
    for s in range(1, VEZES + 1):
        try:
            fecha()
            abre()
            time.sleep(1)
            prepara()
            (dentro if prepara in DENTRO else macaco)(nome, s=s * 7 + len(nome))
        except Exception as e:
            print(f'FALHA {nome} {s}: {type(e).__name__} {str(e)[:300]}', flush=True)
            olha(nome)


def estudio():
    toca('Galeria', exato=True)
    toca('Brisa, a raposa', depois=2.5)
    if acha('Pular', exato=True):
        toca('Pular', exato=True)
    espera('Camadas', 40, exato=True)


def animado():
    estudio()
    toca('Ações', exato=True, depois=.8)
    toca('Folha', exato=True)
    toca('Animação: desligado', depois=.8)
    tecla(4)


def texto():
    estudio()
    toca('Ações', exato=True, depois=.8)
    toca('Adicionar', exato=True)
    toca('Balão de quadrinhos', exato=True, depois=.8)
    escreve('ola')
    toca('Pronto', exato=True, depois=1)


def selecao():
    estudio()
    toca('Seleção', exato=True, depois=.6)


def transforma():
    estudio()
    toca('Camadas', exato=True, depois=.6)
    toca('Cores', exato=True)
    tecla(4)
    toca('Transformar', exato=True, depois=.6)


def escrever(parte):
    def f():
        toca('Escrever', exato=True, depois=1.2)
        if acha('Começar', exato=True):
            toca('Começar', exato=True)
        toca(parte, exato=True)
    return f


def caderno():
    escrever('Cadernos')()
    if acha('Caderno Caderno 1'):
        toca('Caderno Caderno 1', depois=2)
    else:
        toca('Caderno novo', exato=True)
        toca('Criar', exato=True, depois=2)
    espera('Caneta', exato=True)


def pasta():
    toca('Biblioteca', exato=True, depois=1.5)
    if acha('Pastas', exato=True):
        toca('Pastas', exato=True, depois=1)
    if not acha('Pasta Quadrinhos') and not acha('Pasta Omnibus'):
        toca('Adicionar')
        toca('Colar link')
        espera('Abrir no tablet')
        escreve(link)
        tecla(66, 2)
        toca('Guardar no tablet', 40)
        time.sleep(5)


def leitor():
    pasta()
    toca('Todas as histórias   ', depois=1)
    toca('Balões. ', depois=3)


def estante():
    """Os livros do MEGA de mentira, já na estante."""
    toca('Livros', exato=True, depois=2)
    if acha('Um lugar só para eles'):
        toca('Começar', exato=True, depois=1)
    if acha('Dom Casmurro'):
        return
    livros.conta()
    mesa(conta={'pasta': livros.AQUI, 'codigo': None})
    toca('Adicionar livros', exato=True, depois=1)
    toca('Do meu MEGA', exato=True, depois=1)
    toca('Entrar no MEGA', exato=True, depois=1.5)
    espera('Mostrar a senha', 40)
    escreve('leitor@example.com')
    tecla(66, .5)
    escreve('senha-do-mega')
    tecla(66, 1)
    espera('Dom Casmurro', 120)
    time.sleep(4)


def livro(nome):
    def f():
        estante()
        livros.livro(nome)
        toca(nome, depois=1)
        livros.lendo(90)
    return f


def palavra():
    livro('Dom Casmurro')()
    segura(300, 560)
    espera('Significado', 10, exato=True)


def ouvindo():
    livro('Dom Casmurro')()
    livros.barras()
    toca('Mais', exato=True, depois=1)
    toca('Ouvir o livro', exato=True, depois=2)


def jogo():
    jogos.estante()
    jogos.abre_jogo("Dragon's Castle")


def menu():
    jogo()
    jogos.pausa()


DENTRO = [estante, livro('Dom Casmurro'), palavra, ouvindo, livro('Romance em PDF'), retro.sala, jogo, menu]
TODAS = (('estudio', estudio), ('caderno', caderno), ('texto', texto), ('selecao', selecao), ('transforma', transforma), ('animado', animado), ('galeria', lambda: toca('Galeria', exato=True)), ('agenda', escrever('Agenda')), ('listas', escrever('Listas')), ('biblioteca', pasta), ('leitor', leitor), ('inicio', lambda: None),
         *zip(('estante', 'livro', 'palavra', 'ouvindo', 'pdf', 'sala', 'jogo', 'menu'), DENTRO))
quais = sys.argv[4].split(',') if len(sys.argv) > 4 else [n for n, _ in TODAS]
for nome, f in TODAS:
    if nome in quais:
        na(nome, f)
print(f'{len(achados)} quedas diferentes')
for k, v in achados.items():
    print(f'  {v}: {k}')
sys.exit(1 if achados else 0)
