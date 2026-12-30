"""Uma conta do MEGA com milhares de HQs, como as de verdade: a tela não pode parar de responder."""
from mao import *
from conta import SENHA, biblioteca, sem_queda
import ritmo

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


def ao_topo(ate):
    """Puxa a lista para baixo até isto aparecer. Rápido demais, num Android lento, o gesto vira um toque."""
    for _ in range(40):
        for _ in range(3 if LENTO == 1 else 1):
            sh(f'input swipe 300 340 300 940 {int(200 * LENTO)}')
        time.sleep(.4)
        p = acha(ate)
        if p and p[1] > 90:
            return
    raise AssertionError(f'não voltou ao topo: {ate}')


def do_android(onde):
    """A tela esperando o próprio Android, e não o app: nesse computador, quem desenha as janelas é o processador."""
    fora = todas = 0
    for o in onde:
        m = re.match(r'(\d+) de (\d+): (.*)', o)
        if m:
            todas = int(m.group(2))
            fora += int(m.group(1)) if m.group(3).startswith('BinderProxy.transact') else 0
    return LENTO > 1 and todas and fora >= .6 * todas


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
    r = [x for x in r if not do_android(x[1])]
    return r[0][0] if r else 0


LIMITE = 1200 if LENTO == 1 else 2600  # O Android reclama aos 5 segundos.


