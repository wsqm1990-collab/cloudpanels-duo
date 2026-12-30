#!/usr/bin/env python3
"""Os videogames como eram: a sala com cada um no lugar dele, o controle de verdade debaixo dos dedos, a TV antiga, o fliperama e o
botão que deixa só o jogo. Onde fica cada coisa vem do mesmo arquivo que o app lê."""
from PIL import Image
import mao
from mao import *

AQUI = os.path.dirname(os.path.abspath(__file__))
LIVRES = {'Horizontal Shooter': 'snes', 'Miniplanets': 'md', "Dragon's Castle": 'md', 'Old Towers': 'md', 'The Hat Chooses the Wizard': 'gba'}


def _cenas():
    r, c = {}, None
    for l in open(f'{AQUI}/../assets/retro/cenas.txt', encoding='utf-8'):
        x = l.split()
        if x[0] == 'cena':
            c = r[x[1]] = {'w': int(x[2]), 'h': int(x[3]), 'vagas': []}
        elif x[0] == 'imagem':
            c['imagem'] = tuple(map(int, x[1:5]))
        elif x[0] == 'tecla':
            c[x[1]] = (round(float(x[3])), round(float(x[4])))
            c[x[1] + ':largo'] = float(x[5])
        elif x[0] == 'vaga':
            c['vagas'].append((round(float(x[1])), round(float(x[2]))))
    return r


CENAS = _cenas()


def lado(cena, qual, quanto=.32):
    """Um ponto da cruz ou da alavanca: 'cima', 'baixo', 'esq' ou 'dir'."""
    c = CENAS[cena]
    k = 'cruz' if 'cruz' in c else 'alavanca'
    (x, y), w = c[k], c[k + ':largo'] * quanto
    return round(x + w * ((qual == 'dir') - (qual == 'esq'))), round(y + w * ((qual == 'baixo') - (qual == 'cima')))


ONDE = {'sala': 'sala', 'Super Nintendo': 'snes', 'Mega Drive': 'md', 'Game Boy Advance': 'gba', 'Fliperama': 'mame'}


def vai_a(maquina):
    """A prateleira de um videogame, com todos os jogos dele. O app lembra em qual ele estava, e abre nela."""
    fecha()
    sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:0')
    prefere('jogos', licao=True, lugar=ONDE[maquina])
    abre()
    espera('Desenhar', exato=True)
    toca('Todos os jogos', exato=True, depois=1.2)
    espera('Adicionar jogos')


def sala():
    """Na sala dos videogames, no alto."""
    vai_a('sala')
    espera('Ver tudo', exato=True)


def topo():
    for _ in range(4):
        sh('input swipe 300 330 300 900 160')
        time.sleep(.25)
    time.sleep(.5)


def fliperamas():
    """Dois jogos de fliperama feitos aqui, para o motor: um de tela em pé e um de tela deitada (tests/jogos/fliperama.py)."""
    subprocess.run([sys.executable, f'{AQUI}/../tests/jogos/fliperama.py', '/tmp/flip'], check=True, stdout=subprocess.DEVNULL)
    sh('mkdir -p /sdcard/Jogos/mame')
    for n in ('pacman', 'puckman', 'blockout'):
        if os.path.exists(f'/tmp/flip/{n}.zip'):
            adb('push', f'/tmp/flip/{n}.zip', f'/sdcard/Jogos/mame/{n}.zip')


def abre_jogo(nome, videogame):
    import jogos
    vai_a(videogame)
    return jogos.abre_jogo(nome)


