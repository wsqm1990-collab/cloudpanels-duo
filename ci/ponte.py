#!/usr/bin/env python3
"""A troca como vai ser no tablet: a versão publicada antes desta, com jogos começados em três videogames, dois deles dos que
saíram, um jogo salvo num lugar e um controle montado por ele. A nova entra por cima, e o que era dele tem de continuar."""
from PIL import Image, ImageChops, ImageStat
import mao
from mao import *
from ia import controle, no_jogo, prefs
from jogos import CASA, SD, agora, abre_jogo, jogando, pausa, sai, segura_em, topo
from meu import escolhe, pega
from retro import CENAS, vai_a

VELHA = os.path.dirname(os.path.abspath(__file__)) + '/../../ponte'
START, VIDRO = (368, 938), (16, 34, 584, 460)  # Na versão anterior: o START do Mega Drive e onde ficava a imagem, em pé.


def difere(a, qa, b, qb):
    """Quanto duas fotos do mesmo jogo diferem, de 0 a 255, também quando a tela dele mudou de tamanho."""
    p = [im.crop(q).convert('L').resize((40, 28), Image.BOX) for im, q in ((a, qa), (b, qb))]
    return ImageStat.Stat(ImageChops.difference(*p)).mean[0]


def salvos():
    """Tudo o que está salvo dos jogos, com o resumo de cada arquivo."""
    return dict((f.split('guardado/')[1], h) for h, f in re.findall(r'([0-9a-f]{32})\s+(\S+)', sh(f'for f in {CASA}/guardado/*/*; do md5 $f; done')))


