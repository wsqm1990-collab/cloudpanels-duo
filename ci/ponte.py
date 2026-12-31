#!/usr/bin/env python3
"""A troca como vai ser no tablet: a versão publicada antes desta, a última com o fliperama, com jogos começados em dois videogames e em
duas máquinas, um jogo salvo num lugar, outro com o controle por deslize, e a prateleira do fliperama aberta. A nova entra por cima: o
fliperama some, o que é dos outros videogames continua como estava, e nenhum arquivo dele é apagado."""
from PIL import Image, ImageChops, ImageStat
import mao
from mao import *
from deslize import guardado, liga, no_controle, no_jogo
from jogos import CASA, SD, abre_jogo, agora, pausa, sai, segura_em, topo
from retro import CENAS, sala, vai_a

VELHA = os.path.dirname(os.path.abspath(__file__)) + '/../../ponte'
# A pasta em que o app põe o que traz do MEGA, e a que é dele.
DO_APP, DELE = f'{SD}/Android/data/{PKG}/files/Jogos/mame', f'{SD}/Jogos/mame'
TELA = CENAS['md3-pe']['imagem']


def difere(a, b):
    """Quanto duas fotos do mesmo jogo diferem, de 0 a 255."""
    p = [im.crop(TELA).convert('L').resize((40, 28), Image.BOX) for im in (a, b)]
    return ImageStat.Stat(ImageChops.difference(*p)).mean[0]


def salvos():
    """Tudo o que está salvo dos jogos, com o resumo de cada arquivo."""
    return dict((f.split('guardado/')[1], h) for h, f in re.findall(r'([0-9a-f]{32})\s+(\S+)', sh(f'for f in {CASA}/guardado/*/*; do md5 $f; done')))


def arquivos_dele():
    return dict((f, h) for h, f in re.findall(r'([0-9a-f]{32})\s+(\S+)', sh(f'for f in {DELE}/* {DO_APP}/*; do [ -f $f ] && md5 $f; done')))


def na_lista():
    return {o['id']: o for o in json.loads(sh(f'cat {CASA}/estante.json'))}


def sem_fliperama(t):
    assert not any(re.search('fliperama|pac-?man|puckman|block ?out|mame', x, re.I) for x in t), t


