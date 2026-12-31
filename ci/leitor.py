"""O leitor: HQs fechadas em bloco, balões que chegam mais perto, quem é quem, ouvir com a tela apagada, e as dicas com as páginas
exatas de um volume. A IA e a enciclopédia são de mentira (tests/e2e/mesa.mjs); o que sairia do tablet fica guardado."""
from mao import *
from capas import folhas, qual
from conta import sem_queda

CHAVE = 'sk-ant-ensaio-0000000000000000000000'
DADOS = f'/data/data/{PKG}'
VALORES = ('Desligado', 'Ao tocar', 'Automático', 'Normal', 'Grande', 'Muito grande', 'Rápido', 'Lento')


def poe():
    """As HQs do ensaio, como se ele as tivesse importado."""
    d = f'{DADOS}/files/Imports'
    dono = [c for l in sh('ls -l /data/data').split('\n') if l.strip().endswith(PKG) for c in l.split() if re.match(r'u\d+_a\d+$', c)][0]
    sh(f'mkdir -p {d}')
    for f in sorted(glob.glob('/tmp/fechadas/aqui/*')):
        adb('push', f, f'{d}/{os.path.basename(f)}')
    sh(f"chown {dono}:{dono} {d} {d}/*; chmod 700 {d}; chmod 600 {d}/*; restorecon -R {d}")


def biblioteca():
    """Do começo até a biblioteca, passando pela tela de bloqueio se ela estiver ligada."""
    fecha()
    abre()
    destranca()
    toca('Biblioteca', exato=True)
    espera('Adicionar quadrinhos', 25)
    time.sleep(1.5)


def abre_hq(nome):
    """Da biblioteca até a página: a primeira vez, há um guia por cima dela."""
    biblioteca()
    toca('Todas as histórias   ', 40)
    toca_rolando(nome, 9, depois=2.5)
    if acha('Ler agora'):
        toca('Ler agora', depois=2.5)
    chega(None)
    if acha('Toque no lado direito'):
        ponto(300, 960, 1)


def chega(n, s=30):
    """Espera a página n, de zero, parada na tela. None: qualquer uma."""
    fim = time.time() + s * LENTO
    q = {}
    while time.time() < fim:
        try:
            q = folha()
            if 'first' in q and (n is None or q['first'] == n) and abs(q.get('slide', 0)) < 1:
                return q
        except AssertionError:
            pass
        time.sleep(.3)
    raise AssertionError(f'não chegou à página {n}: {q} {textos()[:12]}')


def qual_pagina(nome):
    """Que página de ensaio está na tela, comparada com o desenho dela."""
    time.sleep(.8)
    q = folha()
    x1, y1 = q['cx'] - q['w'] * q['z'] / 2, q['cy'] - q['h'] * q['z'] / 2
    return qual(foto(nome), (max(0, round(x1)), max(0, round(y1)), min(600, round(x1 + q['w'] * q['z'])), min(1024, round(y1 + q['h'] * q['z']))))


def barras(sim=True):
    for _ in range(4):
        if bool(acha('Páginas', exato=True)) == sim:
            return
        ponto(300, 660, 1)
    raise AssertionError(f'as barras não {"apareceram" if sim else "sumiram"}: {textos()[:14]}')


def vai_para(n):
    barras()
    toca('Páginas', exato=True, depois=1)
    toca_ultimo(f'1 a {TOTAL[0]}', .5) if acha(f'1 a {TOTAL[0]}') else None
    escreve(str(n))
    tecla(66, 1.2)
    chega(n - 1)
    barras(False)


TOTAL = [0]


