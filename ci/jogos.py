#!/usr/bin/env python3
"""Jogar: a estante, os jogos livres nos seis motores, os botões na tela e o controle de verdade, o menu, salvar, voltar no
tempo, girar, o que vem do cartão e do MEGA, a tranca, e o que acontece quando um motor cai."""
from PIL import Image, ImageChops
import mao
from mao import *
from tranca import digita, acesa

LIVRES = ['2048 2600', 'Data Storm', "Dragon's Castle", 'Horizontal Shooter', 'Miniplanets', 'Old Towers', 'Ralph 4', 'Renegade Rush', 'Shock Lobster', 'Super Tilt Bro', 'The Hat Chooses the Wizard', 'Tobu Tobu Girl Deluxe']
CASA = f'/data/data/{PKG}/files/jogos'
SD = '/sdcard'


def estante():
    """Na estante, no alto, com todos."""
    fecha()
    sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:0')
    abre()
    espera('Desenhar', exato=True)
    toca('Todos os jogos', exato=True, depois=1.2)
    espera('Adicionar jogos')


def topo():
    for _ in range(4):
        sh('input swipe 300 330 300 900 160')
        time.sleep(.25)
    time.sleep(.5)


def processo(fim=':jogo'):
    return [l.split()[1] for l in sh('ps').split('\n') if l.split() and l.split()[-1] == PKG + fim]


def agora():
    """Uma foto que não fica guardada."""
    sh('screencap -p /data/local/tmp/g.png')
    adb('pull', '/data/local/tmp/g.png', '/tmp/agora.png')
    return Image.open('/tmp/agora.png').convert('RGB').copy()


