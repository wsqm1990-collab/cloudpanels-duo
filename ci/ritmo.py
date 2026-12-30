"""O app inteiro, de tela em tela: quanto a linha principal trabalha em cada quadro, e em que parte do código.
Neste computador tudo é umas dez a vinte vezes mais rápido do que no Tab 3: o que aqui passa de 2 ms num quadro, lá se vê."""
from mao import *
from conta import biblioteca, sem_queda

tabela = []


def conta_tudo(nome, vezes=12):
    """Desliga o medidor, e mostra onde o tempo foi."""
    m = re.search(r'data="([^"]*)"', sh('am broadcast -a duo.trabalho'))
    assert m, 'o medidor não respondeu'
    cabeca, *onde = m.group(1).split('|')
    n = {k: float(v) for k, v in (q.split('=') for q in cabeca.split(';'))}
    tabela.append((nome, n))
    # Só a parte do app: o que o chip gráfico de mentira deste computador gasta fica de fora.
    n['app'] = n['trabalho'] * n['vezes'] / max(1, n['vezes'] + n['chip'])
    n['por'] = n['app'] / max(1, n['com'])
    print(f"      {nome}: {n['app']:.0f} ms de trabalho do app em {n['com']:.0f} quadros ({n['por']:.1f} cada), o pior com {n['pior']:.1f}; {n['lentos']:.0f} lentos", flush=True)
    for o in onde[:vezes]:
        v, k = o.split(' ', 1)
        if int(v) * 100 >= 2 * n['vezes']:
            print(f"         {100 * int(v) / n['vezes']:3.0f}%  {k}", flush=True)
    return n


def mede(nome, faz, espera_s=0.0):
    """Faz isto com o medidor ligado."""
    sh('am broadcast -a duo.trabalho --ez mede true')
    faz()
    time.sleep(espera_s)
    return conta_tudo(nome)


def muitos(n=14):
    """Uma galeria com alguns desenhos, e não só a raposa."""
    d = f'/data/data/{PKG}/files/desenhos'
    um = [x for x in sh(f'ls {d}').split() if x.endswith('.cpstudio')]
    if not um or len(um) > n:
        return
    dono = [c for l in sh('ls -l /data/data').split('\n') if l.strip().endswith(PKG) for c in l.split() if re.match(r'u\d+_a\d+$', c)][0]
    for i in range(n):
        novo = f'{d}/ensaio-{i:02d}.cpstudio'
        sh(f'cat {d}/{um[0]} > {novo}; chown {dono}:{dono} {novo}; chmod 600 {novo}')
    sh(f'restorecon -R {d}')


def rolar(vezes=4, y0=850, y1=300, ms=220):
    """O dedo empurra a lista e solta, e ela segue: como quem procura alguma coisa."""
    def f():
        for i in range(vezes):
            mexe((0, ms, 52, vai(300, y0, 0, (y1 - y0) * 1000 / ms)))
        for i in range(vezes):
            mexe((0, ms, 52, vai(300, y1, 0, (y0 - y1) * 1000 / ms)))
    return f