def opcao(nome, novo):
    """Uma opção que mostra o valor de agora: toca nele, na linha do nome, e escolhe outro."""
    acha_rolando(nome, exato=True)
    raiz, melhor = tela(), None
    y = acha(nome, raiz, exato=True)[1]
    for e in raiz.iter('node'):
        if (e.get('text') or '') in VALORES:
            x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
            if x1 > 280 and (melhor is None or abs((y1 + y2) / 2 - y) < melhor[0]):
                melhor = (abs((y1 + y2) / 2 - y), (x1 + x2) // 2, (y1 + y2) // 2)
    assert melhor and melhor[0] < 90, f'não achei o valor de {nome!r}: {textos()[:30]}'
    ponto(melhor[1], melhor[2], .9)
    toca(novo, exato=True, depois=1)


def segura_em(x, y, ms=900):
    sh(f'input swipe {x} {y} {x} {y} {ms}')
    time.sleep(.7)


def na_folha(px, py):
    """Onde está na tela este ponto da página, em partes dela."""
    q = folha()
    return round(q['cx'] + (px - .5) * q['w'] * q['z']), round(q['cy'] + (py - .5) * q['h'] * q['z'])


def pedidos(que='ia'):
    return [l for l in mesa(get=1)['log'] if l.startswith(que)]


def acesa():
    return 'Awake' in sh('dumpsys power | grep mWakefulness=')


def chave():
    """Liga o assistente, na aba dele."""
    biblioteca()
    toca('Assistente', exato=True)
    toca('Digitar a chave', 20)
    espera('Salvar chave')
    escreve(CHAVE)
    toca('Salvar chave', depois=1)
    espera('Experimente perguntar', 30)


def passos(passo):
    @passo('leitor: um CB7 abre, com cada página no lugar dela', 'leitor')
    def _():
        fecha()
        poe()
        t = time.time()
        abre_hq('Bloco 24')
        q = chega(0)
        abriu = time.time() - t
        assert qual_pagina('cb7-1') == 1, 'a primeira não é a página 1'
        for n in (1, 2, 3):
            ponto(580, 520, .9)
            chega(n)
        assert qual_pagina('cb7-4') == 4, 'a quarta não é a página 4'
        TOTAL[0] = 24
        vai_para(24)
        assert qual_pagina('cb7-24') == 24, 'a última não é a página 24'
        tecla(4, 1.5)
        time.sleep(1)
        foto('cb7-na-biblioteca')
        sem_queda()
        return f'da biblioteca à página em {abriu:.0f} s; {q["w"]:.0f}×{q["h"]:.0f}'

    @passo('leitor: um CB7 que está no MEGA abre enquanto as outras páginas ainda vêm', 'leitor')
    def _():
        link = mesa(get=1)['link']
        biblioteca()
        if not acha('Colar link do MEGA'):
            toca('Adicionar quadrinhos')
        toca('Colar link do MEGA')
        espera('Abrir no tablet')
        escreve(link)
        tecla(66, 2)
        toca('Guardar no tablet', 40)
        espera('Omnibus', 40)
        mesa(clear=1)
        abre_hq('Nuvem 30')
        chega(0, 60)
        assert qual_pagina('cb7-mega-1') == 1, 'a primeira não é a página 1'
        TOTAL[0] = 30
        vai_para(30)
        assert qual_pagina('cb7-mega-30') == 30, 'a última não é a página 30'
        d = mesa(get=1)
        # Sem internet, continua a abrir: ela ficou toda aqui.
        mesa(set={'down': True})
        try:
            fecha()
            abre_hq('Nuvem 30')
            chega(29)
            ponto(20, 520, .9)
            chega(28)
            assert qual_pagina('cb7-sem-internet') == 29
        finally:
            mesa(set={'down': False})
        sem_queda()
        return f"{len([l for l in d['log'] if '/dl/' in l])} pedidos, {d['sent'] / 1024:.0f} KB"

    @passo('leitor: balões legíveis: o quadro inteiro, e depois os balões dele de perto, sem pular nenhum', 'leitor')
    def _():
        fecha()
        abre_hq('Farol 002')
        chega(0)
        ponto(580, 520, 1)
        chega(1)
        barras()
        toca('Balões', exato=True, depois=1)
        acha_rolando('Balões legíveis', exato=True)
        foto('legiveis-opcao')
        opcao('Balões legíveis', 'Muito grande')
        time.sleep(.6)
        foto('legiveis-ligado')
        for _ in range(3):
            if acha('Páginas', exato=True) or 'first' in folha() and not acha('Balões legíveis'):
                break
            tecla(4, .8)
        barras(False)
        q = chega(1)
        assert q['which'] == 0 and q['part'] == 0, f'não começou no primeiro quadro: {q}'
        # A letra da página tem 20 pontos de corpo numa folha de 1400 de largura: as maiúsculas, uns 14 e meio.
        letra = lambda q: 14.6 * q['w'] * q['z'] / 1400
        passos_, vistos = [(q['which'], q['part'], round(letra(q), 1))], set()
        foto('legiveis-quadro-1')
        for i in range(24):
            ponto(580, 520, 1.1)
            q = folha()
            if q['first'] != 1:
                break
            passos_.append((q['which'], q['part'], round(letra(q), 1)))
            if i < 7:
                foto(f'legiveis-passo-{i + 1}')
        assert q['first'] == 2, f'não chegou à página seguinte: {passos_}'
        perto = [p for p in passos_ if p[1] > 0]
        assert len(perto) >= 5 and {p[0] for p in perto} >= {0, 1, 2}, f'faltou chegar perto de algum: {passos_}'
        assert min(p[2] for p in perto) > 15, f'letras pequenas de perto: {passos_}'
        assert all(p[1] == 0 for p in passos_ if p[0] == 3), f'chegou perto onde ninguém fala: {passos_}'
        # Voltando, o mesmo caminho ao contrário.
        ponto(20, 520, 1.1)
        q = folha()
        assert q['first'] == 1 and q['which'] == passos_[-1][0], f'não voltou pelo fim: {q}'
        volta = []
        for _ in range(4):
            volta.append((q['which'], q['part']))
            ponto(20, 520, 1.1)
            q = folha()
        assert volta == [p[:2] for p in passos_[::-1]][:4], f'{volta} e não {passos_[::-1][:4]}'
        barras()
        foto('legiveis-barra')
        toca('Balões', exato=True, depois=1)
        opcao('Balões legíveis', 'Desligado')
        for _ in range(3):
            if not acha('Balões legíveis'):
                break
            tecla(4, .8)
        barras()
        if acha('Quadro ') or acha('Página toda'):
            toca('Quadro ' if acha('Quadro ') else 'Página toda', depois=1)
        sem_queda()
        return ' '.join(f'{a:.0f}.{b:.0f}' for a, b, c in passos_) + f'; letras de {min(p[2] for p in perto)} a {max(p[2] for p in perto)} pontos'

    @passo('leitor: traduzir: o botão explica, e sem a chave ele diz o que falta', 'leitor')
    def _():
        fecha()
        prefere('independent', guided=False)
        x = sh(f'cat {DADOS}/shared_prefs/independent.xml')
        assert 'baloesTraduz' not in x and '"quem"' not in x, 'já estava ligado sem ninguém pedir'
        abre_hq('Farol 002')
        vai_ate(0)
        barras()
        foto('traduzir-botao')
        toca('Mais', exato=True, depois=1)
        assert not acha('Ouvir e traduzir') and acha('Traduzir balões'), textos()[:20]
        foto('traduzir-mais')
        volta_a_pagina()
        barras()
        toca('Traduzir', exato=True, depois=1.2)
        espera('segure o dedo num balão', 5)
        time.sleep(1.4)
        foto('traduzir-explicacao')
        assert acha('Quem é?', exato=True) and acha('Traduzir para') and acha('Português', exato=True), textos()[:20]
        acha_rolando('Ligar o assistente')
        x = sh(f'cat {DADOS}/shared_prefs/independent.xml')
        assert 'name="baloesTraduz" value="true"' in x and 'name="quem" value="true"' in x, x[:900]
        volta_a_pagina()
        x, y = na_folha(.66, .14)
        segura_em(x, y)
        espera('Isto usa a chave da IA')
        foto('quem-sem-chave')
        toca('Ligar o assistente', depois=1.5)
        espera('Digitar a chave')
        sem_queda()

    @passo('leitor: a chave do assistente', 'leitor')
    def _():
        chave()

    @passo('leitor: traduzir: por escrito, com o texto original embaixo, e sem voz', 'leitor')
    def _():
        mesa(set={'falas': 'farol', 'leitor': 0, 'paginas': 0}, clear=1)
        fecha()
        prefere('independent', baloesTraduz=True, quem=False, guided=False)
        abre_hq('Farol 002')
        vai_ate(0)
        x, y = na_folha(.66, .14)
        segura_em(x, y)
        time.sleep(.4)
        foto('traduzir-lendo')
        p = espera('A Ondina Vale voltou a Port Cinnabar!', 30)
        q = espera('Ondina Vale is back in Port Cinnabar!', 5)
        assert q[1] > p[1], f'o texto original não está embaixo: {p} e {q}'
        time.sleep(2)
        foto('traduzir-escrita')
        assert not acha('Quem é?', exato=True) and not acha('Lia · falando'), 'mostrou os nomes sem ele querer'
        assert not acha('Ouvir', exato=True) and not acha('Parar', exato=True), 'abriu a voz'
        assert 'duo:ouvir' not in sh('dumpsys power'), 'começou a falar'
        l = pedidos()
        assert sum('ia pagina' in x for x in l) == 1 and not any('nomes' in x for x in l), l
        # Longe de qualquer balão, ele diz como é; o toque na página fecha.
        ponto(300, 860, .8)
        assert not acha('A Ondina Vale voltou'), 'o toque não fechou'
        x2, y2 = na_folha(.5, .985)
        segura_em(x2, y2)
        longe = acha('Nenhum balão aqui')
        foto('traduzir-longe')
        ponto(300, 760, .8)
        # Desligado, um dedo segurando não pergunta nada; de novo ligado, a página já lida não custa outra vez.
        barras()
        toca('Traduzir', exato=True, depois=.4)
        time.sleep(2.5)
        barras(False)
        segura_em(x, y)
        time.sleep(1.5)
        assert not acha('A Ondina Vale voltou'), 'traduziu desligado'
        ponto(300, 760, .8)
        volta_a_pagina()
        barras()
        toca('Traduzir', exato=True, depois=2.5)
        barras(False)
        segura_em(x, y)
        espera('A Ondina Vale voltou', 10)
        assert len(pedidos('ia pagina')) == 1, pedidos()
        sem_queda()
        return 'longe dos balões ele avisa' if longe else 'longe: ' + str(textos()[:4])

    @passo('leitor: quem é: segura num balão, vê os nomes, e o cartão conta quem é', 'leitor')
    def _():
        mesa(set={'falas': 'farol', 'leitor': 0, 'paginas': 0}, clear=1)
        fecha()
        prefere('independent', baloesTraduz=True, quem=True)
        abre_hq('Farol 002')
        vai_ate(0)
        x, y = na_folha(.66, .14)
        segura_em(x, y)
        time.sleep(.4)
        foto('quem-lendo')
        espera('A Ondina Vale voltou', 30)
        espera('Port Cinnabar', 30, exato=True)
        foto('quem-nomes')
        assert acha('Lia · falando'), textos()[:20]
        toca('Ondina Vale', exato=True, depois=.8)
        foto('quem-procurando')
        espera('Guarda o farol', 30)
        foto('quem-comeco')
        espera('O Primeiro Naufrágio', 40)
        time.sleep(.6)
        foto('quem-cartao')
        t = ' '.join(textos())
        assert 'Faroleira de Port Cinnabar' in t and 'Cresceu no farol' in t and 'A Volta' not in t, t[:900]
        toca_rolando('Outras histórias em que aparece', depois=1)
        espera('Farol #1: O Primeiro Naufrágio (1997)', 30)
        for _ in range(3):
            rola()
        time.sleep(.6)
        foto('quem-outras')
        t = ' '.join(textos())
        assert 'Farol #9' not in t, 'mostrou o que vem depois sem ele pedir'
        assert acha('Abrir', exato=True), f'a que ele tem não tem como abrir: {t[:900]}'
        assert 'Não está na sua biblioteca' in t, t[:900]
        toca_rolando('Mostrar as histórias depois desta', depois=1)
        acha_rolando('Farol #9: A Volta (1999)')
        foto('quem-depois')
        l = pedidos()
        assert sum('ia pagina' in x for x in l) == 0, f'leu de novo a página que já tinha: {l}'
        assert sum('nomes' in x for x in l) == 1 and sum('show_who' in x for x in l) == 1 and sum('show_past' in x for x in l) == 1, l
        # O segundo toque no mesmo balão não pergunta nada a ninguém.
        for _ in range(4):
            if acha('Páginas', exato=True) or not acha('Perguntar mais') and not acha('Depois desta'):
                break
            tecla(4, .8)
        mesa(clear=1)
        segura_em(x, y)
        espera('Port Cinnabar', 10, exato=True)
        toca('Ondina Vale', exato=True, depois=1)
        espera('Guarda o farol', 6)
        assert not pedidos() and not pedidos('wiki'), pedidos()
        toca_rolando('Perguntar mais ao assistente', depois=1.5)
        espera('Quem é Ondina Vale? Estou lendo', 15)
        foto('quem-assistente')
        sem_queda()

    @passo('leitor: quem é: um lugar sem artigo, um balão sem nomes, e os nomes acima do dedo', 'leitor')
    def _():
        abre_hq('Farol 002')
        vai_ate(0)
        x, y = na_folha(.66, .14)
        segura_em(x, y)
        toca('Port Cinnabar', 20, exato=True, depois=1)
        espera('o farol manda mais', 30)
        time.sleep(.5)
        foto('quem-lugar')
        volta_a_pagina()
        x, y = na_folha(.26, .07)
        segura_em(x, y)
        for _ in range(20):  # Com a tradução na tela, um balão sem nomes não diz mais nada.
            t = textos()
            if t and not any('Procurando nomes' in i or 'Traduzindo' in i for i in t) and not any('gina' in i for i in t[:1]):
                break
            time.sleep(1)
        foto('quem-sem-nomes')
        assert not acha('Quem é?', exato=True) and not acha('Nenhum nome neste balão'), textos()[:10]
        ponto(300, 760, .8)
        fecha()
        prefere('independent', baloesTraduz=False, quem=True)
        abre_hq('Farol 002')
        vai_ate(0)
        x, y = na_folha(.26, .07)
        segura_em(x, y)
        espera('Nenhum nome neste balão', 20)
        foto('quem-so-os-nomes')
        ponto(300, 760, .8)
        assert not acha('Nenhum nome neste balão'), 'o toque não fechou'
        x, y = na_folha(.33, .73)
        segura_em(x, y)
        p = espera('Tomas · falando', 20)
        foto('quem-acima')
        assert p[1] < y - 60, f'os nomes ficaram embaixo do dedo: {p} e {y}'
        # Virar a página leva os nomes embora.
        ponto(300, 1000, .8)
        ponto(580, 520, 1)
        chega(1)
        assert not acha('Tomas · falando')
        sem_queda()

    @passo('leitor: ouvir: parou com a tela, e ele escolhe continuar no escuro', 'leitor')
    def _():
        fecha()
        prefere('independent', vozPara='en', traduz=True, guided=False)
        prefere('tranca', jeito=1, agenda=2)
        mesa(clear=1)
        abre_hq('Farol 001')
        barras()
        toca('Mais', exato=True, depois=1)
        toca('Ler esta página em voz alta', depois=1)
        espera('Ondina', 40)
        sh('am broadcast -a duo.vigia')
        toca('Ouvir', exato=True, depois=2)
        assert acha('Parar', exato=True), f'não começou a ler: {textos()[:14]}'
        tecla(26, 2)
        assert not acesa(), 'a tela não apagou'
        time.sleep(2)
        tecla(26, 2)
        destranca()
        espera('A leitura parou', 15)
        foto('ouvir-parou')
        toca('Continuar com a tela apagada', depois=1.2)
        espera('Aperte o botão de ligar', 8)
        foto('ouvir-explicacao')
        tecla(4, 1)
        for _ in range(20):
            if any('com cenas' in x for x in pedidos('ia pagina')):
                break
            time.sleep(1)
        assert any('com cenas' in x for x in pedidos('ia pagina')), pedidos('ia pagina')
        # Com a tela acesa, o que cada quadro mostra só aparece se ele também ligar isso.
        toca('Opções de voz', exato=True, depois=1)
        foto('ouvir-opcoes')
        toca('Descrever as cenas com a tela acesa', exato=True, depois=1)
        tecla(4, 1)
        espera('Lia runs along the harbour wall', 30)
        foto('ouvir-cenas')
        toca('Opções de voz', exato=True, depois=1)
        toca('Descrever as cenas com a tela acesa', exato=True, depois=1)
        tecla(4, 1)
        sem_queda()

    @passo('leitor: ouvir: no escuro a leitura segue de página em página, e a tela de bloqueio tem os botões', 'leitor')
    def _():
        acorda()
        if acha('Ouvir', exato=True):
            toca('Ouvir', exato=True, depois=2)
        assert acha('Parar', exato=True), textos()[:14]
        assert 'duo:ouvir' in sh('dumpsys power'), 'nada segura o tablet acordado'
        assert PKG in sh('dumpsys notification | grep NotificationRecord'), f'sem notificação: {sh("dumpsys notification")[:900]}'
        antes = folha()['first']
        sh('am broadcast -a duo.vigia')
        tecla(26, 1.5)
        assert not acesa(), 'a tela não apagou'
        t = time.time()
        while folha()['first'] < antes + 2:
            assert time.time() - t < 150 * LENTO, f'no escuro, ficou na página {folha()["first"]}'
            time.sleep(1)
            if time.time() - t > 100:
                sh('am broadcast -a duo.vigia')
        foi = time.time() - t
        assert not acesa(), 'a tela acendeu sozinha'
        assert 'duo:ouvir' in sh('dumpsys power'), 'deixou o tablet dormir no meio'
        tecla(26, 2)
        espera('Deslize para abrir', 12, exato=True)
        time.sleep(.6)
        foto('ouvir-tela-de-bloqueio')
        espera('Farol 001 (1997)')
        toca('Pausar', exato=True, depois=1.2)
        p = folha()['first']
        time.sleep(5)
        assert folha()['first'] == p and acha('Ouvir', exato=True), 'não pausou'
        toca('Próxima página', exato=True, depois=1.5)
        assert folha()['first'] == p + 1, f'não passou a página: {folha()}'
        foto('ouvir-pausada')
        toca('Página anterior', exato=True, depois=1.5)
        assert folha()['first'] == p, f'não voltou a página: {folha()}'
        toca('Ouvir', exato=True, depois=2)
        assert acha('Pausar', exato=True), textos()[:10]
        # Acesa e com a tela de bloqueio na frente, a página também vira sozinha no fim. Um toque na imagem: a tela não apaga.
        t = time.time()
        while folha()['first'] == p:
            assert time.time() - t < 120 * LENTO, 'com a tela de bloqueio na frente, parou no fim da página'
            sh('input tap 300 420')
            time.sleep(3)
        assert acesa() and acha('Pausar', exato=True), textos()[:10]
        destranca()
        espera('Opções de voz', 12, exato=True)
        assert acha('Parar', exato=True), f'parou ao abrir: {textos()[:14]}'
        foto('ouvir-de-volta')
        l = pedidos('ia pagina')
        assert any('com cenas' in x for x in l), l
        sem_queda()
        return f'duas páginas em {foi:.0f} s no escuro; {len(l)} páginas lidas pela IA'

    @passo('leitor: ouvir: sem internet ela espera, e continua sozinha', 'leitor')
    def _():
        acorda()
        toca_se('Parar')
        toca_se('Fechar')
        fecha()
        prefere('tranca', jeito=0)
        abre_hq('Farol 002')
        vai_ate(1)
        sh(f'rm -f {DADOS}/files/vozes/*')
        barras()
        toca('Mais', exato=True, depois=1)
        mesa(set={'down': True})
        try:
            toca('Ler esta página em voz alta', depois=3)
            toca_se('Ouvir')
            espera('Sem resposta da internet', 15) if not acha('Parar', exato=True) else None
            toca_se('Ouvir')
            espera('Ela continua sozinha', 25)
            foto('ouvir-sem-internet')
        finally:
            mesa(set={'down': False})
        espera('6 falas', 40)
        assert acha('Parar', exato=True), f'não voltou a ler: {textos()[:14]}'
        toca('Parar', exato=True, depois=1)
        toca('Fechar', exato=True, depois=1.5)
        assert 'duo:ouvir' not in sh('dumpsys power'), 'fechada, ainda segura o tablet acordado'
        sem_queda()

    @passo('leitor: dica detalhada: uma coleção feita aqui, com um volume grande', 'leitor')
    def _():
        acorda()
        biblioteca()
        toca('Todas as histórias   ', 40)
        toca('Selecionar', exato=True)
        for n in ('Farol 001 (1997). ', 'Saga Omnibus 1. ', 'Saga Omnibus 3. ', 'Volume com pastas (TPB). '):
            toca_rolando(n)
        toca('Adicionar à coleção')
        toca('Nova coleção')
        escreve('Farol em ordem')
        tecla(66, 1.5)
        colecao()
        segura('Saga Omnibus 1')
        acha_rolando('Dica detalhada, com as páginas exatas')
        foto('dica-detalhes')
        sem_queda()

    @passo('leitor: dica detalhada: um volume do MEGA sendo lido, e ele para no meio', 'leitor')
    def _():
        mesa(set={'leitor': 0, 'delay': 150}, clear=1)
        toca_rolando('Dica detalhada, com as páginas exatas', depois=1)
        espera('meio dólar')
        espera('vem do MEGA: 377 MB')
        foto('dica-antes')
        toca('Começar', exato=True, depois=.2)
        # Lendo as páginas, a conexão fica lenta: a tela só pode ser vista de fora quando passa um segundo sem mudar.
        fim = time.time() + 90 * LENTO
        while not any('Lendo o volume: página' in x for x in textos_ja()):
            assert time.time() < fim, f'não chegou às páginas: {textos_ja()[:20]}'
            time.sleep(.3)
        mesa(set={'delay': 2500})
        espera('Lendo o volume: página', 30)
        foto('dica-lendo')
        tecla(4, 1)
        espera('Lendo o volume: página', 5)
        assert PKG in sh('dumpsys notification | grep NotificationRecord'), 'sem notificação'
        assert 'duo:volume' in sh('dumpsys power'), 'nada segura o tablet acordado'
        foto('dica-na-colecao')
        toca('Parar', exato=True, depois=.4)
        fim = time.time() + 40 * LENTO
        while acha('Parar', exato=True):
            assert time.time() < fim, f'não parou: {textos()[:20]}'
        mesa(set={'delay': 60})
        foto('dica-parada')
        assert 'duo:volume' not in sh('dumpsys power'), 'parada, ainda segura o tablet acordado'
        assert not pedidos('ia leitor'), pedidos('ia leitor')
        sem_queda()

    @passo('leitor: dica detalhada: a IA falha uma vez, e nada do que já foi feito se perde', 'leitor')
    def _():
        mesa(set={'leitor': 0, 'volume': 'cai', 'delay': 60}, clear=1)
        segura('Saga Omnibus 3')
        toca_rolando('Dica detalhada, com as páginas exatas', depois=1)
        espera('meio dólar')
        toca('Começar', exato=True, depois=1)
        # A primeira resposta dela não serve: ele fica sabendo, e as folhas já prontas ficam.
        espera('Dica detalhada, com as páginas exatas', 120)
        l = pedidos('ia leitor')
        assert l == ['ia leitor folhas'], l
        folhas_ = sh(f'ls {DADOS}/cache/volumes/*').split()
        assert sum('folha-' in x for x in folhas_) == 3, folhas_

    @passo('leitor: dica detalhada: as páginas exatas, e o cartão dela', 'leitor')
    def _():
        mesa(clear=1)
        toca_rolando('Dica detalhada, com as páginas exatas', depois=1)
        toca('Começar', exato=True, depois=1)
        espera('Leia as páginas 5 a 24 e 45 a 56', 120)
        time.sleep(1)
        foto('dica-pronta')
        l = pedidos('ia leitor')
        assert l == ['ia leitor folhas', 'ia leitor perto', 'ia leitor set_tip'], l
        assert acha_rolando('Fazer a dica detalhada de novo')
        assert not sh(f'ls {DADOS}/cache/volumes').strip(), 'as folhas ficaram ocupando espaço'
        toca_rolando('na página 5', depois=3)
        TOTAL[0] = 60
        chega(4)
        if acha('Toque no lado direito'):
            ponto(300, 960, 1)
        barras()
        foto('dica-no-leitor')
        espera('Dica: 1 de 20')
        toca('Páginas', exato=True, depois=2.5)
        foto('dica-paginas')
        tecla(4, .8)
        vai_para(24)
        ponto(580, 520, .7)
        p = espera('Ir para a página 45', 10)
        foto('dica-fim-da-parte')
        ponto(p[0], p[1], 1)
        chega(44)
        barras()
        toca('Dica: 1 de 12', depois=1)
        espera('Páginas 45 a 56')
        foto('dica-partes')
        toca('Páginas 5 a 24   ·   Farol #1', exato=True, depois=1)
        chega(4)
        sem_queda()

    @passo('leitor: dica detalhada: um volume que já diz onde começa cada capítulo não precisa ser olhado', 'leitor')
    def _():
        colecao()
        mesa(clear=1)
        segura('Volume com pastas')
        toca_rolando('Dica detalhada, com as páginas exatas', depois=1)
        toca('Começar', exato=True, depois=1)
        espera('Leia as páginas 5 a 8', 60)
        l = pedidos('ia leitor')
        assert l == ['ia leitor set_tip'], l
        foto('dica-por-pastas')
        tecla(4, 1)
        time.sleep(1)
        foto('dica-colecao')
        sem_queda()


def toca_se(alvo):
    if acha(alvo, exato=True):
        toca(alvo, exato=True, depois=1.5)


def vai_ate(n):
    """De onde ele parou até a página n, uma de cada vez."""
    q = chega(None)
    for _ in range(14):
        if q['first'] == n:
            return
        ponto(580 if q['first'] < n else 20, 520, 1.1)
        q = folha()
    raise AssertionError(f'não chegou à página {n}: {q}')


def volta_a_pagina():
    """Fecha o que estiver aberto por cima da página, sem sair dela."""
    for _ in range(5):
        t = textos()
        if not t or all('gina' in x for x in t[:2]) or acha('Páginas', exato=True):
            break
        tecla(4, .8)
    chega(None, 6)
    if acha('Páginas', exato=True):
        barras(False)


def acorda():
    """A tela acesa e aberta, como quer que o passo de antes a tenha deixado."""
    if not acesa():
        tecla(26, 2)
    destranca()


def destranca():
    if acha('Deslize para abrir', exato=True):
        sh('input swipe 300 760 300 330 220')
        time.sleep(1.2)


def colecao():
    biblioteca()
    toca('Coleções', exato=True)
    toca('Farol em ordem', 20)
    espera('Todas as coleções', 20)
    time.sleep(1.2)