def passos(passo):
    from jogos import agora, muda, jogando, segura_em, cores, processo, pausa, continua

    def dentro(a, b, cena):
        return muda(a, b, CENAS[cena]['imagem'])

    @passo('retro: a primeira vez, com os videogames como eram', 'retro')
    def _():
        espera('Desenhar', exato=True)
        time.sleep(2)
        foto('inicio')
        toca('Jogar', exato=True, depois=1)
        espera('Os videogames como eram')
        for i in range(4):
            time.sleep(2.2)
            foto(f'licao-1-{i + 1}')
        toca('Avançar', exato=True, depois=1.5)
        foto('licao-2-em-pe')
        time.sleep(1.6)
        foto('licao-2-deitado')
        for i in range(3, 6):
            toca('Avançar', exato=True, depois=2.2)
            foto(f'licao-{i}')
        toca('Jogar', exato=True, depois=1.5)

    @passo('retro: a sala, com cada videogame no lugar dele', 'retro')
    def _():
        espera('Escolha um cartucho')
        time.sleep(3)
        foto('sala')
        t = textos()
        for i in range(3):
            sh('input swipe 300 850 300 400 500')
            time.sleep(1.4)
            foto(f'sala-{i + 2}')
            t += textos()
        falta = [x for x in [*LIVRES, 'Super Nintendo', 'Mega Drive', 'Game Boy Advance', 'Fliperama'] if x not in t]
        assert not falta, f'faltam: {falta}'
        gira(1)
        time.sleep(1.5)
        foto('sala-deitada')
        sh('input swipe 500 500 500 150 500')
        time.sleep(1)
        foto('sala-deitada-2')
        gira(0)
        topo()

    @passo('retro: a prateleira de um videogame, e a volta para a sala', 'retro')
    def _():
        toca('Mega Drive', exato=True, depois=1.5)
        espera('3 jogos')
        foto('prateleira-mega')
        t = textos()
        assert "Dragon's Castle" in t and 'Horizontal Shooter' not in t, t
        tecla(4, 1)
        espera('Escolha um cartucho')
        acha_rolando('Fliperama', exato=True)
        toca('Fliperama', exato=True, depois=1.2)
        espera('sf2.zip')
        foto('prateleira-fliperama-vazia')
        tecla(4, 1)

    for nome, cena, maquina in (('Horizontal Shooter', 'snes', 'Super Nintendo'), ("Dragon's Castle", 'md3', 'Mega Drive'), ('The Hat Chooses the Wizard', 'gba', 'Game Boy Advance')):
        @passo(f'retro: {maquina} como era, em pé, deitado e só o jogo', 'retro')
        def _(nome=nome, cena=cena, maquina=maquina):
            pe, de = CENAS[cena + '-pe'], CENAS[cena + '-deitado']
            vai_a(maquina)
            p = espera(nome, exato=True)
            sh(f'input tap {p[0]} {p[1] - 90}')
            time.sleep(.35)
            foto(f'{cena}-ligando')
            jogando(caixa=pe['imagem'])
            time.sleep(3)
            foto(f'{cena}-pe')
            r = []
            segura_em(*pe['m1'], 200)
            time.sleep(3)
            for b in ('k0', 'k1', 'dir'):
                a = agora()
                x = lado(cena + '-pe', b) if b == 'dir' else pe[b]
                dedos((0, 'D', 0, [(0, *x, 16)]))
                time.sleep(.5)
                foto(f'{cena}-pe-{b}')
                z = agora()
                dedos((0, 'U', 0, [(0, *x, 16)]))
                r.append(f'{b} {dentro(a, z, cena + "-pe"):.4f}')
            gira(1)
            time.sleep(1.5)
            foto(f'{cena}-deitado')
            dedos((0, 'D', 0, [(0, *lado(cena + '-deitado', 'dir'), 16)]), (60, 'P', 1, [(0, *lado(cena + '-deitado', 'dir'), 16), (1, *de['k1'], 16)]))
            time.sleep(.4)
            foto(f'{cena}-deitado-apertado')
            dedos((0, 'L', 1, [(0, *lado(cena + '-deitado', 'dir'), 16), (1, *de['k1'], 16)]), (60, 'U', 0, [(0, *lado(cena + '-deitado', 'dir'), 16)]))
            segura_em(*de['tela'], 90)
            time.sleep(1.5)
            foto(f'{cena}-so-o-jogo')
            gira(0)
            time.sleep(1)
            foto(f'{cena}-so-o-jogo-pe')
            tecla(4, 1)
            espera('Sair do jogo', exato=True)
            foto(f'{cena}-menu')
            toca('Imagem', exato=True, depois=.8)
            foto(f'{cena}-menu-imagem')
            toca('O videogame em volta do jogo', exato=True, depois=1.2)
            tecla(4, .8)
            tecla(4, .8)
            jogando(caixa=pe['imagem'])
            time.sleep(1)
            foto(f'{cena}-de-volta')
            assert max(float(x.split()[1]) for x in r) > .0004, r
            return ', '.join(r)

    @passo('retro: a TV acende e apaga como as antigas', 'retro')
    def _():
        x0, y0, x1, y1 = CENAS['snes-pe']['imagem']

        def feixe(im):
            """A linha de luz no meio da tela, com o escuro em cima e embaixo dela, e o controle no lugar."""
            from PIL import ImageStat
            claro = lambda y: ImageStat.Stat(im.crop(((x0 + x1) // 2 - 20, y - 1, (x0 + x1) // 2 + 20, y + 2)).convert('L')).mean[0]
            um = (y1 - y0) // 7
            return claro((y0 + y1) // 2) > 120 and max(claro(y0 + um), claro(y1 - um)) < 40

        vai_a('Super Nintendo')
        p = espera('Horizontal Shooter', exato=True)
        acende = rajada(f'input tap {p[0]} {p[1] - 90}', 80, ':jogo')
        jogando(caixa=CENAS['snes-pe']['imagem'])
        pausa()
        p = espera('Sair do jogo', exato=True)
        apaga = rajada(f'input tap {p[0]} {p[1]}', 20)
        n = []
        for nome, v in (('acende', acende), ('apaga', apaga)):
            q = [i for i, im in enumerate(v) if feixe(im)]
            for i in sorted({j for i in q for j in (i - 1, i, i + 1) if 0 <= j < len(v)}):
                v[i].save(f'{OUT}/tv-{nome}-{i:02d}.png')
            n.append(len(q))
        if min(n) == 0:
            for nome, v in (('acende', acende), ('apaga', apaga)):
                for i, im in enumerate(v):
                    im.resize((150, 256)).save(f'{OUT}/tudo-{nome}-{i:02d}.png')
        assert min(n) > 0, f'{n} de {len(acende)} e {len(apaga)}'
        return f'{n[0]} de {len(acende)} fotos acendendo, {n[1]} de {len(apaga)} apagando'

    @passo('retro: o Mega Drive com o controle de seis botões', 'retro')
    def _():
        from jogos import sai
        pe, de = CENAS['md6-pe'], CENAS['md6-deitado']
        vai_a('Mega Drive')
        p = espera('Old Towers', exato=True)
        sh(f'input tap {p[0]} {p[1] - 90}')
        jogando(caixa=pe['imagem'])
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca_rolando('Seis botões', exato=True, depois=1)
        tecla(4, .6)
        toca('Continuar', exato=True, depois=1)
        jogando(caixa=pe['imagem'])
        from PIL import Image, ImageChops, ImageStat
        r = []
        for lado_, c in (('pe', pe), ('deitado', de)):
            if lado_ == 'deitado':
                gira(1)
                time.sleep(1.5)
            solto = Image.open(foto(f'md6-{lado_}')).convert('L')
            q = [(i, *c[b], 16) for i, b in enumerate(('k0', 'k4', 'k2'))]
            dedos((0, 'D', 0, q[:1]), (60, 'P', 1, q[:2]), (120, 'P', 2, q))
            time.sleep(.4)
            preso = Image.open(foto(f'md6-{lado_}-apertado')).convert('L')
            dedos((0, 'L', 2, q), (60, 'L', 1, q[:2]), (120, 'U', 0, q[:1]))
            # Os três que estão apertados afundam, e os outros três ficam como estavam.
            for b in ('k0', 'k4', 'k2', 'k1', 'k3', 'k5'):
                x, y = c[b]
                if lado_ == 'deitado':
                    x, y = 600 - y, x
                p = tuple(int(v) for v in (x - 12, y - 12, x + 12, y + 12))
                n = ImageStat.Stat(ImageChops.difference(solto.crop(p), preso.crop(p))).mean[0]
                assert (n > 3) == (b in ('k0', 'k4', 'k2')), f'{lado_} {b}: {n:.1f}'
                r.append(f'{n:.0f}')
        gira(0)
        pausa()
        toca('Controle', exato=True, depois=.8)
        toca_rolando('Seis botões', exato=True, depois=1)
        tecla(4, .6)
        sai()
        return ' '.join(r)

    @passo('retro: o menu, com o controle como era', 'retro')
    def _():
        vai_a('Game Boy Advance')
        p = espera('The Hat Chooses the Wizard', exato=True)
        sh(f'input tap {p[0]} {p[1] - 90}')
        jogando(caixa=CENAS['gba-pe']['imagem'])
        pausa()
        toca('Controle', exato=True, depois=1)
        foto('controle-como-era')
        rola()
        foto('controle-como-era-2')
        topo()
        toca('Do CLOUDE OS', exato=True, depois=1.2)
        foto('controle-do-cloude')
        toca('Como era', exato=True, depois=1.2)

    @passo('retro: um botão de combo ganha um lugar no controle de verdade', 'retro')
    def _():
        toca('Novo botão de combo', exato=True, depois=1)
        espera('Um botão que aperta vários de uma vez')
        toca('A + B', exato=True, depois=1)
        espera('Os seus botões de combo')
        foto('combo-guardado')
        tecla(4, .8)
        tecla(4, .8)
        jogando()
        foto('combo-no-controle')
        x, y = CENAS['gba-pe']['vagas'][0]
        dedos((0, 'D', 0, [(0, x, y, 16)]))
        time.sleep(.4)
        foto('combo-apertado')
        dedos((0, 'U', 0, [(0, x, y, 16)]))

    @passo('retro: o fliperama, de tela deitada e de tela em pé', 'retro')
    def _():
        fliperamas()
        sala()
        toca('Adicionar jogos', exato=True, depois=.8)
        foto('adicionar')
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        fim = time.time() + 60
        while acha('Procurando jogos') and time.time() < fim:
            time.sleep(1)
        time.sleep(2)
        acha_rolando('Fliperama', exato=True)
        foto('sala-com-fliperama')
        toca('Fliperama', exato=True, depois=1.5)
        foto('prateleira-fliperama')
        print('    ', textos(), flush=True)
        for nome, cena in (('Block Out', 'mame'), ('Pac-Man', 'mame')):
            fim_ = '-alto' if nome == 'Pac-Man' else ''
            pe, de = CENAS[f'mame-pe{fim_}'], CENAS[f'mame-deitado{fim_}']
            vai_a('Fliperama')
            p = espera(nome, exato=True)
            sh(f'input tap {p[0]} {p[1] - 90}')
            time.sleep(.6)
            foto(f'mame{fim_}-ligando')
            jogando(60, caixa=pe['imagem'])
            time.sleep(4)
            foto(f'mame{fim_}-pe')
            time.sleep(6)
            dedos((0, 'D', 0, [(0, *lado(f'mame-pe{fim_}', 'dir'), 16)]), (60, 'P', 1, [(0, *lado(f'mame-pe{fim_}', 'dir'), 16), (1, *pe['m0'], 16)]))
            time.sleep(.5)
            foto(f'mame{fim_}-pe-apertado')
            dedos((0, 'L', 1, [(0, *lado(f'mame-pe{fim_}', 'dir'), 16), (1, *pe['m0'], 16)]), (60, 'U', 0, [(0, *lado(f'mame-pe{fim_}', 'dir'), 16)]))
            gira(1)
            time.sleep(1.5)
            foto(f'mame{fim_}-deitado')
            segura_em(*de['tela'], 90)
            time.sleep(1.5)
            foto(f'mame{fim_}-so-o-jogo')
            gira(0)
            tecla(4, 1)
            foto(f'mame{fim_}-menu')
            toca('Sair do jogo', exato=True, depois=2)

    @passo('retro: de volta à sala, com o último jogo na TV dele', 'retro')
    def _():
        sala()
        time.sleep(2)
        foto('sala-continue')
        gira(1)
        time.sleep(1.5)
        foto('sala-continue-deitada')
        gira(0)
        tecla(4, 1.5)
        espera('Desenhar', exato=True)
        time.sleep(1.5)
        foto('inicio-com-jogo')

    @passo('retro: o fliperama continua de onde parou, e começa de novo quando a máquina não sabe voltar', 'retro')
    def _():
        import hashlib
        from jogos import CASA, sai
        caixa = CENAS['mame-pe-alto']['imagem']
        sala()
        espera('CONTINUE JOGANDO')
        toca('Continuar', exato=True, depois=.5)
        jogando(60, caixa=caixa)
        time.sleep(1)
        assert not any('começou de novo' in x for x in textos_ja()), textos_ja()[:12]
        sai()
        # Como se o que voltou fosse outra coisa: a foto guardada é de uma tela quase escura.
        g = f"{CASA}/guardado/{hashlib.sha1(b'mame/pacman.zip').hexdigest()[:16]}"
        assert 'auto.jpg' in sh(f'ls {g}'), sh(f'ls {CASA}/guardado')
        Image.new('RGB', (224, 288), (20, 20, 20)).save('/tmp/escura.jpg', quality=95)
        adb('push', '/tmp/escura.jpg', '/data/local/tmp/escura.jpg')
        sh(f'cat /data/local/tmp/escura.jpg > {g}/auto.jpg')
        sala()
        toca('Continuar', exato=True, depois=.5)
        fim = time.time() + 60 * LENTO
        while not any('começou de novo' in x for x in textos_ja()):
            assert time.time() < fim, textos_ja()[:12]
            time.sleep(.3)
        foto('mame-comecou-de-novo')
        jogando(60, caixa=caixa)
        sai()

    @passo('retro: quem já estava aqui fica sabendo, uma novidade em cada vez', 'retro')
    def _():
        fecha()
        assert '<int name="novidade" value="200"' in sh(f'cat /data/data/{PKG}/shared_prefs/prefs.xml'), 'a novidade não ficou marcada'
        prefere('prefs', novidade=160)
        abre()
        espera('Novo: um controle montado por você', 15, exato=True)
        time.sleep(4.4)
        foto('novidade-meu')
        toca('Depois', exato=True, depois=1)
        fecha()
        abre()
        espera('Novidade: os videogames como eram', 15, exato=True)
        time.sleep(3)
        foto('novidade-retro')
        toca('Ver os jogos', exato=True, depois=1.5)
        espera('Adicionar jogos')
        fecha()
        abre()
        time.sleep(3)
        assert not acha('Novidade: ') and not acha('Novo: '), textos()[:12]
