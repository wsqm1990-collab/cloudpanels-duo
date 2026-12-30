#!/usr/bin/env python3
"""O controle que ele monta: em cada botão do jogo, o desenho que ele quer, no lugar e do tamanho que ele quer."""
import json
from mao import *
from PIL import Image
from jogos import SD, agora, abre_jogo, estante, jogando, muda, pausa, sai, topo
from ia import controle, d, inteiros, joga, no_jogo, no_menu, prefs

JOGO = 'Castelo Longe'
aqui = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')


def roupa():
    """O que ele escolheu para os botões deste jogo: {botão: (desenho, nome, cor)}."""
    r = [json.loads(v) for k, v in prefs().items() if k.startswith('roupa-')]
    assert len(r) <= 1, r
    return r[0] if r else None


def lugares(lado='pe'):
    r = [json.loads(v) for k, v in prefs().items() if re.fullmatch(rf'botoes-livre-(?!md-(seis-)?(pe|deitado)$).+-{lado}', k)]
    assert r, list(prefs())
    return r[-1]


def onde(q, larga=600, alta=1024):
    return round(q[0] * larga), round(q[1] * alta)


def pega(x, y, x1=None, y1=None, ms=420):
    """Toca, ou arrasta e solta."""
    if x1 is None:
        ponto(x, y, 1.2)
    else:
        mexe((0, ms, 40, lambda t: (x + (x1 - x) * min(1, t / (ms * .8)), y + (y1 - y) * min(1, t / (ms * .8)))))
        time.sleep(.5)


def escolhe(grupo, nome, foto_=None):
    """No catálogo aberto: o grupo pelo atalho, e o desenho."""
    toca(grupo, exato=True, depois=.9)
    if foto_:
        time.sleep(1.2)
        foto(foto_)
    toca(nome, exato=True, depois=1.3)