def passos(passo):
    velha, nova = glob.glob(f'{PASTA}/Versao_Da_Ponte.apk')[0], glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0]
    foi, tinha = {}, {}

    @passo('ponte: na versão anterior, jogos começados, um salvo num lugar e um controle montado', 'ponte')
    def _():
        adb('uninstall', PKG)
        r = adb('install', velha, timeout=240)
        assert 'Success' in r, r
        sh(f'mkdir -p {SD}/Jogos')
        subprocess.run([sys.executable, f'{VELHA}/tests/jogos/ps1.py', '/tmp/ps1'], check=True, stdout=subprocess.DEVNULL)
        cue = open('/tmp/ps1/ensaio.cue').read().replace('ensaio.bin', 'Viagem Longa (Brazil).bin')
        open('/tmp/ps1/v.cue', 'w').write(cue)
        for de, para in ((f'{VELHA}/assets/jogos/dragons-castle.md', 'Castelo Longe.md'), (f'{VELHA}/assets/jogos/tobu-tobu-girl-deluxe.gbc', 'Garota Longe.gbc'),
                         ('/tmp/ps1/ensaio.bin', 'Viagem Longa (Brazil).bin'), ('/tmp/ps1/v.cue', 'Viagem Longa (Brazil).cue')):
            adb('push', de, f'{SD}/Jogos/{para}', timeout=120)
        abre()
        espera('Este é o CLOUDE OS', 40)
        toca('Pular', exato=True)
        espera('Desenhar')
        toca('Todos os jogos', exato=True, depois=1.5)
        if acha('Pular', exato=True):
            toca('Pular', exato=True, depois=1)
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        espera('Castelo Longe', 40, exato=True)
        time.sleep(3)
        topo()
        foto('ponte-antes-estante')
        # Um jogo dele, com um botão que virou um soco.
        abre_jogo('Castelo Longe')
        for _ in range(2):
            segura_em(*START, 160)
            time.sleep(3)
        controle()
        toca('Montar o meu controle', exato=True, depois=1.5)
        toca('Começar', exato=True, depois=1.5)
        espera('Toque num botão do jogo')
        pega(360, 796)
        espera('O que o A faz?')
        escolhe('Luta', 'Soco')
        toca('Pronto', exato=True, depois=1)
        no_jogo()
        time.sleep(1)
        foto('ponte-antes-castelo')
        pausa()
        foi['Castelo Longe'] = agora()
        sai()
        # Um que veio no app, com um lugar salvo.
        topo()
        abre_jogo('Miniplanets')
        for _ in range(2):
            segura_em(*START, 160)
            time.sleep(3)
        pausa()
        toca('Salvar', exato=True, depois=.8)
        toca('Lugar 1', depois=1.5)
        tecla(4, .6)
        foi['Miniplanets'] = agora()
        sai()
        # E dois dos videogames que saíram. O último jogo dele é um de PlayStation.
        for nome in ('Garota Longe', 'Viagem Longa'):
            topo()
            abre_jogo(nome)
            time.sleep(6)
            foto('ponte-antes-' + nome.split()[0].lower())
            sai()
        fecha()
        tinha.update(salvos())
        foi['estante'] = json.loads(sh(f'cat {CASA}/estante.json'))
        foi['controles'] = prefs()
        abre()
        espera('Desenhar', exato=True)
        time.sleep(1.5)
        foto('ponte-antes-inicio')
        fecha()
        assert len({x.split('/')[0] for x in tinha}) >= 4, tinha
        return f'{len(tinha)} arquivos salvos: ' + ', '.join(sorted({x.split("/")[1] for x in tinha}))

    @passo('ponte: a nova por cima conta o que mudou, e abre a sala', 'ponte')
    def _():
        r = adb('install', '-r', nova, timeout=240)
        assert 'Success' in r, r
        assert salvos() == tinha, 'a troca mexeu no que estava salvo'
        abre()
        espera('Novidade: os videogames como eram', 40, exato=True)
        time.sleep(1.5)
        foto('ponte-novidade')
        toca('Ver os jogos', exato=True, depois=2)
        # Quem já tinha visto a lição vê só a página do que é outro: o controle nas mãos.
        espera('Nas suas mãos', exato=True)
        assert not acha('Avançar', exato=True) and not acha('Pular', exato=True), textos()
        foto('ponte-licao')
        toca('Jogar', exato=True, depois=2)
        espera('Adicionar jogos')
        time.sleep(3)
        foto('ponte-sala')
        t = textos()
        assert 'Super Nintendo' in t and 'Viagem Longa' not in t and 'Garota Longe' not in t, t
        for _ in range(2):
            if not acha('Desenhar', exato=True):
                tecla(4, 1)
        time.sleep(1)
        foto('ponte-inicio')
        t = textos()
        assert 'Viagem Longa' not in t, t
        return ' | '.join(x for x in t if x in ('Miniplanets', 'Castelo Longe', 'Os videogames como eram'))

    @passo('ponte: o jogo continua do mesmo ponto, agora com o controle como era, e o lugar salvo está lá', 'ponte')
    def _():
        vai_a('Mega Drive')
        foto('ponte-prateleira')
        abre_jogo('Miniplanets')
        n = difere(foi['Miniplanets'], VIDRO, agora(), CENAS['md3-pe']['imagem'])
        foto('ponte-miniplanets')
        m = difere(foi['Castelo Longe'], VIDRO, agora(), CENAS['md3-pe']['imagem'])
        assert n < 30 and m > 2 * n, (n, m)  # Entre uma foto e a outra ele anda um pouco.
        pausa()
        toca('Carregar', exato=True, depois=.8)
        espera('Lugar 1')
        foto('ponte-lugar-1')
        toca('Lugar 1', depois=.5)
        tecla(4, .8)
        if acha('Continuar', exato=True):
            toca('Continuar', exato=True, depois=1)
        no_jogo()
        sai()
        return f'{n:.1f} de diferença; de outro jogo seriam {m:.1f}'

    @passo('ponte: o jogo com o controle que ele montou continua com ele', 'ponte')
    def _():
        vai_a('Mega Drive')
        abre_jogo('Castelo Longe')
        time.sleep(1)
        foto('ponte-castelo')
        a, b = foi['controles'], prefs()
        roupa = [k for k in a if k.startswith('roupa-')]
        assert len(roupa) == 1 and 'punch' in b.get(roupa[0], ''), (a, b)
        assert b.get('estilo-' + roupa[0][6:]) == 'livre', b
        pausa()
        foto('ponte-castelo-menu')
        sai()

    @passo('ponte: o que era dos videogames que saíram continua guardado', 'ponte')
    def _():
        fecha()
        s, e = salvos(), {o['id']: o for o in json.loads(sh(f'cat {CASA}/estante.json'))}
        fora = [o for o in foi['estante'] if o['m'] not in ('snes', 'md', 'gba', 'mame')]
        assert {'Garota Longe', 'Viagem Longa'} <= {o['t'] for o in fora}, foi['estante']
        for o in fora:
            assert o['id'] in e, f"{o['t']} saiu da lista"
        dele = {o['id'] for o in fora if o['t'] in ('Garota Longe', 'Viagem Longa')}
        assert {x.split('/')[0] for x in tinha} >= dele, (dele, tinha)
        for f, h in tinha.items():
            if f.split('/')[0] in {o['id'] for o in fora}:
                assert s.get(f) == h, f'{f} mudou'
        assert 'Garota Longe' in sh(f'ls {SD}/Jogos') and 'Viagem Longa' in sh(f'ls {SD}/Jogos')
        return f'{len(fora)} jogos'
