"""Uma conta do MEGA com milhares de HQs, como as de verdade: a tela não pode parar de responder."""
from mao import *
from conta import SENHA, biblioteca, sem_queda

QUANTAS = int(os.environ.get('PESO', '4000'))
lido = [0]


def paradas():
    """O que a versão de ensaio anotou desde a última vez: quanto a tela ficou parada, e onde."""
    log = open(f'{OUT}/logcat.txt', errors='replace').read()
    novo = log[lido[0]:]
    lido[0] = len(log)
    r = []
    for l in novo.split('\n'):
        m = re.search(r'duo-parou\W.*?: (.*)', l)
        if m:
            p = re.search(r'PAROU (\d+) ms', m.group(1))
            if p:
                r.append([int(p.group(1)), []])
            elif r:
                r[-1][1].append(m.group(1).strip())
    if 'ANR in ' + PKG in novo:
        r.append([99999, ['O ANDROID AVISOU QUE O APP NÃO RESPONDE']])
    return r


def mede(nome, faz, ate=None, s=60):
    paradas()
    t = time.time()
    faz()
    if ate:
        espera(ate, s * LENTO)
    time.sleep(3)
    r = sorted(paradas(), key=lambda x: -x[0])
    print(f'      {nome}: {time.time() - t:.0f} s; paradas: ' + (', '.join(f'{x[0]} ms' for x in r[:6]) or 'nenhuma'), flush=True)
    for ms, onde in r[:3]:
        if ms >= 700:
            print(''.join(f'\n         {ms} ms  {o}' for o in onde[:3]).lstrip('\n'), flush=True)
    return r[0][0] if r else 0


def passos(passo):
    piores = {}

    @passo(f'uma conta com {QUANTAS} HQs: entrar e usar a pasta', 'peso')
    def _():
        print(mesa(conta={'peso': QUANTAS, 'codigo': None}))
        biblioteca()
        toca('Adicionar quadrinhos', 40)
        toca('Entrar no MEGA', 40, exato=True)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve(SENHA)
        piores['entrar'] = mede('entrar', lambda: tecla(66, 1), 'contando as pastas de dentro', 180)
        toca('COMICS', 40, exato=True)
        espera('Marvel', 40, exato=True)
        time.sleep(1)
        foto('peso-pastas')
        piores['usar a pasta'] = mede('usar a pasta', lambda: toca('Usar esta pasta'), 'Pasta Marvel', 180)
        time.sleep(4)
        foto('peso-comics')

    @passo('com tudo isso, passear pela biblioteca sem parar', 'peso')
    def _():
        piores['Leitura'] = mede('Leitura', lambda: toca('Leitura', 40, exato=True), 'Continuar lendo')
        piores['voltar à Biblioteca'] = mede('voltar à Biblioteca', lambda: toca('Biblioteca', 40, exato=True), 'Todas as histórias')
        piores['Todas as histórias'] = mede('Todas as histórias', lambda: toca('Todas as histórias   ', 40), 'Em andamento', 90)
        foto('peso-todas')
        for nome in ('Rolar', 'Rolar mais'):
            piores[nome] = mede(nome, lambda: [sh('input swipe 300 850 300 150 200') for _ in range(4)])
        piores['Buscar'] = mede('Buscar', lambda: (toca('Buscar', 40), escreve('aranha'), tecla(66, 1)), 'Busca', 90)
        foto('peso-busca')
        tecla(4, 1)
        piores['Coleções'] = mede('Coleções', lambda: toca('Coleções', 40, exato=True), 'Nova coleção')
        piores['Pastas'] = mede('Pastas', lambda: (toca('Biblioteca', 40, exato=True), toca('Pastas', 40, exato=True)), 'Todas as histórias')
        foto('peso-inicio')

    @passo('abrir o app outra vez, com a lista guardada', 'peso')
    def _():
        fecha()
        piores['abrir de novo'] = mede('abrir de novo', lambda: (abre(), toca('Biblioteca', 40, exato=True)), 'Todas as histórias', 90)
        time.sleep(8 * LENTO)
        piores['depois de abrir'] = mede('depois de abrir', lambda: None)
        toca('Pasta COMICS', 40) if acha('Pasta COMICS') else None
        toca('Pasta Marvel', 40)
        toca('Pasta Thor', 40)
        toca('Pasta Volume 1', 40)
        espera('Thor', 40)
        time.sleep(3)
        foto('peso-pasta')
        toca('Thor v1 #001', 40)
        time.sleep(3)
        ponto(300, 900, 2)
        foto('peso-lendo')
        piores['sair da leitura'] = mede('sair da leitura', lambda: tecla(4, 1))
        sem_queda()

    @passo('nenhuma parada longa', 'peso')
    def _():
        ruins = {k: v for k, v in piores.items() if v > 1500 * LENTO}
        t = ', '.join(f'{k} {v} ms' for k, v in sorted(piores.items(), key=lambda x: -x[1]))
        assert not ruins, t
        return t