def passos(passo):
    @passo('meu: num jogo do dono, os botões do videogame viram os dele', 'meu')
    def _():
        sh(f'mkdir -p {SD}/Jogos')
        adb('push', f'{aqui}/assets/jogos/dragons-castle.md', f'{SD}/Jogos/{JOGO}.md')
        fecha()
        abre()
        toca('Todos os jogos', exato=True, depois=2)
        while acha('Avançar', exato=True):  # A lição da primeira vez.
            toca('Avançar', exato=True, depois=.8)
        if acha('Jogar', exato=True) and not acha('Adicionar jogos'):
            toca('Jogar', exato=True, depois=1.5)
        espera('Adicionar jogos')
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        espera(JOGO, 40)
        topo()
        abre_jogo(JOGO)
        controle()
        foto('meu-pagina')
        toca('Montar o meu controle', exato=True, depois=1.5)
        espera('Começar', exato=True)  # Na primeira vez, como se faz.
        time.sleep(4.4)
        foto('meu-primeira-vez')
        toca('Começar', exato=True, depois=1.5)
        espera('Toque num botão do jogo')
        foto('meu-bancada')
        assert roupa() == {}, roupa()
        # O A do Mega Drive: um toque, e o catálogo.
        pega(360, 796)
        espera('O que o A faz?')
        time.sleep(1.5)
        foto('meu-catalogo')
        escolhe('Luta', 'Soco', 'meu-catalogo-luta')
        espera('A   ·   Soco')
        foto('meu-soco')
        r = roupa()
        assert len(r) == 1 and list(r.values())[0][0] == 'punch', r

    @passo('meu: cada um no lugar e do tamanho que ele quer', 'meu')
    def _():
        r = roupa()
        q = lugares()
        soco = [k for k, v in q.items() if k.startswith('k') and abs(v[0] * 600 - 360) < 12 and abs(v[1] * 1024 - 780) < 30]
        assert len(soco) == 1, q
        antes = q[soco[0]]
        # Arrastado para longe, e depois aumentado com dois dedos.
        pega(*onde(antes), 470, 880)
        mexe((0, 500, 50, vai(440, 880, -50, 0)), (20, 500, 50, vai(500, 880, 50, 0)))
        time.sleep(.5)
        # Com ele na mão, os dois dedos podem estar longe de qualquer botão.
        q = lugares()
        mexe((0, 400, 50, vai(70, 960, -20, 0)), (20, 400, 50, vai(170, 960, 20, 0)))
        time.sleep(.5)
        assert acha('A   ·   Soco'), textos()[:8]
        # Os outros dois: o B pula, e o C é a espada.
        pega(*onde(q['k1']))
        espera('O que o B faz?')
        escolhe('Corpo', 'Pular')
        pega(*onde(q['k2']))
        espera('O que o C faz?')
        escolhe('Armas', 'Espada', 'meu-catalogo-armas')
        foto('meu-tres')
        q = lugares()
        agora_ = q[soco[0]]
        assert abs(agora_[0] * 600 - 470) < 8 and abs(agora_[1] * 1024 - 880) < 8, f'não ficou onde ele pôs: {antes} → {agora_}'
        assert agora_[2] > antes[2] * 1.5, f'não cresceu: {antes[2]} → {agora_[2]}'
        assert sorted(v[0] for v in roupa().values()) == ['jump', 'punch', 'sword'], roupa()
        return f"o soco foi de {onde(antes)} com {antes[2]:.0f} para {onde(agora_)} com {agora_[2]:.0f}"

    @passo('meu: nome e cor, e um botão novo que aperta vários', 'meu')
    def _():
        p = onde(lugares()[[k for k, v in lugares().items() if abs(v[0] * 600 - 470) < 8 and abs(v[1] * 1024 - 880) < 8][0]])
        pega(*p)
        espera('O que o A faz?')
        tecla(4, .8)
        toca('Nome e cor', exato=True, depois=1)
        for _ in range(8):
            tecla(67, .05)
        escreve('Bater')
        time.sleep(.6)
        foto('meu-nome-e-cor')
        if not acha('Cor 5', exato=True):  # Atrás do teclado, quando ele aparece.
            tecla(4, .8)
        toca('Cor 5', exato=True, depois=.4)
        toca('Salvar', exato=True, depois=1.2)
        espera('A   ·   Bater')
        assert any(v[1] == 'Bater' and v[2] != 0 for v in roupa().values()), roupa()
        toca('Novo botão', exato=True, depois=1.2)
        foto('meu-novo-botao')
        toca('A + B', exato=True, depois=1.5)
        espera('O que o A + B faz?')
        escolhe('Magia e itens', 'Magia')
        foto('meu-com-a-magia')
        assert len(roupa()) == 4 and 'magic' in [v[0] for v in roupa().values()], roupa()
        toca('Pronto', exato=True, depois=1)
        espera('Mudar o meu controle')
        foto('meu-pagina-depois')
        joga()
        time.sleep(1)
        foto('meu-jogando')

    @passo('meu: os botões dele mandam no jogo, em pé e deitado, e continuam depois de sair', 'meu')
    def _():
        # O de começar ainda é o do videogame. Na fase, a espada mexe no jogo.
        q = lugares()
        comeca = [onde(v) for k, v in q.items() if k == 'm0'][0]
        for _ in range(2):
            sh(f'input swipe {comeca[0]} {comeca[1]} {comeca[0]} {comeca[1]} 200')
            time.sleep(1.8)
        time.sleep(2)
        a = agora()
        pula = onde(q['k2'])  # O C é o que pula neste jogo, seja qual for o desenho dele.
        dedos(d(0, 'D', pula))
        time.sleep(.2)
        b = agora()
        foto('meu-apertou')
        dedos(d(0, 'U', pula))
        assert muda(a, b) > .006, f'o botão dele não fez nada no jogo: {muda(a, b):.4f}'
        gira(1)
        jogando()
        time.sleep(1)
        foto('meu-deitado')
        gira(0)
        jogando()
        sai()
        topo()
        abre_jogo(JOGO)
        time.sleep(1)
        foto('meu-de-volta')
        assert len(roupa()) == 4, roupa()

    @passo('meu: um desenho que ele fez vira o botão, recortado como uma figurinha', 'meu')
    def _():
        # A raposa que vem na galeria faz as vezes de um desenho dele.
        sai()
        fecha()
        abre()
        toca('Desenhar', depois=2.5)
        if acha('Galeria', exato=True):
            toca('Galeria', exato=True, depois=1.5)
        # O exemplo só vira um desenho dele depois de aberto.
        toca('Brisa, a raposa', depois=2.5)
        if acha('As três ferramentas'):
            toca('Pular', exato=True, depois=1)
        dispensa()
        espera('Camadas', exato=True)
        toca('Galeria', exato=True, depois=2)
        estante()
        topo()
        abre_jogo(JOGO)
        controle()
        no_menu('Mudar o meu controle', depois=1.5)
        q = lugares()
        pega(*onde(q['k2']))
        espera('O que o C faz?')
        toca('Meus', exato=True, depois=.8)
        toca('Um desenho meu', exato=True, depois=1)
        foto('meu-de-onde')
        toca('Um que eu fiz em Desenhar', exato=True, depois=2.5)
        foto('meu-os-desenhos')
        ponto(110, 330 if not acha('Toque no que vai para o botão.') else acha('Toque no que vai para o botão.')[1] + 90, 2.5)
        t = time.time()
        while not any(v[0].startswith('meu:') for v in roupa().values()):
            assert time.time() < t + 15, roupa()
            time.sleep(.6)
        time.sleep(.8)
        foto('meu-raposa')
        dele = sh(f'ls /data/data/{PKG}/files/sinais').split()
        assert len(dele) == 1 and dele[0].endswith('.png'), dele
        sh(f'cat /data/data/{PKG}/files/sinais/{dele[0]} > /data/local/tmp/figurinha.png; chmod 644 /data/local/tmp/figurinha.png')
        adb('pull', '/data/local/tmp/figurinha.png', f'{OUT}/figurinha.png')
        im = Image.open(f'{OUT}/figurinha.png').convert('RGBA')
        assert im.size == (156, 156) and im.getpixel((2, 2))[3] == 0, (im.size, im.getpixel((2, 2)))
        toca('Pronto', exato=True, depois=1)
        joga()
        time.sleep(1)
        foto('meu-jogando-com-a-raposa')

    @passo('meu: outro jogo não muda, e pôr tudo de volta é pôr tudo', 'meu')
    def _():
        controle()
        no_menu('Mudar o meu controle', depois=1.5)
        toca('Como veio', exato=True, depois=1)
        foto('meu-de-volta-como')
        toca('Também os desenhos que eu escolhi', exato=True, depois=1.5)
        assert roupa() == {}, roupa()
        foto('meu-como-veio')
        toca('Pronto', exato=True, depois=1)
        espera('Montar o meu controle')
        joga()
        sai()
        topo()
        abre_jogo("Dragon's Castle")
        assert len([k for k in prefs() if k.startswith('roupa-')]) == 1, list(prefs())
        controle()
        # Neste, que já vem com o controle dele, ele muda a partir do que há.
        no_menu('Montar o meu controle', depois=1.5)
        foto('meu-sobre-o-que-veio')
        toca('Pronto', exato=True, depois=1)
        joga()
        sai()

    @passo('meu: quem já estava aqui fica sabendo', 'meu')
    def _():
        fecha()
        f = f'/data/data/{PKG}/shared_prefs/prefs.xml'
        x = sh(f'cat {f}')
        assert '<int name="novidade" value="190"' in x, x[-900:]
        open('/tmp/prefs.xml', 'w').write(x.replace('<int name="novidade" value="190"', '<int name="novidade" value="180"'))
        adb('push', '/tmp/prefs.xml', '/data/local/tmp/prefs.xml')
        sh(f'cat /data/local/tmp/prefs.xml > {f}')
        abre()
        espera('Novo: um controle montado por você', 15, exato=True)
        time.sleep(4.4)
        foto('novidade-meu')
        toca('Ver a estante', exato=True, depois=1.5)
        espera('Adicionar jogos')
        fecha()
