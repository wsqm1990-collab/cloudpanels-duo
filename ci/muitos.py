"""Uma conta com milhares de livros. A estante e a leitura não podem prender a tela: o vigia do app anota cada vez que ela fica parada."""
import random, shutil, zipfile
from mao import *
from conta import sem_queda
import livros
from livros import barras, estante, inicio, lendo
from ritmo import mede, rolar, tabela
from grifos import segura

AQUI, N = '/tmp/muitos', 5000
SILABAS = 'ba be bi bo ca co da de do fa fe ga go la le li lo ma me mi mo na ne no pa pe po ra re ri ro sa se si so ta te ti to va ve vi vo za'.split()
LIVRO = 'Aurora do Sertão'


def palavra(r, n):
    return ''.join(r.choice(SILABAS) for _ in range(n)).capitalize()


def monta():
    """Livros de verdade, pequenos, cada um com o nome e o autor dele por dentro."""
    r = random.Random(7)
    shutil.rmtree(AQUI, ignore_errors=True)
    gente = [f'{palavra(r, 2)} {palavra(r, 3)}' for _ in range(900)]
    texto = '<p>' + 'O dia nasceu devagar sobre a serra, e ninguém na casa tinha dormido. ' * 9 + '</p>'
    for i in range(N):
        quem = r.choice(gente)
        nome = LIVRO if i == 0 else f'{r.choice(["O ", "A ", "", ""])}{palavra(r, r.randint(2, 3))} {r.choice(["de", "do", "sem", "e"])} {palavra(r, 2)}'
        pasta = f'{AQUI}/Biblioteca/{quem[0]}/{quem}'
        os.makedirs(pasta, exist_ok=True)
        partes = 14 if i == 0 else 1
        with zipfile.ZipFile(f'{pasta}/{nome} - {quem}.epub', 'w', zipfile.ZIP_DEFLATED) as z:
            z.writestr('mimetype', 'application/epub+zip', zipfile.ZIP_STORED)
            z.writestr('META-INF/container.xml', '<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="c.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
            itens = ''.join(f'<item id="p{k}" href="p{k}.xhtml" media-type="application/xhtml+xml"/>' for k in range(partes))
            serie = f'<meta name="calibre:series" content="{palavra(r, 3)}"/><meta name="calibre:series_index" content="{r.randint(1, 9)}"/>' if i % 10 == 3 else ''
            z.writestr('c.opf', f'<?xml version="1.0" encoding="utf-8"?><package xmlns="http://www.idpf.org/2007/opf" version="2.0" unique-identifier="i"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>{nome}</dc:title><dc:creator>{quem}</dc:creator><dc:language>pt</dc:language><dc:identifier id="i">ensaio-{i}</dc:identifier>{serie}</metadata><manifest>{itens}</manifest><spine>' + ''.join(f'<itemref idref="p{k}"/>' for k in range(partes)) + '</spine></package>')
            for k in range(partes):
                z.writestr(f'p{k}.xhtml', f'<html xmlns="http://www.w3.org/1999/xhtml"><head><title>{nome}</title></head><body><h1>Capítulo {k + 1}</h1>{texto * (9 if i == 0 else 1)}</body></html>')


def paradas():
    """Quanto a tela ficou presa desde a última pergunta, em milésimos; e o que o app diz que demorou."""
    l = sh('logcat -d -v raw duo-parou:W duo:I *:S', timeout=60)
    sh('logcat -c')
    return [int(x) for x in re.findall(r'PAROU (\d+) ms', l)], [x.strip()[9:] for x in l.split('\n') if x.startswith('estante: ')]


def guardados():
    """O tamanho da lista inteira, e o da pequena, só com o que mudou."""
    t = {}
    for l in sh(f'ls -l /data/data/{PKG}/files/livros/').split('\n'):
        c = l.split()
        if len(c) > 5 and c[-1] in ('livros.json', 'mudados.json'):
            t[c[-1]] = int(next(x for x in reversed(c[:-1]) if x.isdigit()))
    assert t.get('livros.json', 0) > 100000, t
    return t


onde = {}


def passos(passo):
    @passo(f'muitos: uma conta com {N} livros chega, e a estante abre', 'muitos')
    def _():
        monta()
        mesa(conta={'pasta': AQUI, 'codigo': None})
        estante()
        sh('logcat -c')
        toca('Adicionar livros', exato=True, depois=1)
        toca('Do meu MEGA', exato=True, depois=1)
        toca('Entrar no MEGA', exato=True, depois=1.5)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve('senha-do-mega')
        tecla(66, 1)
        t = time.time()
        fim = t + 200 * LENTO
        while not any('No MEGA' in x for x in textos()):
            assert time.time() < fim, textos()[:14]
            time.sleep(1)
        levou = time.time() - t
        time.sleep(8)
        foto('muitos-estante')
        p, d = paradas()
        assert not p or max(p) < 1200, (p, d)
        return f'{levou:.0f} s até aparecerem; presa: {p}; {d}'

    @passo('muitos: rolar, a ordem, autores, séries, pastas e a busca', 'muitos')
    def _():
        dito = []
        for _ in range(4):
            rola()
        foto('muitos-rolou')
        dito.append(('rolar', paradas()))
        estante()
        for aba in ('Autores', 'Séries', 'Pastas', 'Livros'):
            livros.aba(aba)
            time.sleep(1.5)
            foto(f'muitos-{aba}')
            dito.append((aba, paradas()))
        for n, ordem in ((0, 'Título'), (1, 'Autor')):
            i = acha('Ordem: ')
            ponto(i[0], i[1], 1)
            toca(ordem, exato=True, depois=1.5)
            foto(f'muitos-ordem-{n}')
            dito.append((ordem, paradas()))
        toca('Procurar', exato=True, depois=1)
        escreve('aurora do sertao')
        tecla(66, 2)
        espera(LIVRO, 20)
        foto('muitos-busca')
        dito.append(('busca', paradas()))
        ruins = {k: p for k, (p, _) in dito if p and max(p) > 700}
        assert not ruins, (ruins, dito)
        sem_queda()
        return ' | '.join(f'{k}: {p} {d}' for k, (p, d) in dito)

    @passo('muitos: ler e virar páginas não prende a tela', 'muitos')
    def _():
        paradas()
        toca(LIVRO, depois=1)
        lendo(60)
        time.sleep(2)
        abriu = paradas()
        for _ in range(16):
            ponto(520, 600, .8)
        time.sleep(6)
        p, d = paradas()
        foto('muitos-lendo')
        assert not p or max(p) < 600, (p, d)
        onde['parou'] = livros.contadas()
        barras(False)
        time.sleep(3)
        sem_queda()
        return f'abrir: {abriu}; virar 16 páginas: {p} {d}; página {onde["parou"]}; {guardados()}'

    @passo('muitos: o app cai no meio da leitura, e abre no mesmo lugar', 'muitos')
    def _():
        fecha()
        sh('logcat -c')
        abre()
        espera('Desenhar', 25)
        t = time.time()
        toca('Livros', exato=True, depois=0)
        fim = time.time() + 90 * LENTO
        while not any('No MEGA' in x or 'No tablet' in x and x != 'No tablet' for x in textos()):
            assert time.time() < fim, textos()[:14]
            time.sleep(.5)
        levou = time.time() - t
        time.sleep(4)
        foto('muitos-de-novo')
        p, d = paradas()
        assert not p or max(p) < 900, (p, d)
        toca(LIVRO, depois=1)
        lendo(60)
        agora = livros.contadas()
        assert agora == onde['parou'], f'parou em {onde["parou"]}, e abriu em {agora}'
        sem_queda()
        return f'{levou:.1f} s; presa: {p}; {d}; {guardados()}; na mesma página, {agora}'

    @passo('muitos: quanto trabalho dá cada quadro, na estante e no livro', 'muitos')
    def _():
        antes = len(tabela)
        estante()
        time.sleep(5)
        mede('Livros: rolar a estante', rolar())
        mede('Livros: rolar outra vez, com as capas prontas', rolar())
        livros.aba('Autores')
        time.sleep(3)
        mede('Livros: rolar os autores', rolar())
        livros.aba('Livros')
        toca('Continuar lendo', depois=1)
        lendo(60)
        time.sleep(4)
        foto('muitos-ritmo-livro')
        mede('Livro: virar com um toque', lambda: [ponto(560, 600, .5) for _ in range(6)])
        time.sleep(2)
        mede('Livro: virar com o dedo', lambda: [(mexe((0, 240, 52, vai(520, 600, -1500, 30))), time.sleep(.6)) for _ in range(6)])
        time.sleep(2)
        mede('Livro: levar a página devagar', lambda: mexe((0, 1600, 52, vai(540, 600, -280, 10))), 1)
        segura(300, 300)
        time.sleep(1)
        mede('Livro: puxar a ponta do que está na mão', lambda: mexe((0, 1200, 52, vai(330, 330, 40, 260))), 1)
        foto('muitos-ritmo-mao')
        sem_queda()
        return ' · '.join(f"{nome}: {n['por']:.1f}, o pior {n['pior']:.1f}" for nome, n in tabela[antes:])
