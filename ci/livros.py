"""Os livros: a estante que se enche sozinha com os do MEGA e os do cartão, a leitura de cada tipo de arquivo, a letra, os capítulos, as
marcas, o PDF nos seus dois jeitos, e o que não abre. O MEGA é de mentira (tests/e2e/mesa.mjs); os livros são os de tests/livros."""
import shutil, zipfile
from mao import *
from conta import sem_queda

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
PRONTOS = f'{RAIZ}/tests/livros/prontos'
AQUI = '/tmp/livros'
SD = '/sdcard'
DADOS = f'/data/data/{PKG}/files/livros'
CASMURRO, MOBI, PDF, FOTO, TXT = 'Dom Casmurro - Machado de Assis.epub', 'Contos de Machado.mobi', 'Romance em PDF.pdf', 'Livro fotografado.pdf', 'Quincas de Ensaio.txt'


def conta():
    """A pasta que faz de conta que é o MEGA dele: livros em vários lugares, no meio de HQs e de outras coisas."""
    shutil.rmtree(AQUI, ignore_errors=True)
    for onde, nomes in (('Livros/Machado de Assis', [CASMURRO, MOBI, PDF]), ('Livros', ['O Farol 1.epub', 'O Farol 2.epub', FOTO]), ('Downloads', ['Trancado da loja.epub'])):
        os.makedirs(f'{AQUI}/{onde}', exist_ok=True)
        for n in nomes:
            shutil.copy(f'{PRONTOS}/{n}', f'{AQUI}/{onde}/{n}')
    # Um PDF numa pasta que nada diz; o mesmo livro outra vez; e um que só o Kindle abre.
    shutil.copy(f'{PRONTOS}/{FOTO}', f'{AQUI}/Manual da geladeira.pdf')
    os.makedirs(f'{AQUI}/Papelada')
    for n in ('Curso de canto.pdf', 'Curso de dança.pdf'):
        shutil.copy(f'{PRONTOS}/{FOTO}', f'{AQUI}/Papelada/{n}')
    # Um dos grandes, para quando o tablet está no chip: o mesmo romance com outro nome, e o que não se lê ocupando lugar.
    with zipfile.ZipFile(f'{PRONTOS}/{CASMURRO}') as z, zipfile.ZipFile(f'{AQUI}/Livros/Enciclopédia.epub', 'w') as g:
        for i in z.infolist():
            b = z.read(i)
            if i.filename.endswith('.opf'):
                b = b.replace(b'>Dom Casmurro<', '>Enciclopédia<'.encode()).replace(b'>Machado de Assis<', b'>Autor Grande<')
            g.writestr(i.filename, b)
        g.writestr('figuras.bin', os.urandom(4 << 20))
    os.makedirs(f'{AQUI}/Backup')
    shutil.copy(f'{PRONTOS}/{CASMURRO}', f'{AQUI}/Backup/{CASMURRO}')
    open(f'{AQUI}/Backup/Do Kindle novo.kfx', 'wb').write(b'CONT' + os.urandom(5000))


def inicio():
    fecha()
    abre()
    espera('Desenhar', 25)


def estante():
    """Do começo até a estante dos livros."""
    inicio()
    toca('Livros', exato=True, depois=2)
    if acha('Um lugar só para eles'):
        toca('Começar', exato=True, depois=1)
    espera('Adicionar livros', 20)


def livro(nome):
    """O livro na estante, onde quer que ela esteja."""
    return acha_rolando(nome)


def lendo(s=40):
    """O livro aberto: não há mais nada esperando, e a primeira explicação já passou."""
    fim = time.time() + s * LENTO
    while time.time() < fim:
        t = textos()
        if any('Como ler um livro' in x for x in t):
            foto('livros-explicacao')
            ponto(300, 500, 1)
            continue
        if not any('Abrindo' in x or 'Tirando as palavras' in x for x in t) and not acha('Adicionar livros'):
            return
        time.sleep(.7)
    raise AssertionError(f'o livro não abriu: {textos()[:12]}')


def barras(sim=True):
    for _ in range(4):
        if bool(acha('Sumário', exato=True)) == sim:
            return
        ponto(300, 520, .9)
    raise AssertionError(f'as barras não {"apareceram" if sim else "sumiram"}: {textos()[:14]}')


