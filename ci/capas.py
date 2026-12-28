"""A capa verdadeira: a primeira página de cada HQ, também nos CBR que guardam as páginas fora de ordem."""
from mao import *
from conta import SENHA, biblioteca, sem_queda

HQS = ['Embaralhada 1', 'Embaralhada 2', 'Direita 3', 'Trocada 4', 'Zipada 5', 'Grande 6']
DADOS = f'/data/data/{PKG}'


def folhas():
    from PIL import Image
    r = {}
    for n in range(1, 61):
        r[n] = Image.open(f'tests/e2e/paginas/{n:03d}.jpg').convert('RGB')
    return r


def qual(f, caixa):
    """Que página de ensaio é a que está nesta parte da foto."""
    from PIL import Image, ImageChops, ImageStat
    x1, y1, x2, y2 = caixa
    im = Image.open(f).convert('RGB').crop(caixa).resize((104, 160))
    melhor = None
    for n, p in folhas().items():
        e = sum(ImageStat.Stat(ImageChops.difference(im, p.resize((104, 160)))).mean)
        if melhor is None or e < melhor[0]:
            melhor = (e, n)
    return melhor[1] if melhor[0] < 90 else 0


def capas(nome, quero, s=90):
    """Espera as capas da grade; devolve que página cada uma mostra."""
    fim = time.time() + s * LENTO
    while True:
        r = {}
        for parte in range(2):  # As duas fileiras não cabem juntas na tela.
            raiz = tela()
            f = foto(f'{nome}-{parte + 1}')
            for h in HQS:
                p = acha(h + '. ', raiz)
                if p:
                    x1, y1, x2, y2 = p[2:6]
                    alto = y1 + round((x2 - x1) * 1.5)
                    if alto < 950:
                        r[h] = qual(f, (x1 + 2, y1 + 2, x2 - 2, alto))
            if parte == 0:
                sh(f'input swipe 300 850 300 450 {int(500 * LENTO)}')
                time.sleep(1.2)
        sh(f'input swipe 300 450 300 950 {int(500 * LENTO)}')
        time.sleep(1)
        if len(r) == len(HQS) and all(r[h] == quero.get(h, 1) for h in HQS):
            return r
        if time.time() > fim:
            raise AssertionError(f'as capas ficaram nas páginas {r}')
        time.sleep(2)


def passos(passo):
    @passo('capas: a pasta com CBR fora de ordem mostra a primeira página de todos', 'capas')
    def _():
        print('     na ordem do arquivo:', mesa(conta={'embaralhadas': True, 'codigo': None})['ordem'])
        biblioteca()
        toca('Adicionar quadrinhos', 40)
        toca('Entrar no MEGA', 40, exato=True)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve(SENHA)
        tecla(66, 1)
        espera('contando as pastas de dentro', 120)
        toca('Fora de ordem', 40, exato=True)
        time.sleep(1)
        toca('Usar esta pasta', 40)
        espera('Embaralhada 1', 90)
        if acha('Ver em grade'):
            toca('Ver em grade')
        t = time.time()
        r = capas('capas', {})
        return f'{r}, em {time.time() - t:.0f} s'

    @passo('capas: abrir uma dessas começa na página 1, e as outras vêm na ordem', 'capas')
    def _():
        for h, total in (('Embaralhada 2', 20), ('Grande 6', 60)):
            toca(h + '. ', depois=4)
            if acha('Ler agora'):
                toca('Ler agora', depois=3)
            for _ in range(6):  # Os guias da primeira leitura.
                if qual(foto('leitura'), (0, 50, 600, 973)):
                    break
                ponto(300, 500, 1.2)
            for n in (1, 2, 3):
                fim = time.time() + 30
                while qual(foto(f'{h}-{n}'), (0, 50, 600, 973)) != n:
                    assert time.time() < fim, f'{h}: a página {n} não é ela'
                    time.sleep(1)
                if n < 3:
                    ponto(560, 520, 1.5)
            tecla(4, 1.5)
            if not acha('Embaralhada 1. '):
                tecla(4, 1.5)

    @passo('capas: as erradas, de antes desta versão, dão lugar às certas', 'capas')
    def _():
        fecha()
        ids = sh(f'ls {DADOS}/files/capas2').split()
        assert len(ids) >= 6, ids
        dono = sh(f'ls -l -d {DADOS}/files').split()
        # Como ficava: a capa e a primeira página guardadas eram uma página qualquer.
        adb('push', 'tests/e2e/paginas/017.jpg', '/data/local/tmp/errada.jpg')
        sh(f'mkdir {DADOS}/files/capas {DADOS}/cache/paginas')
        sh(f'chmod 777 {DADOS}/files/capas {DADOS}/cache/paginas')
        for i in ids:
            sh(f'cat /data/local/tmp/errada.jpg > {DADOS}/files/capas/{i}; cat /data/local/tmp/errada.jpg > {DADOS}/cache/paginas/{i}-0; rm {DADOS}/files/capas2/{i}; chmod 666 {DADOS}/files/capas/{i} {DADOS}/cache/paginas/{i}-0')
        sh(f'rm {DADOS}/cache/folhas/*')
        print('    ', dono[:3], sh(f'ls {DADOS}/files/capas').split()[:3])
        biblioteca()
        toca('Fora de ordem', 40, depois=2)
        # A do CBZ de verdade já era certa, e continua a que estava; aqui, por engano nosso, é a 17.
        r = capas('capas-de-novo', {'Zipada 5': 17})
        sobrou = sh(f'ls {DADOS}/cache/paginas 2>&1').strip()
        assert 'No such' in sobrou or not sobrou, f'as páginas de antes ficaram: {sobrou[:200]}'
        sem_queda()
        return str(r)
