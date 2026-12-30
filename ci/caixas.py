#!/usr/bin/env python3
"""Os dez videogames sempre na estante, e as capas verdadeiras dos jogos: as que vêm sozinhas, pelo nome, pelo número do
arquivo e pelo código do disco; as que não vêm; e as que ele troca. A coleção é de mentira: imagens desenhadas aqui, que o
servidor de ensaio entrega (tests/e2e/mesa.mjs)."""
import shutil, zipfile
from PIL import Image, ImageDraw, ImageFont
import mao
from mao import *
from jogos import CASA, SD, abre_jogo, agora, arquivos, discos, estante, na_estante, pausa, sai, topo

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
COLECAO = '/tmp/capas'
NES, SNES, MD, SG, GB, GBA, ATARI, PS1 = 'Nintendo - Nintendo Entertainment System', 'Nintendo - Super Nintendo Entertainment System', 'Sega - Mega Drive - Genesis', 'Sega - SG-1000', 'Nintendo - Game Boy', 'Nintendo - Game Boy Advance', 'Atari - 2600', 'Sony - PlayStation'
TODOS = ['Nintendinho', 'Super Nintendo', 'Mega Drive', 'Master System', 'Game Gear', 'Game Boy', 'Game Boy Color', 'Game Boy Advance', 'Atari 2600', 'PlayStation']
# As dos jogos livres que têm uma: é o que o app pede sem ninguém mandar.
LIVRES = [f'{NES}/Super Tilt Bro. (World) (v2.2) (UxROM)', f'{MD}/Miniplanets Remix (World) (Aftermarket) (Unl)', f'{MD}/Old Towers (World)', f'{GB}/Shock Lobster (World)', f'{GB}/Tobu Tobu Girl (World)']
FORMAS = {NES: (360, 496), SNES: (512, 372), MD: (360, 504), SG: (360, 504), GB: (480, 480), GBA: (480, 480), ATARI: (360, 484), PS1: (480, 480)}