def passos(passo):
    @passo('ritmo: abrir o app, do zero', 'ritmo')
    def _():
        t = []
        for i in range(3):
            sh(f'am force-stop {PKG}')
            time.sleep(1.5)
            m = re.search(r'TotalTime: (\d+)', sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk'))
            time.sleep(2)
            pid = sh(f'ps | grep {PKG}').split()
            q = sh(f'cat /proc/{pid[1]}/stat').split() if len(pid) > 1 else []
            t.append((int(m.group(1)) if m else -1, (int(q[13]) + int(q[14])) * 10 if len(q) > 14 else -1))
        return 'até aparecer, e o que o processador trabalhou: ' + ', '.join(f'{a} ms / {b} ms' for a, b in t)

    @passo('ritmo: onde vai o tempo de abrir', 'ritmo')
    def _():
        sh('touch /data/local/tmp/partida')
        for i in range(4):
            sh(f'am force-stop {PKG}')
            time.sleep(1.5)
            sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk')
            time.sleep(2.5)
            conta_tudo('abrir o app, do zero', 16)
        sh('rm /data/local/tmp/partida')

    @passo('ritmo: o Início, e as portas de cada parte', 'ritmo')
    def _():
        def porta(nome, espera_por=None):
            """Do Início até a parte, como quem toca nela."""
            fecha()
            abre()
            espera('Escrever')
            mede(f'abrir: {nome}', lambda: toca(nome, depois=2.5))
        def tela_de(nome, qual):
            """A tela de uma parte, sem passar pelo que estava aberto nela."""
            fecha()
            abre()
            espera('Escrever')
            mede(f'abrir: {nome}', lambda: (sh(f'am start -n {PKG}/{qual}'), time.sleep(2.5)))
        muitos()
        fecha()
        abre()
        mede('Início, parado', lambda: time.sleep(3))
        tecla(82, .1)
        time.sleep(1)
        foto('ritmo-rapidos')
        tecla(4, .8)
        tela_de('a biblioteca das HQs', 'os.cloudpanels.reader.Home')
        mede('Ler: rolar a biblioteca', rolar())
        foto('ritmo-biblioteca')
        tela_de('a galeria', 'os.cloudpanels.brisa.Gallery')
        mede('Desenhar: rolar a galeria', rolar())
        foto('ritmo-galeria')
        porta('Escrever')
        if acha('Começar', exato=True):
            toca('Começar', exato=True, depois=1)
        mede('Escrever: rolar', rolar())
        foto('ritmo-escrever')
        porta('Jogar')
        if acha('Pular', exato=True):
            toca('Pular', exato=True, depois=2)
        foto('ritmo-jogar')
        mede('Jogar: rolar a sala dos videogames', rolar())
        foto('ritmo-jogar-rolado')
        sem_queda()

    @passo('ritmo: a folha de desenho, com traço, pinça e giro', 'ritmo')
    def _():
        fecha()
        abre()
        toca('Desenhar', depois=2)
        if acha('Galeria', exato=True):
            toca('Galeria', exato=True)
        espera('Desenhos')
        if not acha('Desenho 1', exato=True):  # Sozinho, este ensaio ainda não fez nenhum.
            toca('Novo', exato=True)
            toca('Tablet em pé', exato=True, depois=2)
            if acha('As três ferramentas'):
                toca('Pular', exato=True, depois=1)
            dispensa()
            espera('Camadas', exato=True)
            mexe((0, 420, 22, vai(140, 300, 700, 60)))
            toca('Galeria', exato=True, depois=1.5)
        mede('abrir um desenho', lambda: toca('Desenho 1', exato=True, depois=2.5))
        if acha('As três ferramentas'):
            toca('Pular', exato=True, depois=1)
        dispensa()
        espera('Camadas', exato=True)
        mede('Desenho: riscar', lambda: [mexe((0, 420, 22, vai(140, 300 + 40 * i, 700, 60))) for i in range(4)])
        mede('Desenho: pinça', lambda: [mexe((0, 520, 60, vai(250, 560, -170, 60)), (15, 520, 52, vai(350, 540, 190, -60))) for _ in range(2)])
        mede('Desenho: giro', lambda: mexe((0, 640, 60, lambda t: (300 + 120 * math.cos(math.radians(180 + 70 * t / 640)), 560 + 120 * math.sin(math.radians(180 + 70 * t / 640)))), (15, 640, 52, lambda t: (300 + 120 * math.cos(math.radians(70 * t / 640)), 560 + 120 * math.sin(math.radians(70 * t / 640))))))
        mede('Desenho: abrir as camadas', lambda: toca('Camadas', exato=True, depois=1.5))
        tecla(4, 1)
        fecha()
        sem_queda()

    @passo('ritmo: a página da HQ, com o dedo', 'ritmo')
    def _():
        fecha()
        biblioteca()
        toca('Todas as histórias   ', 40)
        time.sleep(1.5)
        mede('Leitura: rolar todas as histórias', rolar())
        foto('ritmo-historias')
        return ' · '.join(f"{nome}: {n['por']:.1f}" for nome, n in tabela)
