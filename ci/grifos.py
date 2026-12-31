"""Os livros, a segunda parte: as palavras na mão dele (cores, anotações, a lista e o arquivo), a busca, o que se pergunta ao assistente,
e o livro lido em voz alta, também com a tela apagada. Os livros vêm do cartão; a IA é de mentira (tests/e2e/mesa.mjs)."""
import subprocess
from mao import *
from conta import sem_queda
from leitor import acesa, acorda, destranca
import livros
from livros import PRONTOS, SD, barras, contadas, inicio, lendo, livro, onde, pintado

CHAVE = 'sk-ant-ensaio-0000000000000000000000'
INGLES, CASMURRO = 'The Lamp at Harrow Point', 'Dom Casmurro'
AMARELO, VERDE = (0xff, 0xdf, 0x6b), (0xa9, 0xe0, 0x8f)


def abre_livro(nome):
    inicio()
    toca('Livros', exato=True, depois=2)
    if acha('Um lugar só para eles'):
        toca('Começar', exato=True, depois=1)
    espera('Adicionar livros', 20)
    livro(nome)
    toca(nome, depois=1)
    lendo(60)
    time.sleep(1)


def mao_():
    """O que está na mão dele: as palavras, como as diz quem lê a tela."""
    for e in tela().iter('node'):
        d = e.get('content-desc') or ''
        x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
        if d and x2 - x1 >= 590 and y2 - y1 > 900:
            return d
    return ''


def segura(x, y, ms=900):
    sh(f'input swipe {x} {y} {x} {y} {ms}')
    time.sleep(1)


def pedidos(que):
    return [x for x in mesa(get=1)['log'] if x.startswith(que)]


def quanto(nome, cor):
    try:
        return pintado(nome, cor)[2]
    except AssertionError:
        return 0