def passos(passo):
    piores = {}

    def olha(nome, faz, ate=None, s=60):
        piores[nome] = mede(nome, faz, ate, s)

    @passo(f'uma conta com {QUANTAS} HQs: entrar e escolher a pasta', 'peso')
    def _():
        print(mesa(conta={'peso': QUANTAS, 'codigo': None}))
        biblioteca()
        toca('Adicionar quadrinhos', 40)
        toca('Entrar no MEGA', 40, exato=True)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve(SENHA)
        olha('entrar', lambda: tecla(66, 1), 'contando as pastas de dentro', 180)
        olha('entrar em COMICS', lambda: toca('COMICS', 40, exato=True), 'Marvel')
        olha('400 pastas no mesmo lugar', lambda: toca('Arquivo', 40, exato=True), 'Edição Especial 003')
        foto('peso-muitas-pastas')
        olha('rolar as 400', lambda: [sh('input swipe 300 850 300 250 200') for _ in range(4)])
        ao_topo('Edição Especial 001')
        toca('COMICS', 40, exato=True)
        espera('Marvel', 40, exato=True)
        time.sleep(1)
        foto('peso-pastas')
        olha('usar a pasta', lambda: toca('Usar esta pasta'), 'Pasta Marvel', 180)
        time.sleep(4)
        foto('peso-comics')

    @passo('com tudo isso, passear pela biblioteca sem parar', 'peso')
    def _():
        olha('Leitura', lambda: toca('Leitura', 40, exato=True), 'Continue de onde parou.')
        olha('voltar à Biblioteca', lambda: toca('Biblioteca', 40, exato=True), 'Todas as histórias')
        olha('Todas as histórias', lambda: toca('Todas as histórias   ', 40), 'Em andamento', 120)
        foto('peso-todas')
        ritmo.mede('Todas as histórias: rolar', ritmo.rolar())
        foto('peso-rolado')
        olha('rolar', lambda: [sh('input swipe 300 850 300 150 200') for _ in range(4)])
        ao_topo('Todas as séries')
        olha('abrir a lista de séries', lambda: toca('Todas as séries', 40), 'Akira')
        foto('peso-series')
        olha('escolher uma série', lambda: toca('Aquaman', 40), 'quadrinhos', 90)
        time.sleep(2)
        foto('peso-uma-serie')
        toca('Aquaman', 40)
        time.sleep(1)
        ao_topo('Todas as séries')
        toca('Todas as séries', 40)
        espera('Editora' if acha('Editora') else 'Título', 60)
        toca('Título', 40, exato=True)
        olha('ordenar por série', lambda: toca('Série', 40, exato=True), 'Sem agrupar', 90)
        time.sleep(3)
        toca('Sem agrupar', 40)
        olha('agrupar por série', lambda: toca('Por série', 40), 'Por série', 90)
        time.sleep(3)
        foto('peso-agrupadas')
        toca('Por série', 40)
        toca('Sem agrupar', 40)
        time.sleep(3)
        olha('buscar', lambda: (toca('Buscar', 40), escreve('aranha'), tecla(66, 1)), 'Busca', 90)
        time.sleep(2)
        foto('peso-busca')
        assert acha('Homem-Aranha') or acha('Aranha'), 'a busca não achou'
        tecla(4, 1)
        olha('Coleções', lambda: toca('Coleções', 40, exato=True), 'Nova coleção')
        olha('Pastas', lambda: (toca('Biblioteca', 40, exato=True), toca('Pastas', 40, exato=True)), 'Todas as histórias')
        foto('peso-inicio')

    @passo('uma pasta com mil HQs soltas, os detalhes e a leitura', 'peso')
    def _():
        if acha('Pasta COMICS'):
            toca('Pasta COMICS', 40)
        toca_rolando('Pasta Tudo solto', 6)
        espera('Herói Número 1', 60)
        time.sleep(3)
        paradas()
        foto('peso-soltas')
        olha('voltar da pasta', lambda: tecla(4, 1), 'Pasta Tudo solto')
        olha('entrar na pasta de mil', lambda: toca('Pasta Tudo solto', 40), 'Herói Número 1')
        olha('detalhes', lambda: segura('Herói Número 1', 40), 'Editar detalhes')
        time.sleep(2)
        foto('peso-detalhes')
        tecla(4, 1)
        toca('Herói Número 1', 40)
        time.sleep(4)
        ponto(300, 900, 2)
        foto('peso-lendo')
        olha('sair da leitura', lambda: tecla(4, 1))
        sem_queda()

    @passo('abrir o app outra vez, com a lista guardada', 'peso')
    def _():
        fecha()
        olha('abrir de novo', lambda: (abre(), toca('Biblioteca', 40, exato=True)), 'Todas as histórias', 90)
        time.sleep(8 * LENTO)
        olha('depois de abrir', lambda: None)
        foto('peso-de-novo')
        olha('Assistente', lambda: toca('Assistente', 40, exato=True), 'Roleta da sorte')
        olha('roleta', lambda: toca('Roleta da sorte', 40), 'Sortear em', 90)
        foto('peso-roleta')
        tecla(4, 1)
        sem_queda()

    @passo('nenhuma parada longa', 'peso')
    def _():
        t = ', '.join(f'{k} {v} ms' for k, v in sorted(piores.items(), key=lambda x: -x[1]))
        assert not {k: v for k, v in piores.items() if v > LIMITE}, t
        return t

    @passo('quando a tela trava, o app anota onde', 'peso')
    def _():
        fecha()
        abre()
        time.sleep(4)
        sh('am broadcast -a duo.trava --ei ms 6000')
        time.sleep(9)
        toca('Ajustes', 40)
        toca_rolando('Manutenção', 8)
        espera('Livre no tablet', 40)
        toca_rolando('Ver onde a tela travou', 5)
        espera('sem responder por', 40)
        t = [x for x in textos() if 'sem responder por' in x][0]
        foto('peso-onde-travou')
        print(t)
        assert 'App.travada' in t and 'Thread.sleep' in t, t
        tecla(4, 1)

    @passo('a hora de verão que não existe mais', 'peso')
    def _():
        antes = sh('getprop persist.sys.timezone').strip() or 'GMT'
        try:
            sh('settings put global auto_time 1')
            sh('setprop persist.sys.timezone America/Sao_Paulo')
            sh('am broadcast -a android.intent.action.TIMEZONE_CHANGED --es time-zone America/Sao_Paulo')
            time.sleep(2)
            fecha()
            abre()
            time.sleep(4)
            android = sh('date +%H:%M').strip()
            dele = sh('date +%s').strip()  # O relógio dele, e não o do computador: outro ensaio pode tê-lo mudado.
            certa = [time.strftime('%H:%M', time.gmtime((int(dele) if dele.isdigit() else time.time()) - 3 * 3600 + d)) for d in (-60, 0, 60)]
            na_tela = [t for t in textos() if re.fullmatch(r'\d\d:\d\d', t)]
            foto('peso-hora')
            assert na_tela and na_tela[0] in certa, f'na tela {na_tela}, certa {certa[1]}, Android {android}'
            return f'no app {na_tela[0]}, no Android {android}'
        finally:
            sh(f'setprop persist.sys.timezone {antes}')
            sh(f'am broadcast -a android.intent.action.TIMEZONE_CHANGED --es time-zone {antes}')