def cores(im, caixa):
    im = im.crop(caixa)
    return len(im.resize((im.width // 4, im.height // 4), Image.NEAREST).getcolors(1 << 20) or [])


def muda(a, b, caixa=(16, 34, 584, 440)):
    """Quanto uma foto do jogo difere da outra, de 0 a 1."""
    d = ImageChops.difference(a.crop(caixa), b.crop(caixa)).convert('L')
    h = d.histogram()
    return sum(h[24:]) / (d.width * d.height)


VIDRO = {'deitado': (260, 60, 760, 540)}


def jogando(s=40, caixa=(40, 60, 560, 420)):
    """O jogo abriu: os botões estão na tela, e a imagem apareceu."""
    fim = time.time() + s * LENTO
    t = []
    while time.time() < fim:
        t = textos_ja()
        assert 'Este jogo não abriu' not in t, 'o motor recusou o jogo'
        if any(x.startswith('Controle: direcional') for x in t) and processo() and not any('Sair do jogo' == x for x in t):
            im = agora()
            if cores(im, caixa) > 3:
                return im
        time.sleep(.5)
    raise AssertionError(f'o jogo não apareceu: {t[:20]}')


def abre_jogo(nome, vezes=6):
    p = acha_rolando(nome, vezes, exato=True)
    ponto(p[0], (p[3] + p[5]) // 2 if p[5] - p[3] > 100 else p[1] - 80, .4)
    return jogando()


def segura_em(x, y, ms, largura=16):
    dedos((0, 'D', 0, [(0, x, y, largura)]), (ms, 'U', 0, [(0, x, y, largura)]))


def pausa():
    tecla(4, .9)
    espera('Sair do jogo', exato=True)


def continua():
    toca('Continuar', exato=True, depois=.7)
    jogando()


def sai():
    if not acha('Sair do jogo', exato=True):
        tecla(4, .9)
    toca('Sair do jogo', exato=True, depois=1.5)
    espera('Adicionar jogos')
    time.sleep(1.2)
    assert not processo(), 'o processo do jogo continuou'


def arquivos(pasta):
    return [x for x in sh(f'ls {pasta}').split('\n') if x and 'No such' not in x]


def passos(passo):
    @passo('jogar: na primeira vez, a lição em quatro páginas', 'jogos')
    def _():
        espera('Desenhar', exato=True)
        time.sleep(2)
        foto('inicio-com-jogar')
        toca('Jogar', exato=True, depois=1.5)
        espera('Os videogames da sua infância')
        time.sleep(2)
        for i in range(4):
            foto(f'jogar-licao-{i + 1}')
            if i < 3:
                toca('Avançar', exato=True, depois=2.2)
        toca('Jogar', exato=True, depois=1.5)
        espera('Escolha um cartucho')
        time.sleep(1.5)
        foto('jogar-estante')
        t = textos()
        rola()
        t += textos()
        falta = [x for x in LIVRES if x not in t]
        assert not falta, f'faltam na estante: {falta}'
        assert len(arquivos(f'{CASA}/capas')) == 12, arquivos(f'{CASA}/capas')
        foto('jogar-estante-embaixo')

    @passo('jogar: um cartucho de Mega Drive abre, e os botões da tela mandam nele', 'jogos')
    def _():
        estante()
        abre_jogo('Miniplanets')
        time.sleep(3)
        a = agora()
        foto('jogo-mega-em-pe')
        segura_em(300, 938, 200)
        time.sleep(1)
        assert muda(a, agora()) > .1, 'o START não fez nada'
        time.sleep(4)
        a = agora()
        segura_em(195, 752, 900)  # O lado direito do direcional.
        b = agora()
        foto('jogo-mega-andando')
        assert muda(a, b) > .02, 'o direcional não fez nada'
        # Dois dedos: o direcional e um botão ao mesmo tempo, e o dedo que escorrega de um botão para o outro.
        dedos((0, 'D', 0, [(0, 195, 752, 16)]), (120, 'P', 1, [(0, 195, 752, 16), (1, 360, 790, 16)]), (400, 'M', 0, [(0, 195, 752, 16), (1, 448, 754, 16)]), (800, 'L', 1, [(0, 195, 752, 16), (1, 448, 754, 16)]), (900, 'U', 0, [(0, 195, 752, 16)]))

    @passo('jogar: o menu de pausa e as páginas dele', 'jogos')
    def _():
        pausa()
        foto('menu-primeiro')
        for nome, ver in (('Imagem', 'O jeito da imagem'), ('Controle', 'De que ele é feito'), ('Velocidade', 'Voltar no tempo'), ('Ajuda', 'Ele se salva sozinho'), ('Salvar', 'Lugar 1')):
            toca(nome, exato=True, depois=.8)
            espera(ver)
            foto('menu-' + nome.lower())
            tecla(4, .6)
            espera('Sair do jogo', exato=True)

    @passo('jogar: salvar num lugar, seguir, e voltar a ele', 'jogos')
    def _():
        a = agora()
        toca('Salvar', exato=True, depois=.8)
        toca('Lugar 1', depois=1.5)
        espera('Lugar 1')
        foto('menu-salvo')
        assert '1.mom' in ' '.join(sh(f'ls {CASA}/guardado/*').split()), sh(f'ls {CASA}/guardado/*')
        tecla(4, .6)
        continua()
        segura_em(105, 752, 1500)
        time.sleep(1)
        pausa()
        b = agora()
        assert muda(a, b) > .02, 'o jogo não andou'
        toca('Carregar', exato=True, depois=.8)
        espera('Lugar 1')
        foto('menu-carregar')
        toca('Lugar 1', depois=.25)
        tecla(4, .9)
        c = agora()
        foto('menu-carregado')
        assert muda(a, c) < muda(a, b), f'não voltou: {muda(a, c):.3f} e {muda(a, b):.3f}'
        return f'diferença ao voltar {muda(a, c):.3f}, antes {muda(a, b):.3f}'

    @passo('jogar: segurar ⏪ volta no tempo, e segurar ⏩ acelera', 'jogos')
    def _():
        continua()
        a = agora()
        segura_em(195, 752, 2500)
        b = agora()
        dedos((0, 'D', 0, [(0, 238, 550, 16)]))
        time.sleep(1.2)
        assert 'Voltando no tempo' in textos_ja(), textos_ja()[:12]
        foto('jogo-voltando-no-tempo')
        time.sleep(1.6)
        dedos((0, 'U', 0, [(0, 238, 550, 16)]))
        c = agora()
        assert muda(a, c) < muda(a, b) or muda(b, c) > .02, f'o tempo não voltou: {muda(a, b):.3f} {muda(a, c):.3f} {muda(b, c):.3f}'
        assert 'Voltando no tempo' not in textos_ja()
        dedos((0, 'D', 0, [(0, 362, 550, 16)]))
        time.sleep(.8)
        assert any('vezes mais rápido' in x for x in textos_ja()), textos_ja()[:12]
        foto('jogo-acelerado')
        dedos((0, 'U', 0, [(0, 362, 550, 16)]))
        return f'{muda(a, b):.3f} {muda(a, c):.3f}'

    @passo('jogar: deitado, o jogo ocupa a tela, e em pé ele volta a ter corpo', 'jogos')
    def _():
        gira(1)
        time.sleep(1)
        foto('jogo-mega-deitado')
        tecla(4, 1)
        espera('Sair do jogo', exato=True)
        foto('menu-deitado')
        toca('Controle', exato=True, depois=.8)
        foto('menu-deitado-controle')
        tecla(4, .6)
        tecla(4, .8)
        gira(0)
        jogando()

    @passo('jogar: os botões mudam de lugar e de tamanho, somem e voltam', 'jogos')
    def _():
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca('Mudar o lugar e o tamanho dos botões', depois=1)
        espera('Toque num botão e arraste')
        foto('bancada')
        # O C, que está em (536, 720), vai para (470, 640).
        dedos((0, 'D', 0, [(0, 536, 720, 16)]), (60, 'M', 0, [(0, 520, 700, 16)]), (160, 'M', 0, [(0, 490, 660, 16)]), (300, 'M', 0, [(0, 470, 640, 16)]), (420, 'U', 0, [(0, 470, 640, 16)]))
        time.sleep(.5)
        foto('bancada-c-mudou')
        espera('C', exato=True)
        # Pinça: maior.
        dedos((0, 'D', 0, [(0, 470, 640, 16)]), (30, 'P', 1, [(0, 470, 640, 16), (1, 500, 640, 16)]), (120, 'M', 0, [(0, 455, 640, 16), (1, 515, 640, 16)]), (240, 'M', 0, [(0, 440, 640, 16), (1, 530, 640, 16)]), (330, 'L', 1, [(0, 440, 640, 16), (1, 530, 640, 16)]), (380, 'U', 0, [(0, 440, 640, 16)]))
        foto('bancada-c-maior')
        ponto(360, 792, .6)
        espera('A', exato=True)
        toca('Esconder', exato=True, depois=.5)
        espera('Mostrar', exato=True)
        foto('bancada-a-escondido')
        toca('Pronto', exato=True, depois=1)
        espera('De que ele é feito')
        for m in ('Gibi', 'Cristal', 'Rubi', 'Marfim', 'Cobalto'):
            toca(m, exato=True, depois=.7)
            tecla(4, .5)
            continua()
            foto('material-' + m.lower())
            pausa()
            toca('Controle', exato=True, depois=.8)
        toca('Mudar o lugar e o tamanho dos botões', depois=1)
        toca('Como veio', exato=True, depois=.8)
        toca('Voltar ao lugar', exato=True, depois=.8)
        foto('bancada-como-veio')
        toca('Pronto', exato=True, depois=1)
        toca('Gibi', exato=True, depois=.7)

    @passo('jogar: imagem nítida, suave, de TV e de bolso', 'jogos')
    def _():
        tecla(4, .6)
        toca('Imagem', exato=True, depois=.8)
        fotos = []
        for m in ('Suave', 'TV antiga', 'De bolso', 'Nítida'):
            toca(m, exato=True, depois=.8)
            foto('filtro-' + m.lower().replace(' ', '-'))
            fotos.append(agora())
        assert all(muda(a, b) > .001 for a, b in zip(fotos, fotos[1:])), [round(muda(a, b), 4) for a, b in zip(fotos, fotos[1:])]
        for m in ('Pontos exatos', 'Tela inteira', 'Como no original'):
            toca(m, exato=True, depois=.8)
            foto('forma-' + m.lower().replace(' ', '-'))
        toca_rolando('Mostrar a velocidade', depois=.5)
        tecla(4, .6)
        toca('Continuar', exato=True, depois=6)
        t = [x for x in textos_ja() if 'por segundo' in x]
        foto('jogo-com-medidor')
        assert t, textos_ja()[:12]
        return t[0]

    @passo('jogar: um controle de verdade manda no jogo, abre o menu e pode ser ensinado', 'jogos')
    def _():
        gira(1)
        a = agora()
        sh('input gamepad keyevent 22')
        time.sleep(.6)
        b = agora()
        foto('controle-sem-botoes-na-tela')
        sh('input gamepad keyevent 110')  # O botão do meio do controle.
        espera('Sair do jogo', exato=True)
        gira(0)
        toca('Controle', exato=True, depois=.8)
        toca_rolando('Ensinar os botões', depois=.8)
        espera('No seu controle, aperte o botão que vai ser:')
        foto('ensinar')
        for c in (19, 20, 21, 22, 96, 97, 99):
            sh(f'input gamepad keyevent {c}')
            time.sleep(.35)
        foto('ensinar-meio')
        for _ in range(6):
            p = acha('Pular este', exato=True)
            if not p:
                break
            ponto(p[0], p[1], .5)
        time.sleep(.5)
        foto('ensinar-fim')
        return f'{muda(a, b, VIDRO["deitado"]):.3f}'

    @passo('jogar: sair, e continuar do mesmo ponto pela tela inicial', 'jogos')
    def _():
        fecha()
        estante()
        abre_jogo("Dragon's Castle")
        time.sleep(2)
        segura_em(300, 938, 200)
        time.sleep(3)
        segura_em(195, 752, 1200)
        a = agora()
        sai()
        espera('CONTINUE JOGANDO')
        foto('jogar-estante-continue')
        tecla(4, 1)
        espera('Desenhar', exato=True)
        time.sleep(2)
        espera("Dragon's Castle")
        foto('inicio-com-jogo')
        toca('Jogar', exato=True, depois=2)
        b = jogando()
        foto('jogo-retomado')
        assert muda(a, b) < .2, f'não é o mesmo ponto: {muda(a, b):.3f}'
        # A tecla de início, e a volta: o jogo parou, e espera no menu.
        tecla(3, 2)
        abre()
        time.sleep(1.5)
        foto('jogo-depois-do-inicio')
        return f'{muda(a, b):.3f}'

    @passo('jogar: cada motor abre o seu jogo, na velocidade certa', 'jogos')
    def _():
        r = []
        for nome in ('Ralph 4', 'Super Tilt Bro', 'Horizontal Shooter', 'Old Towers', 'Data Storm', 'Renegade Rush', 'Shock Lobster', 'Tobu Tobu Girl Deluxe', 'The Hat Chooses the Wizard', '2048 2600'):
            estante()
            a = abre_jogo(nome)
            time.sleep(2.5)
            segura_em(368 if nome != '2048 2600' else 300, 938, 160)
            time.sleep(4)
            t = [x for x in textos_ja() if 'por segundo' in x]
            r.append(f'{nome}: {t[0] if t else "?"}')
            foto('jogo-' + re.sub(r'\W+', '-', nome.lower()))
            if nome in ('Renegade Rush', 'The Hat Chooses the Wizard'):
                gira(1)
                foto('deitado-' + re.sub(r'\W+', '-', nome.lower()))
                gira(0)
            sai()
        open(f'{OUT}/velocidades.txt', 'w').write('\n'.join(r) + '\n')
        topo()
        foto('jogar-estante-depois')
        toca('Mais opções', exato=True, depois=.8)
        foto('jogar-opcoes')
        toca('Velocidade neste tablet', exato=True, depois=.8)
        foto('jogar-velocidade')
        tecla(4, .6)
        toca('Mais opções', exato=True, depois=.8)
        toca('Quem fez os motores e os jogos livres', exato=True, depois=.8)
        foto('jogar-creditos')
        toca_rolando('Ler as licenças', depois=1)
        foto('jogar-licencas')
        toca('Games - Miniplanets', exato=True, depois=1)
        espera('Javier Degirolmo')
        foto('jogar-licenca')

    @passo('jogar: os jogos do cartão entram na estante, também de dentro de um ZIP, e ganham capa', 'jogos')
    def _():
        import zipfile
        J = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'jogos')
        sh(f'mkdir -p {SD}/Jogos/Mega {SD}/Documentos')
        with zipfile.ZipFile('/tmp/z.zip', 'w', zipfile.ZIP_DEFLATED) as z:
            z.write(f'{J}/tobu-tobu-girl-deluxe.gbc', 'Garota Voadora (World) (Rev 1).gbc')
        open('/tmp/leia.md', 'w').write('# Um texto\n' * 9000)
        for de, para in ((f'{J}/old-towers.md', 'Jogos/Mega/Torres Antigas, As (Brazil).bin'), ('/tmp/z.zip', 'Jogos/garota.zip'), ('/tmp/leia.md', 'Documentos/leia-me.md'), (f'{J}/ralph-4.nes', 'Jogos/ralph_quatro.nes')):
            adb('push', de, f'{SD}/{para}')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        foto('jogar-adicionar')
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        espera('Garota Voadora', 40)
        topo()
        foto('jogar-estante-com-os-meus')
        t = textos()
        rola()
        t += textos()
        for x in ('Garota Voadora', 'As Torres Antigas', 'Ralph Quatro'):
            assert x in t, (x, t)
        assert not any('leia' in x.lower() for x in t), t
        topo()
        fim = time.time() + 150 * LENTO
        while len(arquivos(f'{CASA}/capas')) < 15:
            assert time.time() < fim, arquivos(f'{CASA}/capas')
            rola()
            time.sleep(4)
            topo()
            time.sleep(4)
        time.sleep(1)
        foto('jogar-capas-achadas')
        abre_jogo('Garota Voadora')
        time.sleep(2)
        foto('jogo-do-zip')
        sai()

    @passo('jogar: segurar um cartucho: favorito, outro nome, tirar da estante', 'jogos')
    def _():
        estante()
        p = acha_rolando("Dragon's Castle", exato=True)
        sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
        time.sleep(.8)
        espera('Mudar o nome', exato=True)
        foto('jogar-um-jogo')
        toca('Favorito', exato=True, depois=.8)
        topo()
        espera('Favoritos')
        toca('Favoritos', depois=.8)
        foto('jogar-favoritos')
        t = textos()
        assert "Dragon's Castle" in t and 'Data Storm' not in t, t
        toca('Todos', depois=.8)
        p = acha_rolando('Data Storm', exato=True)
        sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
        time.sleep(.8)
        toca_rolando('Tirar da estante', exato=True, depois=.8)
        foto('jogar-tirar')
        toca('Tirar, com o que eu salvei', exato=True, depois=1)
        topo()
        assert 'Data Storm' not in textos()
        toca('Mais opções', exato=True, depois=.8)
        toca('Trazer de volta os jogos livres', exato=True, depois=1.5)
        espera('Data Storm', exato=True)
        toca('Procurar', exato=True, depois=.8)
        escreve('torre')
        tecla(66, 1)
        espera('Procurando por “torre”')
        foto('jogar-procura')
        tecla(4, .8)

    @passo('jogar: os jogos do MEGA: entrar, escolher, trazer e jogar sem internet', 'jogos')
    def _():
        mesa(conta={'jogos': 1, 'codigo': None})
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Do meu MEGA', exato=True, depois=1)
        espera('Primeiro entre no seu MEGA', 30)
        foto('jogar-mega-entrar')
        toca('Entrar no MEGA', exato=True, depois=1.5)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve('senha-do-mega')
        tecla(66, 1)
        espera('Os seus jogos no MEGA', 90)
        espera('Trazer todos', 60)
        foto('jogar-mega-lista')
        t = textos()
        assert any('Corrida Renegada' in x for x in t) and any('Castelo' in x for x in t) and not any('leia' in x for x in t), t
        toca('Trazer todos', depois=1)
        espera('Corrida Renegada', 60, exato=True)
        time.sleep(3)
        topo()
        foto('jogar-mega-veio')
        t = textos()
        rola()
        t += textos()
        for x in ('Corrida Renegada', 'O Castelo', 'Bro Voador'):
            assert x in t, (x, t)
        mesa(set={'down': True})
        try:
            topo()
            abre_jogo('Corrida Renegada')
            time.sleep(1.5)
            foto('jogo-do-mega')
            sai()
        finally:
            mesa(set={'down': False})

    @passo('jogar: com o código na tela de bloqueio, a tela apaga, e o jogo volta depois do código', 'jogos')
    def _():
        fecha()
        abre()
        espera('Desenhar', exato=True)
        toca('Ajustes', exato=True)
        espera('Tela e som')
        toca_rolando('Imagem, código ou padrão', depois=1.2)
        toca('Código', exato=True, depois=1)
        espera('Crie um código')
        digita('2580')
        toca('Continuar', exato=True, depois=.8)
        digita('2580')
        espera('Fotografe este código')
        toca('Já tirei a foto', exato=True, depois=1.5)
        tecla(4)
        tecla(4)
        espera('Desenhar', exato=True)
        toca('Todos os jogos', exato=True, depois=1.2)
        abre_jogo('Miniplanets')
        time.sleep(2)
        a = agora()
        sh('am broadcast -a duo.vigia')
        tecla(26, 2.5)
        assert not acesa(), 'a tela não apagou'
        assert not processo(), 'o jogo continuou aberto com a tela apagada'
        tecla(26, 2.5)
        espera('Deslize para abrir', 15, exato=True)
        foto('jogar-trancado')
        assert not acha('Sair do jogo'), 'o jogo aparece com o tablet trancado'
        sh('input swipe 300 760 300 330 220')
        time.sleep(.9)
        espera('Digite o seu código', exato=True)
        digita('2580')
        b = jogando()
        foto('jogar-de-volta')
        assert muda(a, b) < .25, f'{muda(a, b):.3f}'
        sai()
        fecha()
        sh(f'rm /data/data/{PKG}/shared_prefs/tranca.xml')

    @passo('jogar: o motor cai, só o jogo fecha, e a Manutenção diz onde', 'jogos')
    def _():
        fecha()
        sh(f'rm -f {CASA}/queda.txt')
        estante()
        abre_jogo('Ralph 4')
        time.sleep(1)
        sh('kill -11 ' + processo()[0])
        time.sleep(2.5)
        espera('O jogo fechou sozinho')
        foto('jogar-caiu')
        toca('Tentar do modo seguro', exato=True, depois=1)
        jogando()
        sai()
        x = sh(f'cat {CASA}/queda.txt')
        assert 'sinal 11' in x and 'Ralph' not in x, x
        tecla(4, 1)
        toca('Ajustes', exato=True)
        toca_rolando('Manutenção', exato=True, depois=1.5)
        espera('Velocidade do')
        foto('manutencao-com-jogos')
        toca_rolando('Ver por que um jogo fechou sozinho', exato=True, depois=1)
        foto('manutencao-queda-do-jogo')
        espera('sinal 11')

    @passo('jogar: quanta memória um jogo usa', 'jogos')
    def _():
        fecha()
        estante()
        abre_jogo('Old Towers')
        time.sleep(3)
        r = []
        for fim, nome in ((':jogo', 'o jogo'), ('', 'o resto do app')):
            for q in processo(fim):
                m = sh(f'dumpsys meminfo {q}')
                open(f'{OUT}/memoria-{nome.replace(" ", "-")}.txt', 'w').write(m)
                t = re.search(r'TOTAL\s+(\d+)', m)
                r.append(f'{nome}: {int(t.group(1)) // 1024} MB' if t else nome)
        sai()
        return ', '.join(r)