def capa(lugar, cor, vazio=0):
    """Uma capa de ensaio: a cor, um sol, uma serra e o nome. vazio: uma borda transparente, como a de algumas."""
    onde, nome = lugar.split('/', 1)
    w, h = FORMAS[onde]
    i = Image.new('RGB', (w, h), cor)
    d = ImageDraw.Draw(i)
    d.ellipse((w * .2, h * .3, w * .8, h * .3 + w * .6), fill=tuple(min(255, c + 70) for c in cor))
    d.polygon([(0, h), (0, h * .8), (w * .3, h * .62), (w * .55, h * .82), (w * .8, h * .6), (w, h * .78), (w, h)], fill=tuple(c // 3 for c in cor))
    f = ImageFont.truetype(f'{RAIZ}/assets/titulo.otf', w // 9)
    linhas_, y = [''], h * .07
    for p in nome.split(' (')[0].split(' '):
        x = (linhas_[-1] + ' ' + p).strip()
        if d.textlength(x, font=f) > w * .88:
            linhas_.append(p)
        else:
            linhas_[-1] = x
    for l in linhas_:
        d.text((w * .06, y), l, font=f, fill='white')
        y += w / 7.6
    d.text((w * .06, h * .91), nome[nome.find('('):] if '(' in nome else '', font=ImageFont.truetype(f'{RAIZ}/assets/medio.otf', w // 22), fill='white')
    if vazio:
        o = Image.new('RGBA', (w + 2 * vazio, h + 2 * vazio))
        o.paste(i, (vazio, vazio))
        i = o
    os.makedirs(f'{COLECAO}/{onde}', exist_ok=True)
    i.save(f'{COLECAO}/{onde}/{nome}.png')


def colecao():
    shutil.rmtree(COLECAO, ignore_errors=True)
    for lugar, cor in zip(LIVRES, ((60, 120, 200), (150, 50, 60), (90, 40, 110), (60, 110, 80), (70, 150, 210))):
        capa(lugar, cor)
    for lugar, cor in ((f'{NES}/Micro Mages (World) (Aftermarket) (Unl)', (40, 60, 120)), (f'{MD}/Tanglewood (USA) (Unl)', (190, 90, 40)), (f'{GBA}/Celeste Classic (World)', (170, 60, 90)),
                       (f'{ATARI}/Halo 2600 (World)', (50, 110, 60)), (f'{SG}/Bank Panic (Japan)', (170, 130, 40)), (f'{PS1}/Metal Gear Solid (USA) (Disc 1)', (90, 100, 110))):
        capa(lugar, cor, 14 if 'Celeste' in lugar else 0)
    capa(f'{MD}/Tanglewood (Europe) (Unl)', (30, 120, 120))  # Outra do mesmo jogo, para ele escolher.


def caixas():
    return [x for x in arquivos(f'{CASA}/capas') if x.endswith('-caixa.jpg')]


def pedidos():
    return [l.split(' ', 2)[1:] for l in mesa(get=1)['log'] if l.startswith('capa ')]


def chegam(n, s=60):
    """Espera as capas chegarem, e diz quantas há."""
    fim = time.time() + s * LENTO
    while len(caixas()) < n:
        assert time.time() < fim, (caixas(), pedidos())
        time.sleep(1)
    time.sleep(1.5)
    return len(caixas())


def esquece():
    """Como se nenhuma tivesse vindo ainda."""
    fecha()
    sh(f'rm -f {CASA}/capas/*-caixa.jpg /data/data/{PKG}/shared_prefs/capas.xml')
    mesa(clear=True)


vista = []


def folha_do_jogo(nome):
    topo()
    p = na_estante(nome)
    sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
    time.sleep(.8)
    if nome == 'Tanglewood PT-BR' and not vista:
        vista.append(foto('capas-um-jogo'))
    toca_rolando('Trocar a capa', exato=True, depois=1.5)


def cor_da_caixa(nome):
    """A cor que mais aparece no lugar da caixa deste jogo, na estante."""
    topo()
    p = na_estante(nome)
    if p[1] < 230:  # A caixa está debaixo do alto da tela.
        sh('input swipe 300 400 300 700 500')
        time.sleep(1)
        p = espera(nome, exato=True)
    im = agora().crop((p[0] - 60, p[1] - 150, p[0] + 20, p[1] - 40)).resize((16, 22))
    return tuple(sum(c[k] for c in im.getdata()) // (16 * 22) for k in range(3))


def passos(passo):
    @passo('estante: os dez videogames sempre à vista, e o vazio diz como trazer um jogo', 'caixas')
    def _():
        colecao()
        espera('Desenhar', exato=True)
        toca('Todos os jogos', exato=True, depois=1.2)
        toca('Pular', exato=True)
        espera('Adicionar jogos')
        time.sleep(1.5)
        foto('estante-na-hora')
        t = textos()
        falta = [x for x in TODOS if not any(q in (x, f'{x}, ainda sem jogos') for q in t)]
        assert not falta, (falta, t)
        assert [x for x in t if x.endswith(', ainda sem jogos')] == ['Game Gear, ainda sem jogos', 'PlayStation, ainda sem jogos'], t
        toca('PlayStation, ainda sem jogos', exato=True, depois=1)
        espera('Nenhum jogo de PlayStation ainda', exato=True)
        espera('.chd, .pbp, .iso')
        foto('estante-playstation-vazio')
        toca_ultimo('Adicionar jogos', 1)
        espera('Procurar no tablet e no cartão', exato=True)
        tecla(4, .8)
        toca('Game Gear, ainda sem jogos', exato=True, depois=1)
        espera('terminam em .gg')
        toca('Mega Drive', exato=True, depois=1)
        t = textos()
        assert 'Miniplanets' in t and 'Ralph 4' not in t, t
        foto('estante-so-mega')
        toca('Mega Drive', exato=True, depois=1)  # Outro toque no mesmo mostra todos de novo.
        assert 'Data Storm' in textos() or acha_rolando('Data Storm', exato=True)
        topo()
        toca('Mega Drive', exato=True, depois=1)
        tecla(4, 1)
        espera('Adicionar jogos')
        assert 'Data Storm' in textos() or acha_rolando('Data Storm', exato=True)
        topo()
        gira(1)
        foto('estante-deitada')
        gira(0)

    @passo('capas: as dos jogos livres vêm sozinhas, e uma vez só', 'caixas')
    def _():
        assert chegam(6) == 6, caixas()  # Cinco da coleção, e a do 2048, que veio com o app.
        v = pedidos()
        assert sorted(x[1] for x in v) == sorted(x + '.png' for x in LIVRES) and all(x[0] == '0' for x in v), v
        foto('capas-livres')
        rola(2)
        foto('capas-livres-embaixo')
        mesa(clear=True)
        fecha()
        estante()
        time.sleep(6)
        assert not pedidos(), pedidos()
        a = cor_da_caixa('Miniplanets')
        assert a[0] > a[1] * 1.4, a  # A caixa vermelha está mesmo desenhada.

    @passo('capas: os jogos dele: pelo nome, pelo número do arquivo, pelo código do disco, e nenhuma quando há dúvida', 'caixas')
    def _():
        J = f'{RAIZ}/assets/jogos'
        fecha()
        mesa(clear=True)
        sh(f'mkdir -p {SD}/Jogos')
        discos()
        # O código do disco, na parte do começo que nenhum jogo usa.
        b = bytearray(open('/tmp/ps1/ensaio.bin', 'rb').read())
        b[2352 * 10 + 24:2352 * 10 + 37] = b'SLUS_005.94;1'
        open('/tmp/disco.bin', 'wb').write(b)
        open('/tmp/disco.cue', 'w').write(open('/tmp/ps1/ensaio.cue').read().replace('ensaio.bin', 'meu disco.bin'))
        with zipfile.ZipFile('/tmp/z.zip', 'w', zipfile.ZIP_DEFLATED) as z:
            z.write(f'{J}/tobu-tobu-girl-deluxe.gbc', 'Tobu Tobu Girl (World).gbc')
        for de, para in ((f'{J}/ralph-4.nes', 'micro_mages [!].nes'), (f'{J}/miniplanets.md', 'Tanglewood PT-BR.md'), (f'{J}/the-hat-chooses-the-wizard.gba', 'Celeste Classic.gba'), (f'{J}/2048.a26', 'HALO 2600.a26'), (f'{J}/data-storm.sms', 'Bank Panic.sg'),
                         (f'{J}/old-towers.md', 'Torres Antigas, As (Brazil).bin'), (f'{J}/super-tilt-bro.nes', 'Bro Voador (E).nes'), (f'{J}/shock-lobster.gb', 'Meu Jogo Secreto.gb'), ('/tmp/z.zip', 'garota.zip'), ('/tmp/disco.bin', 'meu disco.bin'), ('/tmp/disco.cue', 'meu disco.cue')):
            adb('push', de, f'{SD}/Jogos/{para}')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        espera('As Torres Antigas', 40, exato=True)
        try:
            espera('Buscando as capas: ', 12)  # O andamento, ao lado de Todos.
            foto('capas-andamento')
        except AssertionError:
            assert len(caixas()) > 12, 'nem o andamento nem as capas'  # Já acabou.
        time.sleep(1)
        assert len(json.loads(sh(f'cat {CASA}/estante.json'))) == 22, sh(f'cat {CASA}/estante.json')[:1500]
        assert chegam(15) == 15, (caixas(), pedidos())
        v = [x[1][:-4] for x in pedidos()]
        for x in (f'{NES}/Micro Mages (World) (Aftermarket) (Unl)', f'{MD}/Tanglewood (USA) (Unl)', f'{GBA}/Celeste Classic (World)', f'{ATARI}/Halo 2600 (World)', f'{SG}/Bank Panic (Japan)', f'{MD}/Old Towers (World)', f'{NES}/Super Tilt Bro. (World) (v2.2) (UxROM)', f'{GB}/Tobu Tobu Girl (World)', f'{PS1}/Metal Gear Solid (USA) (Disc 1)'):
            assert x in v, (x, v)
        assert not any('Secreto' in x or 'Shock' in x for x in v), v
        topo()
        foto('capas-dos-meus')
        rola()
        foto('capas-dos-meus-2')
        rola()
        foto('capas-dos-meus-3')
        x = sh(f'cat /data/data/{PKG}/shared_prefs/capas.xml')
        assert len(re.findall(r'>0\d{5}<', x)) == 1, x  # O que não tem capa: só daqui a um mês pergunta de novo.
        return f'{len(v)} pedidos'

    @passo('capas: trocar a de um jogo: outra da coleção, por outro nome, a tela de abertura, e o app de novo', 'caixas')
    def _():
        topo()
        mesa(clear=True)
        folha_do_jogo('Tanglewood PT-BR')
        espera('Tanglewood (Europe) (Unl)', 20, exato=True)
        time.sleep(2.5)
        foto('capas-trocar')
        toca('Tanglewood (Europe) (Unl)', exato=True, depois=2)
        espera('Adicionar jogos')
        b = cor_da_caixa('Tanglewood PT-BR')
        assert b[1] > b[0] * 1.5, b
        foto('capas-trocada')
        x = sh(f'cat /data/data/{PKG}/shared_prefs/capas.xml')
        assert 'Tanglewood (Europe) (Unl)' in x, x
        folha_do_jogo("Dragon's Castle")
        toca_rolando('Buscar por outro nome', exato=True, depois=1)
        sh('input keyevent 123; ' + 'input keyevent 67; ' * 16)
        escreve('tangle wood')
        tecla(66, 1.5)
        espera('Procurando por “tangle wood”', 20)
        time.sleep(2)
        foto('capas-outro-nome')
        toca('Tanglewood (USA) (Unl)', exato=True, depois=2)
        espera('Adicionar jogos')
        c = cor_da_caixa("Dragon's Castle")
        assert c[0] > c[2] * 1.6, c
        folha_do_jogo("Dragon's Castle")
        toca_rolando('A tela de abertura do jogo', exato=True, depois=1.5)
        d_ = cor_da_caixa("Dragon's Castle")
        assert sum(d_) < sum(c) * .7, (c, d_)
        folha_do_jogo('Tanglewood PT-BR')
        toca_rolando('Deixar o app escolher', exato=True, depois=2.5)
        e = cor_da_caixa('Tanglewood PT-BR')
        assert e[0] > e[2] * 1.6, e
        folha_do_jogo('Ralph 4')
        time.sleep(2)
        foto('capas-sem-nenhuma')
        tecla(4, .8)
        return f'{b} {c} {d_} {e}'

    @passo('capas: uma imagem do tablet vira a capa de um jogo', 'caixas')
    def _():
        im = Image.new('RGB', (700, 1000), (230, 200, 40))
        ImageDraw.Draw(im).ellipse((150, 300, 550, 700), fill=(200, 40, 40))
        im.save('/tmp/minha-capa.jpg', quality=90)
        adb('push', '/tmp/minha-capa.jpg', f'{SD}/Download/minha-capa.jpg')
        sh(f'am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://{SD}/Download/minha-capa.jpg')
        time.sleep(3)
        topo()
        folha_do_jogo('Ralph 4')
        toca_rolando('Uma imagem do tablet', exato=True, depois=3)
        foto('capas-escolher-imagem')
        ponto(110, 150, 2.5)  # A única que há, a primeira das recentes do Android.
        espera('Adicionar jogos', 20)
        time.sleep(2)
        c = cor_da_caixa('Ralph 4')
        foto('capas-a-minha')
        assert c[0] > 120 and c[2] < 110, c
        return str(c)

    @passo('capas: um momento do jogo, posto no cartucho por ele, fica no lugar da capa', 'caixas')
    def _():
        mesa(clear=True)
        antes = len(caixas())
        topo()
        abre_jogo('Miniplanets')
        time.sleep(3)
        pausa()
        toca_rolando('Foto', exato=True, depois=1.5)
        toca('Usar no cartucho', exato=True, depois=2)
        sai()
        assert len(caixas()) == antes - 1, caixas()
        topo()
        foto('capas-momento-no-cartucho')
        fecha()
        estante()
        time.sleep(6)
        assert not pedidos(), pedidos()
        # Quem já tinha posto um momento antes desta versão também não o perde: o app não busca a capa desse.
        fecha()
        f = f'{CASA}/estante.json'
        v = json.loads(sh(f'cat {f}'))
        for x in v:
            if x['p'].endswith('shock-lobster.gb'):
                x['capa'], quem = True, x['id']
        open('/tmp/estante.json', 'w').write(json.dumps(v))
        adb('push', '/tmp/estante.json', '/data/local/tmp/estante.json')
        sh(f'cat /data/local/tmp/estante.json > {f}; rm {CASA}/capas/{quem}-caixa.jpg')
        c = f'/data/data/{PKG}/shared_prefs/capas.xml'
        open('/tmp/capas.xml', 'w').write('\n'.join(l for l in sh(f'cat {c}').split('\n') if quem not in l) + '\n')
        adb('push', '/tmp/capas.xml', '/data/local/tmp/capas.xml')
        sh(f'cat /data/local/tmp/capas.xml > {c}')
        mesa(clear=True)
        estante()
        time.sleep(6)
        assert not pedidos(), pedidos()
        folha_do_jogo('Shock Lobster')
        toca_rolando('Deixar o app escolher', exato=True, depois=4)
        assert [x[1] for x in pedidos()] == [f'{GB}/Shock Lobster (World).png'], pedidos()

    @passo('capas: a coleção que não responde, a segunda que entrega, e nada sai quando está desligada', 'caixas')
    def _():
        esquece()
        mesa(set={'semcapas': 1})
        try:
            estante()
            chegam(6, 90)
            v = pedidos()
            assert any(x[0] == '1' for x in v), v
            esquece()
            mesa(set={'semcapas': 2})
            estante()
            time.sleep(9)
            v = pedidos()
            assert 0 < len(v) <= 8, v  # Três seguidas sem resposta, e ele para.
            toca('Mais opções', exato=True, depois=.8)
            toca('Capas dos jogos', exato=True, depois=1)
            espera('A coleção não respondeu agora')
            foto('capas-sem-resposta')
        finally:
            mesa(set={'semcapas': 0})
        toca('Buscar agora', exato=True, depois=.5)
        chegam(14, 90)
        time.sleep(1)
        t = [x for x in textos() if x.startswith('Capas verdadeiras na estante: ')]
        assert t, textos()
        foto('capas-pagina')
        toca('Buscar as capas verdadeiras', exato=True, depois=.8)
        foto('capas-desligadas')
        toca('OK', exato=True, depois=.6)
        esquece()
        estante()
        toca('Mais opções', exato=True, depois=.8)
        toca('Capas dos jogos', exato=True, depois=1)
        toca('Buscar as capas verdadeiras', exato=True, depois=.8)
        tecla(4, .6)
        fecha()
        sh(f'rm -f {CASA}/capas/*-caixa.jpg')
        mesa(clear=True)
        estante()
        time.sleep(7)
        assert not pedidos(), pedidos()
        return t[0].split('\n')[0]

    @passo('capas: quem já estava aqui fica sabendo', 'caixas')
    def _():
        fecha()
        f = f'/data/data/{PKG}/shared_prefs/prefs.xml'
        x = sh(f'cat {f}')
        assert '<int name="novidade" value="190"' in x, x[-900:]
        open('/tmp/prefs.xml', 'w').write(x.replace('<int name="novidade" value="190"', '<int name="novidade" value="130"'))
        adb('push', '/tmp/prefs.xml', '/data/local/tmp/prefs.xml')
        sh(f'cat /data/local/tmp/prefs.xml > {f}')
        abre()
        espera('Novo: as capas verdadeiras', 15, exato=True)
        time.sleep(3.2)
        foto('novidade-capas')
        toca('Ver a estante', exato=True, depois=1.5)
        espera('Adicionar jogos')
        fecha()
        abre()
        for x in ('Novo: todos os seus jogos do MEGA', 'Novo: botões feitos para cada jogo', 'Novo: você escolhe como andar', 'Novo: tudo vai junto com o seu dedo', 'Novo: um controle montado por você'):  # As novidades seguintes, uma em cada vez.
            espera(x, 15, exato=True)
            toca('Depois', exato=True)
            fecha()
            abre()
        time.sleep(3)
        assert not acha('Novo: '), textos()[:12]