def onde():
    """O que as barras dizem de onde ele está: '3 de 120', ou '12%'."""
    barras()
    v = next((x for x in textos() if re.fullmatch(r'\d+ de \d+|\d+%', x)), None)
    assert v, textos()[:16]
    return v


def contadas(s=90):
    """Espera o livro saber quantas páginas tem."""
    fim = time.time() + s * LENTO
    while time.time() < fim:
        v = onde()
        if ' de ' in v:
            return tuple(map(int, v.split(' de ')))
        time.sleep(2)
        barras(False)
    raise AssertionError('não contou as páginas')


def aba(nome):
    """As quatro vistas da estante: o mesmo nome pode ser também o de uma pasta."""
    y = acha('Autores', exato=True)[1]
    for e in tela().iter('node'):
        if (e.get('text') or '') == nome:
            x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
            if abs((y1 + y2) // 2 - y) < 12:
                return ponto((x1 + x2) // 2, (y1 + y2) // 2, 1)
    raise AssertionError(f'sem a aba {nome}: {textos()[:16]}')


def pintado(nome, rgb, caixa=(30, 50, 580, 980), cheio=True):
    """Onde está, na página, o que tem esta cor: o meio dela. cheio: só o que é largo, e não uma letra."""
    from PIL import Image
    im = Image.open(foto(nome)).convert('RGB').crop(caixa)
    w, h = im.size
    p = im.load()
    s = {(x, y) for y in range(h) for x in range(w) if sum(abs(p[x, y][i] - rgb[i]) for i in range(3)) < 70}
    # A beirada de uma letra, sozinha, pode ter esta cor.
    l = [(x, y) for x, y in s if not cheio or (x - 2, y) in s and (x + 2, y) in s and (x, y - 2) in s and (x, y + 2) in s]
    assert l, f'nada desta cor em {nome}'
    return caixa[0] + sum(x for x, _ in l) // len(l), caixa[1] + sum(y for _, y in l) // len(l), len(l)


def tinta(nome, caixa=(40, 60, 560, 970)):
    """Quanto da página está escrito, de 0 a 1: numa em branco, quase nada."""
    from PIL import Image
    im = Image.open(foto(nome)).convert('L').crop(caixa)
    p = list(im.getdata())
    claro = sorted(p)[int(len(p) * .9)]
    return sum(abs(x - claro) > 60 for x in p) / len(p)


def passos(passo):
    @passo('livros: a porta no Início, a explicação, e a estante que se enche sozinha com os do MEGA', 'livros')
    def _():
        conta()
        mesa(conta={'pasta': AQUI, 'codigo': None})
        sh(f'mkdir -p {SD}/Livros "{SD}/Bluetooth"')
        adb('push', f'{PRONTOS}/{TXT}', f'{SD}/Livros/{TXT}')
        inicio()
        foto('livros-inicio')
        assert acha('Seus livros', exato=True) and acha('Suas HQs', exato=True), textos()[:20]
        toca('Livros', exato=True, depois=2.5)
        espera('Um lugar só para eles', 15)
        time.sleep(1.5)
        foto('livros-aula')
        toca('Começar', exato=True, depois=1.5)
        espera('Quincas de Ensaio', 30)
        foto('livros-so-cartao')
        toca('Adicionar livros', exato=True, depois=1)
        foto('livros-adicionar')
        toca('Do meu MEGA', exato=True, depois=1)
        espera('Entre uma vez com o e-mail', 20)
        toca('Entrar no MEGA', exato=True, depois=1.5)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve('senha-do-mega')
        tecla(66, 1)
        espera('Dom Casmurro', 120)
        time.sleep(6)
        foto('livros-estante')
        t = []
        for _ in range(3):
            t += textos()
            rola()
        junto = ' | '.join(t)
        for n in ('Dom Casmurro', 'Contos', 'O Farol, volume um', 'O Farol, volume dois', 'Romance em PDF', 'Livro fotografado', 'Quincas de Ensaio'):
            assert n in junto, (n, junto[:900])
        assert 'Manual da geladeira' not in junto and 'Saga Omnibus' not in junto and 'kfx' not in junto, junto[:900]
        assert len({x for x in t if x.startswith('Dom Casmurro')}) == 1, 'o mesmo livro apareceu duas vezes'
        sem_queda()

    @passo('livros: um EPUB vem do MEGA e abre; tocar e arrastar viram a página', 'livros')
    def _():
        estante()
        livro('Dom Casmurro')
        toca('Dom Casmurro', depois=1)
        lendo(60)
        time.sleep(1)
        a = tinta('livros-pagina-1')
        assert a > .02, f'a página está em branco: {a:.3f}'
        p = onde()
        barras(False)
        t0 = time.time()
        ponto(520, 600, .9)
        b = tinta('livros-pagina-2')
        assert b > .03, f'a segunda página está em branco: {b:.3f}'
        sh('input swipe 520 600 120 610 220')
        time.sleep(1)
        foto('livros-pagina-3')
        sh('input swipe 120 600 520 610 220')
        time.sleep(1)
        ponto(60, 600, 1)
        n, de = contadas()
        foto('livros-barras')
        assert n == 1, f'não voltou à primeira página: {n} de {de}'
        assert 40 < de < 160, de
        barras(False)
        for _ in range(3):
            tecla(25, .6)
        assert contadas()[0] == 4, onde()
        barras(False)
        sem_queda()
        return f'{de} páginas'

    @passo('livros: os capítulos, uma nota que aparece por cima, e a volta ao lugar', 'livros')
    def _():
        barras()
        toca('Sumário', exato=True, depois=1)
        espera('CAPÍTULO II · DO LIVRO')
        foto('livros-sumario')
        toca('CAPÍTULO II · DO LIVRO', depois=1.5)
        foto('livros-capitulo-2')
        assert acha('Voltar para a página 4', exato=True), textos()[:12]
        # O número pequeno de uma nota, na cor do que leva a algum lugar.
        for _ in range(4):
            try:
                x, y, n = pintado('livros-nota', (0x22, 0x56, 0x8f), cheio=False)
                break
            except AssertionError:
                ponto(570, 600, .9)
        else:
            raise AssertionError('a nota não está em nenhuma página do capítulo')
        ponto(x, y, 1.5)
        espera('Esta nota foi inventada', 10)
        foto('livros-nota-aberta')
        toca('Fechar', exato=True, depois=.8)
        # A figura, de perto: segurando nela.
        x, y, n = pintado('livros-figura', (0x8f, 0xaf, 0x87))
        assert n > 20000, n
        sh(f'input swipe {x} {y} {x} {y} 900')
        time.sleep(1.2)
        foto('livros-figura-de-perto')
        tecla(4, 1)
        for _ in range(3):
            if acha('Voltar para a página 4', exato=True):
                break
            ponto(30, 600, .8)
        toca('Voltar para', depois=1.5)
        assert contadas()[0] == 4, onde()
        barras(False)
        sem_queda()

    @passo('livros: a letra, as linhas, as margens e o fundo mudam na hora, no mesmo lugar', 'livros')
    def _():
        antes = contadas()
        toca('Letras e página', exato=True, depois=1.2)
        espera('Garamond', exato=True)
        foto('livros-letras')
        toca('Garamond', exato=True, depois=1.8)
        foto('livros-garamond')
        toca('Letras maiores', exato=True, depois=1.5)
        toca('Letras maiores', exato=True, depois=1.8)
        foto('livros-maior')
        toca('Página', exato=True, depois=.8)
        foto('livros-opcoes-pagina')
        toca('Noite', exato=True, depois=1.5)
        toca('Linhas abertas', exato=True, depois=1.2)
        foto('livros-noite')
        toca('Luz', exato=True, depois=.8)
        foto('livros-luz')
        toca('Fechar', exato=True, depois=1)
        depois = contadas()
        assert depois[1] > antes[1] * 1.15, f'com a letra maior, o livro não cresceu: {antes} e {depois}'
        foto('livros-noite-barras')
        toca('Página clara', exato=True, depois=1.2)
        barras(False)
        a = tinta('livros-clara-de-novo')
        assert a > .02, a
        x = sh(f'cat /data/data/{PKG}/shared_prefs/livros.xml')
        assert 'name="letra" value="1"' in x and 'name="tamanho" value="6"' in x, x[:600]
        sem_queda()
        return f'{antes[1]} páginas, e {depois[1]} com a letra maior'

    @passo('livros: marcar uma página, achar a marca, e continuar de onde parou depois de fechar', 'livros')
    def _():
        barras(False)
        for _ in range(3):
            tecla(25, .8)
        ponto(570, 20, 1)
        foto('livros-marcada')
        n, de = contadas()
        barras(False)
        tecla(25, .8)
        tecla(25, .8)
        barras()
        toca('Sumário', exato=True, depois=1)
        toca('Marcas', exato=True, depois=1)
        foto('livros-marcas')
        linhas = [x for x in textos() if len(x) > 40]
        assert linhas, textos()[:12]
        x = acha(linhas[0])
        ponto(x[0], x[1], 1.5)
        assert contadas()[0] == n, (onde(), n)
        barras(False)
        fecha()
        inicio()
        time.sleep(1.5)
        foto('livros-inicio-lendo')
        assert acha('Dom Casmurro') and acha('% lido'), textos()[:20]
        toca('Ler o livro', exato=True, depois=2.5)
        lendo()
        assert contadas()[0] == n, (onde(), n)
        barras(False)
        tecla(4, 1.5)
        espera('CONTINUAR LENDO', 10)
        foto('livros-estante-lendo')
        sem_queda()

    @passo('livros: MOBI, TXT, uma figura de perto, e o que é trancado diz por quê', 'livros')
    def _():
        estante()
        livro('Contos')
        toca('Contos', depois=1)
        lendo(60)
        assert tinta('livros-mobi') > .02
        ponto(520, 600, .8)
        tecla(4, 1.5)
        livro('Quincas de Ensaio')
        toca('Quincas de Ensaio', depois=1)
        lendo()
        assert tinta('livros-txt') > .02
        barras()
        toca('Sumário', exato=True, depois=1)
        espera('CAPÍTULO PRIMEIRO')
        foto('livros-txt-sumario')
        tecla(4, .8)
        barras(False)
        tecla(4, 1.5)
        livro('Trancado')
        toca('Trancado', depois=1)
        fim = time.time() + 60 * LENTO
        while not acha('protegido pela loja'):
            assert time.time() < fim, textos()[:14]
            time.sleep(1)
        foto('livros-trancado')
        tecla(4, 1)
        sem_queda()

    @passo('livros: um PDF: só as palavras, e as páginas como são', 'livros')
    def _():
        estante()
        livro('Romance em PDF')
        toca('Romance em PDF', depois=1)
        lendo(120)
        time.sleep(1)
        assert tinta('livros-pdf-palavras') > .02
        for _ in range(4):
            ponto(520, 600, .8)
        foto('livros-pdf-palavras-2')
        n, de = contadas()
        foto('livros-pdf-barras')
        toca('Página original', exato=True, depois=2.5)
        lendo()
        assert tinta('livros-pdf-pagina') > .02
        m, dm = contadas()
        assert dm == 30, (m, dm)
        toca('Só as palavras', exato=True, depois=2)
        lendo()
        k, dk = contadas()
        assert dk == de and abs(k - n) <= 2, f'saiu do lugar: {n} de {de}, e depois {k} de {dk}'
        barras(False)
        tecla(4, 1.5)
        livro('Livro fotografado')
        toca('Livro fotografado', depois=1)
        lendo(60)
        assert tinta('livros-pdf-foto') > .02
        assert contadas()[1] == 4, onde()
        sem_queda()
        return f'{de} páginas de palavras, das 30 do arquivo'

    @passo('livros: autores, séries, pastas, busca, favorito, e os que podiam ser qualquer coisa', 'livros')
    def _():
        estante()
        toca('Autores', exato=True, depois=1)
        espera('Machado de Assis')
        foto('livros-autores')
        assert acha('Machado de Assis')[1] < acha('Autora do Ensaio')[1] < acha('Autor não informado')[1], textos()[-12:]
        toca('Séries', exato=True, depois=1)
        toca('O Farol', exato=True, depois=1.2)
        foto('livros-serie')
        a, b = acha('O Farol, volume um'), acha('O Farol, volume dois')
        assert a and b and a[0] < b[0], (a, b)
        tecla(4, 1)
        toca('Pastas', exato=True, depois=1)
        foto('livros-pastas')
        aba('Livros')
        toca('Procurar', exato=True, depois=1)
        escreve('farol dois')
        tecla(66, 1.2)
        espera('O Farol, volume dois')
        assert not acha('Dom Casmurro. '), textos()[:12]
        foto('livros-busca')
        segura('O Farol, volume dois')
        time.sleep(1)
        foto('livros-detalhes')
        toca('Favoritar', exato=True, depois=1)
        toca('Limpar', exato=True, depois=1)
        toca('Favoritos', exato=True, depois=1)
        espera('O Farol, volume dois')
        # Um que ele já leu, sem ter lido aqui.
        segura('O Farol, volume dois')
        time.sleep(1)
        toca('Marcar como lido', exato=True, depois=1)
        toca('Por começar', exato=True, depois=1)
        assert not acha('O Farol, volume dois') and acha('O Farol, volume um'), textos()[-14:]
        x, y = acha('No tablet', exato=True)[:2]
        sh(f'input swipe {x} {y} {x - 300} {y} 400')
        time.sleep(.8)
        toca('Lidos', exato=True, depois=1)
        espera('O Farol, volume dois', 5)
        assert not acha('O Farol, volume um'), textos()[-14:]
        foto('livros-lidos')
        x, y = acha('Favoritos', exato=True)[:2]
        sh(f'input swipe {x} {y} {x + 300} {y} 400')
        time.sleep(.8)
        toca('Todos', exato=True, depois=.8)
        toca('Adicionar livros', exato=True, depois=1)
        toca('PDFs e textos de outras pastas', depois=1)
        toca('Manual da geladeira', depois=.8)
        foto('livros-quais')
        toca('Pôr na estante: 1', exato=True, depois=1.5)
        livro('Manual da geladeira')
        # A pasta inteira de uma vez, e o que chega nela depois vem sozinho.
        assert not acha('Curso de canto')
        toca('Adicionar livros', exato=True, depois=1)
        toca('PDFs e textos de outras pastas', depois=1)
        toca('Papelada', exato=True, depois=.8)
        foto('livros-pasta-inteira')
        toca('Curso de canto', depois=.6)
        espera('Pôr na estante: 1', 5)
        toca('Papelada', exato=True, depois=.6)
        toca('Pôr na estante: 2', exato=True, depois=1.5)
        mesa(conta={'nova': 'Curso de piano.pdf', 'em': '/Papelada'})
        toca('Adicionar livros', exato=True, depois=1)
        toca('Do meu MEGA', exato=True, depois=1)
        toca('Procurar novos agora', exato=True, depois=4)
        for n in ('Curso de canto', 'Curso de dança', 'Curso de piano'):
            livro(n)
        foto('livros-pasta-cresceu')
        toca('Mais opções', exato=True, depois=1)
        espera('Arquivos que não abrem aqui: 1')
        foto('livros-opcoes')
        tecla(4, 1)
        sem_queda()

    @passo('livros: deitado, duas páginas lado a lado; e sem internet, o que já veio abre', 'livros')
    def _():
        estante()
        # No chip, um livro grande só vem se ele quiser.
        sh('touch /data/local/tmp/chip; chmod 644 /data/local/tmp/chip')
        try:
            livro('Enciclopédia')
            toca('Enciclopédia', depois=1)
            espera('pela internet do chip', 10)
            foto('livros-chip')
            tecla(4, 1)
            assert acha('Enciclopédia. '), textos()[:20]
        finally:
            sh('rm /data/local/tmp/chip')
        estante()
        mesa(set={'down': True})
        try:
            sh('settings put system accelerometer_rotation 0')
            sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:1')
            time.sleep(2.5)
            foto('livros-deitado-estante')
            toca('Lendo', exato=True, depois=1)
            livro('Dom Casmurro')
            toca('Dom Casmurro', depois=1.5)
            lendo()
            time.sleep(1.5)
            foto('livros-deitado')
        finally:
            sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:0')
            mesa(set={'down': False})
        time.sleep(2.5)
        foto('livros-em-pe-de-novo')
        assert tinta('livros-em-pe') > .02
        tecla(4, 1.5)
        sem_queda()
