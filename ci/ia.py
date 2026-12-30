#!/usr/bin/env python3
"""O controle feito para cada jogo: os botões que flutuam, o que a IA faz, o que ele pede de diferente, e onde os polegares dele
descansam. A IA é de mentira (tests/e2e/mesa.mjs); o pedido e a foto que sairiam do tablet ficam guardados."""
import json, math, os
import mao
from mao import *
from PIL import Image
from jogos import abre_jogo, agora, anda_no_disco, discos, estante, jogando, muda, pausa, sai, segura_em, topo

CHAVE = 'sk-ant-ensaio-0000000000000000000000'
# Deitado, na tela do Tab 3: onde o jogo aparece, sem os botões que ficam por cima dele à direita.
DEITADO = (112, 0, 700, 600)


def d(ms, acao, *onde, i=0):
    return (ms, acao, i, [(n, x, y, 16) for n, (x, y) in enumerate(onde)])


def prefs():
    import html
    return {k: html.unescape(v) for k, v in re.findall(r'<string name="([^"]+)">([^<]*)</string>', sh(f'cat /data/data/{PKG}/shared_prefs/controles.xml'))}


def inteiros(comeco):
    x = sh(f'cat /data/data/{PKG}/shared_prefs/controles.xml')
    return {k: int(v) for k, v in re.findall(r'<int name="([^"]+)" value="(-?\d+)"', x) if k.startswith(comeco)}


def no_jogo():
    """Fecha o que estiver aberto por cima do jogo."""
    for _ in range(8):
        t = textos()
        if t and all(mao.JOGO.match(x) for x in t):
            return jogando()
        if acha('Continuar', exato=True):
            toca('Continuar', exato=True, depois=.9)
        else:
            tecla(4, .8)
    raise AssertionError(f'não voltou ao jogo: {textos()[:20]}')


def controle():
    """A página do controle, com o jogo parado."""
    no_jogo()
    pausa()
    toca('Controle', exato=True, depois=.9)
    espera('Mudar o lugar e o tamanho dos botões')


def deitado(raiz=None):
    n = next(e for e in (tela() if raiz is None else raiz).iter('node') if e.get('bounds'))
    x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', n.get('bounds')))
    return x2 - x1 > y2 - y1


def no_menu(alvo, depois=.8):
    """Rola devagar: em pé o menu tem só a metade de baixo da tela; deitado, só o lado direito."""
    antes = None
    for _ in range(16):
        raiz = tela()
        de = deitado(raiz)
        p = acha(alvo, raiz, exato=True)
        if p and (p[1] < (545 if de else 960) or p[1] == antes):
            sh(f'input tap {p[0]} {p[1]}')
            time.sleep(depois)
            return p
        antes = p and p[1]
        sh('input swipe 800 480 800 280 300' if de else 'input swipe 300 900 300 690 300')
        time.sleep(.7)
    raise AssertionError(f'não achei no menu: {alvo!r}. Na tela: {textos()[:30]}')


def joga():
    no_jogo()


def direita(im):
    """Com o tablet deitado, a foto deste Android sai de lado."""
    return im.rotate(90, expand=True) if im.height > im.width else im


def recorte(arquivo, caixa):
    return direita(Image.open(arquivo).convert('RGB')).crop(caixa)


# O Dragon's Castle deitado: o botão grande onde o polegar descansa, o pulo ao lado dele, e o que começa, no alto.
GRANDE, PULO, COMECA = (906, 387), (794, 389), (982, 148)