def passos(passo):
    velha, nova = glob.glob(f'{PASTA}/Versao_Da_Ponte.apk')[0], glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0]
    foi, tinha = {}, {}

    @passo('ponte: na versão anterior, jogos começados, um salvo num lugar, um com o deslize, e o fliperama aberto', 'ponte')
    def _():
        adb('uninstall', PKG)
        r = adb('install', velha, timeout=240)
        assert 'Success' in r, r
        subprocess.run([sys.executable, f'{VELHA}/tests/jogos/fliperama.py', '/tmp/flip'], check=True, stdout=subprocess.DEVNULL)
        sh(f'mkdir -p {DELE} {DO_APP}')
        adb('push', f'{VELHA}/assets/jogos/dragons-castle.md', f'{SD}/Jogos/Castelo Longe.md')
        for x, onde in (('pacman.zip', DELE), ('puckman.zip', DELE), ('blockout.zip', DO_APP)):
            adb('push', f'/tmp/flip/{x}', f'{onde}/{x}', timeout=120)
        abre()
        espera('Este é o CLOUDE OS', 40)
        toca('Pular', exato=True)
        espera('Desenhar')
        toca('Todos os jogos', exato=True, depois=1.5)
        if acha('Pular', exato=True):
            toca('Pular', exato=True, depois=1)
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        fim = time.time() + 60 * LENTO
        while len(na_lista()) < 9:
            assert time.time() < fim, na_lista()
            time.sleep(2)
        time.sleep(2)
        # Um jogo dele, com o controle por deslize.
        vai_a('Mega Drive')
        abre_jogo('Castelo Longe')
        liga(com_atalho=False)
        for _ in range(2):
            segura_em(*CENAS['md3-pe']['m1'], 160)
            time.sleep(3)
        foto('ponte-antes-castelo')
        pausa()
        foi['Castelo Longe'] = agora()
        sai()
        # Um que veio no app, com um lugar salvo.
        topo()
        abre_jogo('Miniplanets')
        for _ in range(2):
            segura_em(*CENAS['md3-pe']['m1'], 160)
            time.sleep(3)
        pausa()
        toca('Salvar', exato=True, depois=.8)
        toca('Lugar 1', depois=1.5)
        tecla(4, .6)
        foi['Miniplanets'] = agora()
        sai()
        # E duas máquinas de fliperama. A última coisa que ele fez foi jogar numa delas.
        for nome in ('Block Out', 'Pac-Man'):
            fecha()
            prefere('jogos', lugar='mame')
            abre()
            espera('Desenhar', exato=True)
            toca('Todos os jogos', exato=True, depois=1.5)
            p = espera(nome, 20, exato=True)
            ponto(p[0], p[1] - 90, 1)
            no_jogo(60)
            time.sleep(10)
            foto('ponte-antes-' + nome.split()[0].lower())
            sai()
        foto('ponte-antes-prateleira')
        fecha()
        tinha.update(salvos())
        foi.update(estante=na_lista(), deslize=guardado(), arquivos=arquivos_dele())
        assert 'mame' in sh(f'cat /data/data/{PKG}/shared_prefs/jogos.xml'), 'ele não estava no fliperama'
        abre()
        espera('Desenhar', exato=True)
        time.sleep(1.5)
        foto('ponte-antes-inicio')
        assert acha('Pac-Man', exato=True), textos()
        fecha()
        assert len(foi['arquivos']) == 3 and len(foi['deslize']) == 1, foi
        assert len({x.split('/')[0] for x in tinha}) == 4, tinha
        return f'{len(tinha)} arquivos salvos: ' + ', '.join(sorted({x.split("/")[1] for x in tinha}))

    @passo('ponte: a nova por cima: o fliperama some da tela inicial e da sala, e nada sai do lugar', 'ponte')
    def _():
        r = adb('install', '-r', nova, timeout=240)
        assert 'Success' in r, r
        assert salvos() == tinha, 'a troca mexeu no que estava salvo'
        abre()
        espera('Desenhar', 40, exato=True)
        time.sleep(2)
        foto('ponte-inicio')
        t = textos()
        sem_fliperama(t)
        assert 'Miniplanets' in t, t  # O último dos que continuam.
        toca('Todos os jogos', exato=True, depois=2)
        espera('CONTINUE JOGANDO')  # Ele estava na prateleira do fliperama, que não há mais: abre a sala.
        foto('ponte-sala')
        t = textos()
        for i in range(3):
            rola()
            foto(f'ponte-sala-{i + 2}')
            t += textos()
        sem_fliperama(t)
        falta = [x for x in ('Super Nintendo', 'Mega Drive', 'Game Boy Advance', 'Castelo Longe', 'Miniplanets') if x not in t]
        assert not falta, (falta, t)
        for f, h in foi['arquivos'].items():
            assert arquivos_dele().get(f) == h, f'{f} mudou'
        e = na_lista()
        fora = [o for o in foi['estante'].values() if o['m'] == 'mame']
        assert len(fora) == 3 and all(e.get(o['id']) == o for o in fora), (fora, e)
        return f'{len(fora)} anotações guardadas, sem aparecer'

    @passo('ponte: o jogo continua do mesmo ponto, e o lugar salvo está lá', 'ponte')
    def _():
        vai_a('Mega Drive')
        foto('ponte-prateleira')
        abre_jogo('Miniplanets')
        n, m = difere(foi['Miniplanets'], agora()), difere(foi['Castelo Longe'], agora())
        foto('ponte-miniplanets')
        assert n < 30 and m > 2 * n, (n, m)  # Entre uma foto e a outra ele anda um pouco.
        pausa()
        toca('Carregar', exato=True, depois=.8)
        espera('Lugar 1')
        toca('Lugar 1', depois=.5)
        tecla(4, .8)
        if acha('Continuar', exato=True):
            toca('Continuar', exato=True, depois=1)
        no_jogo()
        sai()
        return f'{n:.1f} de diferença; de outro jogo seriam {m:.1f}'

    @passo('ponte: o jogo em que ele escolheu o deslize continua com ele', 'ponte')
    def _():
        vai_a('Mega Drive')
        abre_jogo('Castelo Longe')
        time.sleep(1)
        foto('ponte-castelo')
        no_controle()
        assert acha('Ajustar o deslize', exato=True), textos()
        foto('ponte-castelo-controle')
        assert guardado() == foi['deslize'], (guardado(), foi['deslize'])
        tecla(4, .6)
        toca('Continuar', exato=True, depois=.6)
        sai()

    @passo('ponte: o que tinha vindo do MEGA fica no tablet, e só sai se ele mandar', 'ponte')
    def _():
        sala()
        toca('Mais opções', exato=True, depois=1)
        foto('ponte-opcoes')
        toca('Jogos dos videogames que saíram: 1 MB', exato=True, depois=1)
        espera('Eles vieram do seu MEGA')
        foto('ponte-que-sairam')
        toca('Deixar onde estão', exato=True, depois=1)
        assert arquivos_dele() == foi['arquivos'], arquivos_dele()
        toca('Mais opções', exato=True, depois=1)
        toca('Jogos dos videogames que saíram: 1 MB', exato=True, depois=1)
        toca('Apagar do tablet', exato=True, depois=2.5)
        assert arquivos_dele() == {f: h for f, h in foi['arquivos'].items() if f.startswith(DELE)}, arquivos_dele()
        s = salvos()
        assert all(s.get(f) == h for f, h in tinha.items() if f.split('/')[0] in {o['id'] for o in foi['estante'].values() if o['m'] == 'mame'}), 'o que ele salvou nas máquinas mudou'
        toca('Mais opções', exato=True, depois=1)
        assert not acha('Jogos dos videogames que saíram'), textos()
        tecla(4, .8)

    @passo('ponte: procurar jogos outra vez não traz o fliperama de volta', 'ponte')
    def _():
        antes = na_lista()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        fim = time.time() + 60 * LENTO
        while acha('Procurando jogos') and time.time() < fim:
            time.sleep(1)
        time.sleep(2)
        assert set(na_lista()) == set(antes), (antes, na_lista())
        sem_fliperama(textos())
        fecha()
