"""O app inteiro, de tela em tela: quanto a linha principal trabalha em cada quadro, e em que parte do código.
Neste computador tudo é umas dez a vinte vezes mais rápido do que no Tab 3: o que aqui passa de 2 ms num quadro, lá se vê."""
from mao import *
from conta import biblioteca, sem_queda

tabela = []


def mede(nome, faz, espera_s=0.0):
    """Faz isto com o medidor ligado, e mostra onde o tempo foi."""
    sh('am broadcast -a duo.trabalho --ez mede true')
    faz()
    time.sleep(espera_s)
    m = re.search(r'data="([^"]*)"', sh('am broadcast -a duo.trabalho'))
    assert m, 'o medidor não respondeu'
    cabeca, *onde = m.group(1).split('|')
    n = {k: float(v) for k, v in (q.split('=') for q in cabeca.split(';'))}
    tabela.append((nome, n))
    por = n['trabalho'] / max(1, n['com'])
    print(f"      {nome}: {n['trabalho']:.0f} ms de trabalho em {n['com']:.0f} quadros ({por:.1f} cada), o pior com {n['pior']:.1f}; {n['lentos']:.0f} lentos", flush=True)
    for o in onde[:12]:
        v, k = o.split(' ', 1)
        if int(v) * 100 >= 3 * n['vezes']:
            print(f"         {100 * int(v) / n['vezes']:3.0f}%  {k}", flush=True)
    return n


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

    @passo('ritmo: o Início, e as portas de cada parte', 'ritmo')
    def _():
        fecha()
        mede('Início, parado', lambda: time.sleep(3))
        mede('abrir os Ajustes rápidos', lambda: puxa(), .5)
        tecla(4, .8)
        mede('abrir a Leitura', lambda: biblioteca(), 1)
        mede('Leitura: rolar a biblioteca', rolar())
        foto('ritmo-biblioteca')
        fecha()
        mede('abrir o Desenhar', lambda: toca('Desenhar', depois=2))
        mede('Desenhar: rolar a galeria', rolar())
        foto('ritmo-galeria')
        fecha()
        mede('abrir o Escrever', lambda: toca('Escrever', depois=2))
        mede('Escrever: rolar', rolar())
        foto('ritmo-escrever')
        fecha()
        mede('abrir o Jogar', lambda: toca('Jogar', depois=2))
        foto('ritmo-jogar')
        mede('Jogar: rolar a estante', rolar())
        foto('ritmo-jogar-rolado')
        fecha()
        sem_queda()

    @passo('ritmo: a folha de desenho, com traço, pinça e giro', 'ritmo')
    def _():
        fecha()
        toca('Desenhar', depois=2)
        if acha('Galeria', exato=True):
            toca('Galeria', exato=True)
        espera('Brisa, a raposa')
        mede('abrir um desenho', lambda: toca('Brisa, a raposa', depois=2.5))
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
        return ' · '.join(f"{nome}: {n['trabalho'] / max(1, n['com']):.1f}" for nome, n in tabela)