def passos(passo):
    @passo('ia: quem já estava aqui fica sabendo', 'ia')
    def _():
        toca('Todos os jogos', exato=True, depois=1.2)
        while acha('Avançar', exato=True):
            toca('Avançar', exato=True, depois=.8)
        if acha('Jogar', exato=True) and not acha('Adicionar jogos'):
            toca('Jogar', exato=True, depois=1.5)
        espera('Adicionar jogos')
        fecha()
        f = f'/data/data/{PKG}/shared_prefs/prefs.xml'
        x = sh(f'cat {f}')
        assert '<int name="novidade" value="190"' in x, x[-900:]
        open('/tmp/prefs.xml', 'w').write(x.replace('<int name="novidade" value="190"', '<int name="novidade" value="160"'))
        adb('push', '/tmp/prefs.xml', '/data/local/tmp/prefs.xml')
        sh(f'cat /data/local/tmp/prefs.xml > {f}')
        abre()
        espera('Novo: você escolhe como andar', 15, exato=True)
        time.sleep(5)
        foto('novidade-andar')
        for x in ('Novo: tudo vai junto com o seu dedo', 'Novo: um controle montado por você'):  # As novidades seguintes, uma em cada vez.
            toca('Depois', exato=True, depois=1)
            fecha()
            abre()
            espera(x, 15, exato=True)
        toca('Ver a estante', exato=True, depois=1.5)
        espera('Adicionar jogos')

    @passo('ia: um jogo que veio no app já tem o seu: os botões flutuam, com o desenho do que fazem', 'ia')
    def _():
        abre_jogo("Dragon's Castle")
        controle()
        foto('ia-pagina-do-controle')
        no_menu('Flutuantes', depois=1.2)
        assert prefs().get([k for k in prefs() if k.startswith('estilo-')][0]) == 'livre', prefs()
        foto('ia-pagina-flutuantes')
        no_menu('O que cada botão faz', depois=1.2)
        espera('Bate com a vassoura')
        foto('ia-o-que-cada-um-faz')
        tecla(4, .7)
        joga()
        time.sleep(1)
        foto('ia-flutuantes-em-pe')
        gira(1)
        jogando()
        time.sleep(1.5)
        foto('ia-flutuantes-deitado')

    @passo('ia: o direcional fica parado no lugar, e os botões mandam no jogo', 'ia')
    def _():
        # Deitado: o START e o MENU do jogo ficam no alto, à direita; o botão grande, onde o polegar descansa.
        no_jogo()
        segura_em(*COMECA, 200)
        time.sleep(1.5)
        segura_em(*COMECA, 200)
        time.sleep(3)
        foto('ia-na-fase')
        a = direita(agora())
        dedos(d(0, 'D', (200, 387)))
        time.sleep(1.5)
        foto('ia-direcional-apertado')
        dedos(d(0, 'U', (200, 387)))
        b_ = direita(agora())
        assert muda(a, b_, DEITADO) > .03, 'o direcional não moveu ninguém'
        # O botão grande, apertado, e o pulo, que fica em volta dele.
        dedos(d(0, 'D', GRANDE))
        time.sleep(.25)
        foto('ia-botao-apertado')
        dedos(d(0, 'U', GRANDE))
        time.sleep(.6)
        return f'a imagem mudou {muda(a, b_, DEITADO):.0%} com o direcional'

    @passo('ia: para andar ele escolhe: o direcional, o analógico, que fica parado ou vem até o dedo, ou os dois', 'ia')
    def _():
        def fala_de(o_que):
            t = [x for x in textos() if mao.JOGO.match(x)]
            assert t and (o_que in t[0] or mao.fala.IDIOMA != 'pt'), (o_que, t)

        controle()
        no_menu('Os dois', depois=1.2)
        foto('ia-andar-escolha')
        no_menu('Trocar o grande pelo pequeno', depois=1.2)
        foto('ia-andar-trocado')
        joga()
        time.sleep(1)
        foto('ia-andar-os-dois-trocado')
        fala_de('direcional e analógico à esquerda')
        assert 7 in inteiros('andar-').values(), inteiros('andar-')
        controle()
        no_menu('Trocar o grande pelo pequeno', depois=1.2)
        joga()
        time.sleep(1)
        foto('ia-andar-os-dois')
        controle()
        no_menu('Analógico', depois=1.2)
        joga()
        fala_de('analógico à esquerda')
        a = direita(agora())
        dedos(d(0, 'D', (140, 387)), d(80, 'M', (170, 387)), d(160, 'M', (196, 387)))
        time.sleep(1.5)
        foto('ia-analogico-no-lugar')
        dedos(d(0, 'U', (196, 387)))
        b_ = direita(agora())
        assert muda(a, b_, DEITADO) > .03, 'o analógico não moveu ninguém'
        controle()
        no_menu('O analógico vem até o dedo', depois=.8)
        joga()
        a = direita(agora())
        # Bem longe de onde ele estava desenhado: ele vem até aqui.
        dedos(d(0, 'D', (260, 300)), d(80, 'M', (230, 302)), d(160, 'M', (195, 304)))
        time.sleep(1.6)
        foto('ia-analogico-vem')
        dedos(d(0, 'U', (195, 304)))
        assert muda(a, direita(agora()), DEITADO) > .03, 'o analógico não veio até o dedo'
        controle()
        no_menu('O analógico vem até o dedo', depois=.8)
        no_menu('Andar assim em todos os jogos', depois=.8)
        assert inteiros('andar').get('andar') == 2, inteiros('andar')
        no_menu('Andar assim em todos os jogos', depois=.8)
        assert 'andar' not in inteiros('andar'), inteiros('andar')
        controle()
        no_menu('Direcional', depois=1.2)
        joga()
        fala_de('direcional à esquerda;')

    @passo('ia: o nome some de cada botão depois que ele o aprende', 'ia')
    def _():
        antes = recorte(foto('ia-nomes-antes'), (850, 330, 962, 444))
        for i in range(7):
            segura_em(*GRANDE, 70)
            time.sleep(.12)
        time.sleep(.5)
        depois = recorte(foto('ia-nomes-depois'), (850, 330, 962, 444))
        assert muda(antes, depois, (0, 0, *antes.size)) > .02, 'o botão grande continua com o nome'
        pausa()
        u = [v for k, v in prefs().items() if k.startswith('uso-')]
        assert u and '6' in u[0], u
        joga()
        gira(0)

    @passo('ia: sem a chave, ele fica sabendo onde ligar a IA', 'ia')
    def _():
        controle()
        toca('Criar controle com IA', exato=True, depois=1.5)
        espera('Precisa de internet e da sua chave da IA, com crédito.')
        time.sleep(2)
        foto('ia-sem-chave')
        toca('Ligar a IA', exato=True, depois=2.5)
        espera('Digitar a chave', 25)
        toca('Digitar a chave')
        espera('Salvar chave')
        escreve(CHAVE)
        toca('Salvar chave', depois=3)
        fecha()
        abre()
        estante()

    @passo('ia: ela olha o jogo e faz o controle, ele confere e usa', 'ia')
    def _():
        mesa(set={'controle': 'calma', 'controles': 0}, clear=1)
        abre_jogo("Dragon's Castle")
        controle()
        toca('Criar controle com IA', exato=True, depois=1.2)
        espera('Nome do jogo')
        foto('ia-antes-de-criar')
        toca_rolando('Criar o controle', exato=True, depois=.4)
        espera('Fazendo o controle…', 5)
        foto('ia-espera')
        espera('Usar este controle', 25, exato=True)
        time.sleep(1.2)
        foto('ia-o-que-veio')
        rola()
        foto('ia-o-que-veio-lista')
        t = ' '.join(textos())
        assert 'Voar' not in t, 'um botão que o videogame não tem'
        pedido = open(f'{OUT}/ia-controle-1.txt', encoding='utf-8').read()
        assert 'Samsung Galaxy Tab 3 7.0' in pedido and "Dragon's Castle" in pedido and 'Mega Drive' in pedido, pedido[:600]
        assert '154 x 90 mm' in pedido, re.findall(r'The screen is [^.]*', pedido)
        assert os.path.getsize(f'{OUT}/ia-controle-1.jpg') > 2000
        toca_rolando('Usar este controle', exato=True, depois=1.2)
        espera('Onde os seus polegares descansam?', exato=True)  # Só na primeira vez.
        foto('ia-oferta-das-maos')
        toca('Agora não', exato=True, depois=1.2)
        jogando()
        time.sleep(.8)
        foto('ia-usando')
        p = prefs()
        plano = json.loads([v for k, v in p.items() if k.startswith('plano-')][0])
        assert [x['label'] for x in plano['buttons']] == ['Bater', 'Mágica', 'Pular', 'Pausar'], plano
        assert mesa(get=1)['log'][-1].startswith('ia com chave')

    @passo('ia: ele pede uma mudança: fugir, um golpe em sequência e um botão que fica ligado', 'ia')
    def _():
        controle()
        toca('Controle deste jogo', exato=True, depois=1.2)
        espera('Pedir uma mudança')
        foto('ia-deste-jogo')
        toca_rolando('Pedir uma mudança', exato=True, depois=1)
        espera('O que você quer diferente?')
        campo = [e for e in tela().iter('node') if e.get('class') == 'android.widget.EditText'][0]
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', campo.get('bounds')))
        ponto((x1 + x2) // 2, (y1 + y2) // 2, .8)
        escreve('um botao para fugir')
        foto('ia-o-que-mudar')
        toca('Pedir à IA', exato=True, depois=.5)
        espera('Usar este controle', 25, exato=True)
        assert 'um botao para fugir' in open(f'{OUT}/ia-controle-2.txt', encoding='utf-8').read()
        assert '"label"' in open(f'{OUT}/ia-controle-2.txt', encoding='utf-8').read(), 'ela não ficou sabendo do que ele já tinha'
        foto('ia-mudado')
        toca_rolando('Usar este controle', exato=True, depois=1.2)
        gira(1)
        jogando()
        time.sleep(1.2)
        foto('ia-mudado-deitado')
        plano = json.loads([v for k, v in prefs().items() if k.startswith('plano-')][0])
        assert [x['label'] for x in plano['buttons']] == ['Bater', 'Mágica', 'Pular', 'Fugir', 'Girar', 'Guardar', 'Pausar'], plano
        gira(0)

    @passo('ia: ajustar às mãos: ele toca onde os polegares caem, e os botões vão para lá', 'ia')
    def _():
        no_jogo()
        gira(1)
        controle()
        no_menu('Ajustar às minhas mãos', depois=1)
        espera('O seu polegar direito')
        foto('ia-maos-1')
        dedos(d(0, 'D', (850, 330)), d(120, 'M', (852, 332)))
        foto('ia-maos-tocando')
        dedos(d(0, 'U', (852, 332)))
        time.sleep(.6)
        espera('Agora o esquerdo')
        foto('ia-maos-2')
        segura_em(180, 360, 200)
        time.sleep(1)
        espera('Os botões foram até os seus polegares')
        foto('ia-maos-3')
        assert prefs()['maos-deitado'] == '172 268 180 240', prefs()['maos-deitado']
        toca('Pronto', exato=True, depois=1)
        joga()
        foto('ia-maos-jogando')

    @passo('ia: mudar de lugar um botão que flutua, e esconder outro', 'ia')
    def _():
        controle()
        no_menu('Mudar o lugar e o tamanho dos botões', depois=1)
        ponto(852, 332, .6)
        espera('Bater', exato=True)
        foto('ia-mudar-de-lugar')
        dedos(d(0, 'D', (852, 332)), d(100, 'M', (800, 380)), d(220, 'M', (700, 440)), d(400, 'M', (690, 450)), d(520, 'U', (690, 450)))
        time.sleep(.5)
        foto('ia-mudou-de-lugar')
        toca('Pronto', exato=True, depois=1)
        joga()
        foto('ia-no-lugar-novo')
        gira(0)

    @passo('ia: a internet cai, a chave não vale, ela não conhece o jogo: ele fica sabendo', 'ia')
    def _():
        no_jogo()
        for modo, frase in (('nada', 'A IA respondeu sem nenhum botão'), ('sem-credito', 'sem crédito')):
            mesa(set={'controle': modo})
            controle()
            toca('Controle deste jogo', exato=True, depois=1)
            toca_rolando('Pedir uma mudança', exato=True, depois=1)
            toca('Pedir à IA', exato=True, depois=.5)
            espera('O controle não veio', 30)
            espera(frase, 5)
            foto(f'ia-{modo}')
            toca('Fechar', exato=True, depois=.8)
        # Ela não aceita a forma pedida: o app pede de novo, só com palavras. E desta vez é um palpite.
        mesa(set={'controle': 'palpite'})
        controle()
        toca('Controle deste jogo', exato=True, depois=1)
        toca_rolando('Pedir uma mudança', exato=True, depois=1)
        toca('Pedir à IA', exato=True, depois=.5)
        espera('A IA não conhece este jogo', 30)
        foto('ia-palpite')
        toca_rolando('Deixar para lá', exato=True, depois=.8)
        mesa(set={'controle': 'sem-forma'})
        controle()
        toca('Controle deste jogo', exato=True, depois=1)
        toca_rolando('Pedir uma mudança', exato=True, depois=1)
        toca('Pedir à IA', exato=True, depois=.5)
        espera('Usar este controle', 30, exato=True)
        foto('ia-sem-forma')
        toca_rolando('Deixar para lá', exato=True, depois=.8)

    @passo('ia: ele fecha a espera e continua jogando; o controle chega e espera por ele', 'ia')
    def _():
        mesa(set={'controle': 'demora'})
        controle()
        toca('Controle deste jogo', exato=True, depois=1)
        toca_rolando('Pedir uma mudança', exato=True, depois=1)
        toca('Pedir à IA', exato=True, depois=.5)
        espera('Fazendo o controle…', 5)
        tecla(4, .8)
        joga()
        fim = time.time() + 70
        while not any('O controle deste jogo está pronto' in x for x in textos_ja()):  # Ele joga, e o aviso aparece por cima do jogo.
            assert time.time() < fim, textos_ja()[:12]
            time.sleep(.3)
        foto('ia-chegou-jogando')
        controle()
        toca('Ver o controle novo', exato=True, depois=1.2)
        espera('Usar este controle', exato=True)
        toca_rolando('Usar este controle', exato=True, depois=1)
        jogando()

    @passo('ia: voltar aos botões do videogame, e apagar o controle', 'ia')
    def _():
        controle()
        no_menu('Do videogame', depois=1)
        joga()
        foto('ia-de-volta-ao-videogame')
        controle()
        no_menu('Flutuantes', depois=1)
        joga()
        foto('ia-de-volta-aos-flutuantes')
        controle()
        toca('Controle deste jogo', exato=True, depois=1)
        toca_rolando('Apagar este controle', exato=True, depois=1)
        toca('Apagar', exato=True, depois=1)
        espera('Criar controle com IA')
        joga()
        # A página rolou muitas vezes com o dedo em cima da régua da força: ela não pode ter mudado.
        assert 'name="forca' not in sh(f'cat /data/data/{PKG}/shared_prefs/controles.xml'), 'a régua mudou só de passar o dedo'
        assert not [k for k in prefs() if k.startswith('plano-')], prefs().keys()
        sai()

    @passo('ia: o controle que veio com cada jogo livre, em pé e deitado', 'ia')
    def _():
        for nome in ('Super Tilt Bro', 'Horizontal Shooter', 'Renegade Rush', 'The Hat Chooses the Wizard', 'Data Storm', '2048 2600'):
            abre_jogo(nome)
            controle()
            no_menu('Flutuantes', depois=1)
            joga()
            time.sleep(1.2)
            foto('ia-flutuante-' + nome.lower().replace(' ', '-'))
            gira(1)
            jogando()
            time.sleep(1.2)
            foto('ia-flutuante-deitado-' + nome.lower().replace(' ', '-'))
            gira(0)
            sai()

    @passo('ia: num jogo dele, antes de pedir à IA, flutuam as letras do videogame', 'ia')
    def _():
        aqui = os.path.dirname(os.path.abspath(__file__))
        J = os.path.join(aqui, '..', 'assets', 'jogos')
        discos()
        open('/tmp/ps1/letras.cue', 'w').write(open('/tmp/ps1/anda-novo.cue').read().replace('anda-novo.bin', 'Letras Disco.bin'))
        sh('mkdir -p /sdcard/Jogos/Letras')
        for de, para in ((f'{J}/old-towers.md', 'Letras Mega.md'), (f'{J}/horizontal-shooter.sfc', 'Letras Super.sfc'), ('/tmp/ps1/anda-novo.bin', 'Letras Disco.bin'), ('/tmp/ps1/letras.cue', 'Letras Disco.cue')):
            adb('push', de, f'/sdcard/Jogos/Letras/{para}')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        time.sleep(3)
        espera('Adicionar jogos', 60)
        for nome in ('Letras Mega', 'Letras Super', 'Letras Disco'):
            topo()
            abre_jogo(nome)
            controle()
            no_menu('Flutuantes', depois=1)
            assert not acha('O que cada botão faz') and not acha('Nomes nos botões'), textos()[:30]
            joga()
            time.sleep(1.2)
            foto('ia-' + nome.lower().replace(' ', '-'))
            gira(1)
            jogando()
            time.sleep(1.2)
            foto('ia-deitado-' + nome.lower().replace(' ', '-'))
            gira(0)
            sai()

    @passo('ia: num jogo de luta, os golpes ficam em duas fileiras, com a força marcada', 'ia')
    def _():
        mesa(set={'controle': ''})
        topo()
        abre_jogo('Letras Super')
        controle()
        toca('Criar controle com IA', exato=True, depois=1.2)
        toca_rolando('Criar o controle', exato=True, depois=.4)
        espera('Usar este controle', 25, exato=True)
        foto('ia-luta-o-que-veio')
        toca_rolando('Usar este controle', exato=True, depois=1.2)
        jogando()
        time.sleep(1)
        foto('ia-luta-em-pe')
        gira(1)
        jogando()
        segura_em(*COMECA, 200)
        time.sleep(3)
        foto('ia-luta-deitado')
        plano = json.loads([v for k, v in prefs().items() if k.startswith('plano-')][0])
        assert plano['arrangement'] == 'rows' and [x['strength'] for x in plano['buttons']] == [1, 2, 3, 1, 2, 3, 0, 0], plano
        gira(0)
        sai()

    @passo('ia: no PlayStation, o jogo que quer o analógico ganha o analógico: pouco é pouco, tudo é tudo', 'ia')
    def _():
        mesa(set={'controle': ''})
        topo()
        abre_jogo('Letras Disco')
        controle()
        toca('Criar controle com IA', exato=True, depois=1.2)
        toca_rolando('Criar o controle', exato=True, depois=.4)
        espera('Usar este controle', 25, exato=True)
        espera('A IA conhece um pouco deste jogo')
        foto('ia-disco-o-que-veio')
        toca_rolando('Usar este controle', exato=True, depois=1.2)
        jogando()
        time.sleep(2)
        # Os dois, com o analógico maior: foi o que a IA disse deste jogo.
        assert mao.fala.IDIOMA != 'pt' or any('direcional e analógico' in x for x in textos()), textos()
        foto('ia-disco-em-pe')
        r = anda_no_disco((140, 782), 83, (257, 873), 61)
        gira(1)
        jogando()
        time.sleep(1.2)
        foto('ia-disco-deitado')
        gira(0)
        sai()
        return r