def passos(passo):
    @passo('grifos: uma palavra na mão, a cor, as pontas, e o grifo que continua depois de fechar', 'grifos')
    def _():
        sh(f'mkdir -p {SD}/Livros')
        for n in ('Dom Casmurro - Machado de Assis.epub', f'{INGLES}.epub', 'Romance em PDF.pdf'):
            adb('push', f'{PRONTOS}/{n}', f'{SD}/Livros/{n}')
        abre_livro(CASMURRO)
        segura(300, 415)
        w = mao_()
        assert w and ' ' not in w, f'na mão: {w!r}'
        foto('grifos-na-mao')
        for x in ('Significado', 'Traduzir'):
            assert acha(x, exato=True), textos()
        # A ponta do fim, puxada para duas linhas abaixo.
        raio = pintado('grifos-pontas', (0x22, 0x56, 0x8f))
        assert raio[2] > 150, f'as pontas não aparecem: {raio}'
        p = fim_da_mao()
        sh(f'input swipe {p[0]} {p[1]} {p[0] + 60} {p[1] + 68} 700')
        time.sleep(1.2)
        mais = mao_()
        assert mais.startswith(w) and len(mais) > len(w) + 20, f'{w!r} virou {mais!r}'
        foto('grifos-duas-linhas')
        toca('Grifar de amarelo', exato=True, depois=1.5)
        a = quanto('grifos-amarelo', AMARELO)
        assert a > 4000, f'nada ficou amarelo: {a}'
        assert not mao_(), 'continuou na mão'
        # Um toque nele, no meio da página, mostra de novo o que dá para fazer; outra cor.
        x, y, _ = pintado('grifos-onde', AMARELO)
        ponto(300, y, 1.2)
        assert mao_() == mais, mao_()
        toca('Grifar de verde', exato=True, depois=1.5)
        assert quanto('grifos-verde', VERDE) > 4000 and quanto('grifos-sem-amarelo', AMARELO) < 400
        fecha()
        abre_livro(CASMURRO)
        assert quanto('grifos-voltou', VERDE) > 4000, 'o grifo não ficou guardado'
        sem_queda()
        return f'«{mais}»'

    @passo('grifos: uma anotação, o sinal dela, a lista no Sumário, e o arquivo de texto', 'grifos')
    def _():
        segura(200, 755)
        w = mao_()
        toca('Escrever uma anotação', exato=True, depois=1.5)
        escreve('Lembrar disto')
        time.sleep(.5)
        foto('grifos-anotando')
        toca('Salvar', exato=True, depois=1.8)
        foto('grifos-anotado')
        barras()
        toca('Sumário', exato=True, depois=1)
        toca('Grifos', exato=True, depois=1)
        espera('Lembrar disto')
        assert acha(w), textos()
        foto('grifos-lista')
        toca('Salvar num arquivo', exato=True, depois=2)
        t = sh(f'cat "{SD}/Download/CLOUDE OS/"*.txt')
        assert 'Dom Casmurro' in t and 'Machado de Assis' in t and 'Lembrar disto' in t and w in t, t[:600]
        toca('Lembrar disto', depois=1.8)
        assert contadas()[0] == 1, onde()
        barras(False)
        sem_queda()
        return t.replace('\r', '').replace('\n', ' | ')[:200]

    @passo('grifos: a busca acha sem acento, mostra cada lugar, e leva até ele', 'grifos')
    def _():
        barras()
        toca('Procurar', exato=True, depois=1)
        escreve('denuncia')
        tecla(66, 2)
        fim = time.time() + 40 * LENTO
        while not acha(' lugares') or acha('Procurando'):
            assert time.time() < fim, textos()[:14]
            time.sleep(.6)
        foto('grifos-busca')
        t = textos()
        n = int(next(re.match(r'(\d+) lugares', x) for x in t if re.match(r'\d+ lugares', x)).group(1))
        assert n >= 3, t
        q = [x for x in t if 'denúncia' in x.lower() and len(x) > 30]
        assert q, t
        toca(q[-1][:40], depois=2)
        foto('grifos-achado')
        assert acha('Voltar para a página 1', exato=True), textos()[:10]
        assert contadas()[0] > 3, onde()
        # De volta à lista, sem procurar de novo.
        toca('Procurar', exato=True, depois=1)
        assert acha(f'{n} lugares'), textos()[:12]
        tecla(4, .8)
        barras(False)
        sem_queda()
        return f'{n} lugares'

    @passo('grifos: o que uma palavra quer dizer, a tradução, e quem é alguém, só pelo que ele já leu', 'grifos')
    def _():
        fecha()
        abre_livro(CASMURRO)
        # O dicionário que vem no app: na hora, sem chave e sem internet.
        segura(390, 380)
        assert mao_() == 'teoria', mao_()
        toca('Significado', exato=True, depois=1.5)
        espera('Dicionário Aberto', 15)
        foto('grifos-dicionario')
        t = ' '.join(textos())
        assert 'substantivo feminino' in t and 'Conhecimento' in t, t[:600]
        toca('O que quer dizer nesta frase', depois=1)
        espera('Perguntar ao assistente')
        foto('grifos-sem-chave')
        assert acha('Ligar o assistente') or acha('Conectar o assistente'), textos()
        tecla(4, .8)
        # A chave entra como ele a poria.
        fecha()
        abre()
        espera('Desenhar', 25)
        toca('Biblioteca', exato=True, depois=2)
        toca('Assistente', exato=True)
        toca('Digitar a chave', 20)
        espera('Salvar chave')
        escreve(CHAVE)
        toca('Salvar chave', depois=1)
        espera('Experimente perguntar', 30)
        mesa(clear=1)
        abre_livro(CASMURRO)
        # Uma palavra como está na frase, e a que o dicionário tem: de "casa" a "casar".
        segura(270, 482)
        foto('grifos-casa')
        toca('Significado', exato=True, depois=1.5)
        espera('O que quer dizer nesta frase', 15)
        foto('grifos-casa-casar')
        # "Se casa bem": o verbo vem antes da moradia.
        t = ' '.join(textos())
        assert 'Ligar por meio de casamento' in t, t[:600]
        assert not acha('Edifício para habitação') or acha('Edifício para habitação')[1] > acha('Ligar por meio de casamento')[1], t[:900]
        tecla(4, 1)
        segura(300, 415)
        w = mao_()
        toca('Significado', exato=True, depois=1.5)
        toca('O que quer dizer nesta frase', depois=1.5)
        foto('grifos-antes-de-perguntar')
        toca('Perguntar', exato=True, depois=2)
        espera('é o que faz a frase andar', 20)
        foto('grifos-significado')
        assert acha('Também pode ser') and acha('No lugar dela'), textos()
        tecla(4, 1)
        segura(300, 415)
        toca('Significado', exato=True, depois=1.5)
        toca('O que quer dizer nesta frase', depois=2)
        espera('é o que faz a frase andar', 10)
        assert len(pedidos('ia livro meaning')) == 1, pedidos('ia')
        tecla(4, 1)
        segura(300, 415)
        toca('Traduzir', exato=True, depois=2.5)
        espera('Uma tradução de ensaio', 20)
        foto('grifos-traducao')
        tecla(4, 1)
        # Alguém que já apareceu: procura o nome, e pergunta dele.
        barras()
        toca('Procurar', exato=True, depois=1)
        escreve('padua')
        tecla(66, 2)
        espera(' lugares', 30)
        time.sleep(2)
        q = [x for x in textos() if 'Pádua' in x and len(x) > 30]
        toca(q[-1][:36], depois=2.5)
        x, y, n = pintado('grifos-nome', (0xcd, 0xe8, 0x9d))
        segura(x, y)
        assert 'Pádua' in mao_(), mao_()
        foto('grifos-nome-na-mao')
        toca('Quem é?', exato=True, depois=2.5)
        espera('é a menina da casa ao lado', 30)
        foto('grifos-quem')
        assert acha('Só pelo que você já leu') and acha('Onde apareceu até aqui'), textos()
        tecla(4, 1)
        p = open(sorted(glob.glob('test-out/ia-livro-*-who.txt'))[-1]).read()
        assert 'Pádua' in p and 'before the place where the reader is' in p, p[:500]
        sem_queda()
        return f'«{w}»; ' + ', '.join(pedidos('ia livro'))

    @passo('grifos: ouvir: a frase acesa, a página que vai junto, e a tela apagada', 'grifos')
    def _():
        acorda()
        fecha()
        abre_livro(CASMURRO)
        barras()
        toca('Mais', exato=True, depois=1)
        toca('Ouvir o livro', exato=True, depois=1)
        espera('O tablet lê em voz alta')
        foto('grifos-ouvir-explica')
        toca('Ouvir', exato=True, depois=3)
        # Este Android só tem voz em inglês e em outros quatro idiomas: em português, ele diz o que falta.
        espera('O Android não tem voz em ', 15)
        foto('grifos-sem-voz')
        toca('Parar de ouvir', exato=True, depois=1)
        fecha()
        abre_livro(INGLES)
        barras()
        toca('Mais', exato=True, depois=1)
        toca('Ouvir o livro', exato=True, depois=3)
        assert acha('Parar', exato=True), textos()[:12]
        assert 'duo:ouvir' in sh('dumpsys power'), 'nada segura o tablet acordado'
        foto('grifos-ouvindo')
        time.sleep(7)
        foto('grifos-ouvindo-2')
        # Com a voz ligada, os botões de volume são dela: a página não vira.
        d = estado()
        tecla(24, .6)
        tecla(24, 1.2)
        foto('grifos-volume')
        time.sleep(2)
        assert estado() == d, f'os botões de volume viraram a página: {d} e {estado()}'
        sh('am broadcast -a duo.vigia')
        tecla(26, 2)
        assert not acesa(), 'a tela não apagou'
        fim = time.time() + 150 * LENTO
        while estado() == d:
            assert time.time() < fim, f'no escuro, ficou em {estado()}'
            time.sleep(3)
        e = estado()
        tecla(26, 2)
        espera('Deslize para abrir', 12, exato=True) if acha('Deslize para abrir', exato=True) else None
        foto('grifos-acesa')
        destranca()
        time.sleep(1.5)
        foto('grifos-ouvindo-3')
        if acha('Opções de ouvir'): toca('Opções de ouvir', depois=1)
        toca('Parar', exato=True, depois=1)
        assert acha('Ouvir', exato=True), textos()[:12]
        toca('Uma frase para a frente', exato=True, depois=1)
        foto('grifos-parado')
        toca('Parar de ouvir', exato=True, depois=1)
        assert 'duo:ouvir' not in sh('dumpsys power'), 'continuou segurando o tablet acordado'
        sem_queda()
        return f'de {d} a {e} com a tela apagada'


def fim_da_mao():
    """O meio da bolinha do fim das palavras: a cor dos links, a mais à direita e mais embaixo."""
    from PIL import Image
    im = Image.open(foto('grifos-bolinhas')).convert('RGB')
    w, h = im.size
    q = im.load()
    l = [(x, y) for y in range(60, h - 60) for x in range(w) if sum(abs(q[x, y][i] - (0x22, 0x56, 0x8f)[i]) for i in range(3)) < 40]
    baixo = max(y for _, y in l)
    pe = [(x, y) for x, y in l if y > baixo - 20]
    x = max(x for x, _ in pe) - 9
    return x, baixo - 9


def estado():
    """Onde o livro diz que está: o pedaço e a letra."""
    t = sh(f'cat /data/data/{PKG}/files/livros/livros.json; echo; cat /data/data/{PKG}/files/livros/mudados.json 2>/dev/null')
    n = lambda x, k: int((re.search(rf'"{k}":(\d+)', x) or [0, 0])[1])
    x = max((x for x in re.findall(r'\{[^{}]*\}', t) if INGLES in x), key=lambda x: n(x, 'r'), default='')
    return n(x, 'pa'), n(x, 'at')
