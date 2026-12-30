#!/usr/bin/env python3
"""Economia de bateria: começa desligada; o que ela muda, e o que volta como estava; sozinha, com a bateria baixa; a tela que
apaga sem ninguém; o Wi-Fi e o Bluetooth que dormem e acordam; o trabalho escondido; o medidor; e a velocidade, que não muda."""
import mao
from mao import *
from tranca import comeco, acesa
from jogos import CASA, arquivos, estante, abre_jogo, sai, segura_em

# Em milissegundos: a soneca dos rádios, o Bluetooth sozinho, a tela de qualquer lugar, a de quem lê ou desenha com a economia, e sem ela.
TEMPOS = '4000 14000 25000 45000 60000'
LUZ = 200  # A de antes, de 0 a 255.


def guardado():
    x = sh(f'cat /data/data/{PKG}/shared_prefs/economia.xml')
    r = dict(re.findall(r'<\w+ name="([^"]+)" value="([^"]*)"', x))
    r.update(re.findall(r'<string name="([^"]+)">([^<]*)</string>', x))
    return r


def poupando():
    time.sleep(.3)
    return guardado().get('agora') == 'true'


def carga(n, tomada=False):
    """A bateria do tablet: quanto tem, e se está na tomada."""
    sh(f'dumpsys battery set usb 0; dumpsys battery set ac {int(tomada)}; dumpsys battery set level {n}')
    time.sleep(1)


def luz(n=None):
    if n is not None:
        sh(f'settings put system screen_brightness_mode 0; settings put system screen_brightness {n}')
    return int(sh('settings get system screen_brightness'))


def radios(**k):
    """O Wi-Fi e o Bluetooth de mentira, como estão."""
    m = re.search(r'data="wifi=(\d) azul=(\d)"', sh('am broadcast -a duo.radios' + ''.join(f' --es {n} {v}' for n, v in k.items())))
    assert m, 'os rádios não responderam'
    return int(m.group(1)), int(m.group(2))


def logo(que, s=14, passo_s=.5):
    fim = time.time() + s * LENTO
    while not que():
        if time.time() > fim:
            return False
        time.sleep(passo_s)
    return True


def tempos(curtos):
    sh(f'echo {TEMPOS} > /data/local/tmp/economia; chmod 644 /data/local/tmp/economia' if curtos else 'rm -f /data/local/tmp/economia')


def bateria(jeito=None):
    """A página da bateria, nos Ajustes."""
    comeco()
    toca('Ajustes', exato=True)
    espera('Tela e som')
    toca_rolando('Economia de bateria', exato=True, depois=1)
    espera('Automática', exato=True)
    if jeito:
        toca(jeito, exato=True, depois=1)


def apagou(ate):
    """Quantos segundos ela ficou acesa depois do último toque."""
    sh('am broadcast -a duo.vigia')
    t = time.time()
    assert logo(lambda: not acesa(), ate), f'a tela não apagou em {ate} s'
    return time.time() - t


def segurando():
    """Se alguma janela segura a tela acesa."""
    return "'WindowManager'" in sh('dumpsys power | grep WAKE_LOCK')


def folha():
    comeco()
    toca('Desenhar', exato=True, depois=2)
    if not acha('Camadas', exato=True):
        toca('Novo', exato=True, depois=1)
        toca('Tablet em pé', depois=2.5)
    if acha('As três ferramentas'):
        tecla(4)
    dispensa()
    espera('Camadas', 30, exato=True)


def passos(passo):
    @passo('bateria: começa desligada, e a página diz quanto tem', 'bateria')
    def _():
        sh('settings put system screen_off_timeout 1800000')
        toca('Todos os jogos', exato=True, depois=1.2)
        toca('Pular', exato=True)
        espera('Adicionar jogos')
        tempos(False)
        luz(LUZ)
        carga(76)
        comeco()
        toca('Ajustes', exato=True)
        espera('Tela e som')
        acha_rolando('Economia de bateria', exato=True)
        assert acha('Desligada', exato=True), textos()
        foto('ajustes-bateria')
        toca('Economia de bateria', exato=True, depois=1)
        espera('76%', exato=True)
        espera('Fora da tomada', exato=True)
        assert acha('Ligue para a bateria durar mais') and not acha('O que ela faz'), textos()
        foto('bateria-desligada')
        carga(76, True)
        espera('Na tomada', exato=True)
        carga(75)
        espera('75%', exato=True)
        assert luz() == LUZ and not poupando()

    @passo('bateria: ligada, a luz baixa; desligada, volta como estava', 'bateria')
    def _():
        toca('Ligada', exato=True, depois=1)
        assert poupando() and 40 < luz() < 110, luz()
        espera('O que ela faz')
        foto('bateria-ligada')
        baixa = luz()
        toca_rolando('Menos luz na tela', exato=True, depois=1)
        assert luz() == LUZ, f'sem essa parte a luz devia voltar: {luz()}'
        foto('bateria-sem-a-luz')
        toca_rolando('Menos luz na tela', exato=True, depois=1)
        assert luz() == baixa, (luz(), baixa)
        p = espera('Brilho durante a economia', exato=True)
        sh(f'input tap {p[2] + (p[4] - p[2]) // 4} {p[1]}')
        time.sleep(1)
        mais_baixa = luz()
        assert mais_baixa < baixa, (mais_baixa, baixa)
        rola(3)
        foto('bateria-ligada-embaixo')
        for _ in range(4):
            sh('input swipe 300 330 300 850 260')
            time.sleep(.4)
        toca('Desligada', exato=True, depois=1)
        assert luz() == LUZ and not poupando(), luz()
        toca('Ligada', exato=True, depois=1)
        assert luz() == mais_baixa, (luz(), mais_baixa)
        # Quem mexe na luz enquanto economiza fica com a que escolheu.
        luz(150)
        toca('Desligada', exato=True, depois=1)
        assert luz() == 150, luz()
        luz(LUZ)
        return f'luz {LUZ} → {baixa} de 255, e {mais_baixa} escolhida na barra'

    @passo('bateria: automática, liga com pouca carga e desliga na tomada', 'bateria')
    def _():
        carga(80)
        toca('Automática', exato=True, depois=1)
        espera('Liga sozinha quando a bateria chega a 30%')
        foto('bateria-automatica')
        assert not poupando()
        carga(31)
        assert not poupando()
        carga(30)
        assert poupando() and luz() < LUZ, luz()
        foto('bateria-automatica-ligou')
        carga(33)
        assert poupando(), 'desligou logo acima do limite'
        carga(34)
        assert not poupando() and luz() == LUZ, luz()
        carga(22)
        assert poupando()
        carga(22, True)
        assert not poupando() and luz() == LUZ, luz()
        toca('30%', exato=True, depois=.8)
        foto('bateria-a-partir-de')
        toca('50%', exato=True, depois=1)
        carga(45)
        assert poupando()
        espera('Liga sozinha quando a bateria chega a 50%')
        tecla(4, 1)
        espera('Automática, a partir de 50%')
        foto('ajustes-bateria-automatica')
        tecla(4, 1)
        espera('Desenhar', exato=True)
        time.sleep(.6)
        foto('inicio-economizando')
        carga(80)
        assert not poupando()

    @passo('bateria: no painel rápido, liga e desliga com um toque', 'bateria')
    def _():
        bateria('Desligada')
        tecla(4, .8)
        tecla(4, .8)
        toca('Brilho', exato=True)
        espera('Luz quente')
        foto('painel-com-economia')
        toca('Economia', exato=True, depois=.6)
        foto('painel-ligou')
        assert poupando() and luz() < LUZ
        toca('Brilho', exato=True)
        espera('Luz quente')
        time.sleep(.6)
        foto('painel-economizando')
        toca('Economia', exato=True, depois=1)
        assert not poupando() and luz() == LUZ, luz()

    @passo('bateria: com a tela de bloqueio ligada, o painel tem duas fileiras', 'bateria')
    def _():
        comeco()
        toca('Ajustes', exato=True)
        espera('Tela e som')
        toca_rolando('Imagem, código ou padrão', depois=1.2)
        toca('Deslizar', exato=True, depois=1)
        tecla(4, .8)
        tecla(4, .8)
        toca('Brilho', exato=True)
        espera('Luz quente')
        time.sleep(.5)
        foto('painel-com-tranca')
        t = textos()
        for x in ('Girar tela', 'Economia', 'Trancar', 'Ajustes'):
            assert x in t, (x, t)
        tecla(4)
        fecha()
        sh(f'rm /data/data/{PKG}/shared_prefs/tranca.xml')

    @passo('bateria: quem já estava aqui fica sabendo, uma vez só', 'bateria')
    def _():
        fecha()
        f = f'/data/data/{PKG}/shared_prefs/prefs.xml'
        x = sh(f'cat {f}')
        assert '<int name="novidade" value="190"' in x, x[-900:]
        open('/tmp/prefs.xml', 'w').write(x.replace('<int name="novidade" value="190"', '<int name="novidade" value="110"'))
        adb('push', '/tmp/prefs.xml', '/data/local/tmp/prefs.xml')
        sh(f'cat /data/local/tmp/prefs.xml > {f}')
        abre()
        espera('Novo: economia de bateria', 15, exato=True)
        time.sleep(.6)
        foto('novidade-bateria')
        toca('Ver como funciona', exato=True, depois=1)
        espera('Automática', exato=True)
        tecla(4, 1)
        fecha()
        abre()
        for x in ('Novo: botões que você sente', 'Novo: as capas verdadeiras', 'Novo: todos os seus jogos do MEGA', 'Novo: botões feitos para cada jogo', 'Novo: você escolhe como andar', 'Novo: tudo vai junto com o seu dedo', 'Novo: um controle montado por você'):  # As novidades seguintes, uma em cada vez.
            espera(x, 15, exato=True)
            toca('Depois', exato=True)
            fecha()
            abre()
        time.sleep(3)
        assert not acha('Novo: ')

    @passo('bateria: o medidor conta quanto vai por hora, com e sem ela', 'bateria')
    def _():
        fecha()
        sh(f'rm -f /data/data/{PKG}/shared_prefs/economia.xml')
        carga(90)
        bateria('Desligada')
        espera('O tablet se mede sozinho')

        def gasta(de, vezes, cada):
            p = espera('Bateria', exato=True)
            carga(de)
            for i in range(vezes + 1):
                t = time.time()
                ponto(p[0], p[1], 0)  # No título, só para a tela não apagar.
                carga(de - 1 - i)
                if i < vezes:
                    time.sleep(max(0, cada * LENTO - (time.time() - t)))

        gasta(88, 4, 21)
        r = guardado()
        assert 'gasto' in r, r
        time.sleep(1)
        toca('Ligada', exato=True, depois=1)
        gasta(80, 4, 27)
        time.sleep(1)
        rola(4)
        time.sleep(.5)
        foto('bateria-medida')
        onde = espera('Quanto este tablet gasta', exato=True)[1]
        carga(74)
        assert espera('Quanto este tablet gasta', exato=True)[1] == onde, 'a página pulou quando a bateria mudou'
        g = [float(x) for x in guardado()['gasto'].split()]
        sem, com = g[0] / g[4], g[1] / g[5]
        t = textos()
        assert com < sem and g[0] == g[1] == 4, g
        assert [x for x in t if x.startswith('De cheia até vazia')] and len([x for x in t if re.fullmatch(r'[\d.,]+% por hora', x)]) == 2, t
        toca('Fechar', exato=True) if acha('Fechar', exato=True) else tecla(4)
        time.sleep(.6)
        for _ in range(3):
            sh('input swipe 300 850 300 330 200')
        toca_rolando('Manutenção', exato=True, depois=1.5)
        acha_rolando('Economia de bateria', exato=True)
        foto('manutencao-bateria')
        return f'{sem:.0f}% por hora sem ela, {com:.0f}% com ela, neste ensaio apressado'

    @passo('bateria: a tela que ninguém toca apaga: no início, no desenho, na escrita e no jogo', 'bateria')
    def _():
        tempos(True)
        carga(80)
        # Sem a economia: uma folha esquecida também acaba apagando, só que bem mais tarde.
        bateria('Desligada')
        folha()
        ponto(300, 600)
        assert segurando(), 'o desenho não segura a tela acesa'
        time.sleep(35 * LENTO)
        ponto(320, 640)
        time.sleep(35 * LENTO)
        assert segurando(), 'um toque não contou'
        assert logo(lambda: not segurando(), 40), 'a folha esquecida ficaria acesa para sempre'
        ponto(300, 600)
        assert segurando(), 'o toque não devolveu a tela'
        r = []
        bateria('Ligada')
        tecla(4, .8)
        tecla(4, .8)
        espera('Desenhar', exato=True)
        ponto(300, 1010, 0)
        r.append(f'no início {apagou(45):.0f} s')
        tecla(26, 2)
        assert acesa()
        folha()
        ponto(300, 600, 0)
        t = apagou(75)
        assert t > 35, f'no desenho apagou cedo demais: {t:.0f} s'
        r.append(f'desenhando {t:.0f} s')
        tecla(26, 2)
        espera('Camadas', exato=True)
        comeco()
        toca('Escrever', exato=True, depois=1.2)
        if acha('Começar', exato=True):
            toca('Começar', exato=True)
        toca('Cadernos', exato=True)
        toca('Caderno novo', exato=True)
        espera('Capa')
        escreve('ensaio')
        toca('Criar', exato=True, depois=2)
        espera('Caneta', exato=True)
        ponto(300, 600, 0)
        t = apagou(75)
        assert t > 35, f'na escrita apagou cedo demais: {t:.0f} s'
        r.append(f'escrevendo {t:.0f} s')
        tecla(26, 2)
        estante()
        abre_jogo('Miniplanets')
        time.sleep(1)
        segura_em(368, 938, 160)
        t = time.time()
        assert logo(lambda: any('Sair do jogo' == x for x in textos_ja()), 100), 'o jogo esquecido não parou sozinho'
        parou = time.time() - t
        assert parou > 55, f'parou cedo demais: {parou:.0f} s'
        foto('jogo-parou-sozinho')
        sh('am broadcast -a duo.vigia')
        assert logo(lambda: not acesa(), 45), 'a tela do jogo parado não apagou'
        r.append(f'jogo parado em {parou:.0f} s, escuro em {time.time() - t:.0f} s')
        tecla(26, 3)
        assert acesa()
        return ', '.join(r)

    @passo('bateria: o Wi-Fi dorme com a tela e acorda com ela; sem a economia, fica como está', 'bateria')
    def _():
        tempos(True)
        carga(80)
        bateria('Ligada')
        radios(azul=1)

        def escuro():
            sh('am broadcast -a duo.vigia')
            tecla(26, .5)
            assert not acesa()

        escuro()
        assert radios()[0] == 1, 'desligou o Wi-Fi na mesma hora'
        assert logo(lambda: radios()[0] == 0), 'o Wi-Fi não dormiu'
        assert guardado().get('wifiMeu') == 'true', guardado()
        tecla(26, 1)
        assert acesa() and radios()[0] == 1, 'o Wi-Fi não acordou com a tela'
        # Quem deixou o Wi-Fi desligado continua com ele desligado.
        radios(wifi=0)
        escuro()
        time.sleep(9 * LENTO)
        tecla(26, 1)
        assert radios()[0] == 0, 'ligou um Wi-Fi que estava desligado'
        radios(wifi=1)
        # Na tomada não há o que economizar.
        carga(80, True)
        escuro()
        time.sleep(9 * LENTO)
        assert radios()[0] == 1, 'dormiu na tomada'
        tecla(26, 1)
        carga(80)
        # O tablet desligado, ou o app fechado pelo Android, com o Wi-Fi dormindo: na volta, ele acorda.
        escuro()
        assert logo(lambda: radios()[0] == 0)
        derruba()
        tecla(26, 2)
        abre()
        time.sleep(1.5)
        assert 'wifiMeu' not in guardado(), guardado()
        # Desligada só esta parte, e depois a economia inteira.
        bateria()
        toca_rolando('O Wi-Fi dorme junto com a tela', exato=True, depois=.8)
        escuro()
        time.sleep(9 * LENTO)
        assert radios()[0] == 1, 'dormiu com essa parte desligada'
        tecla(26, 1)
        bateria()
        toca_rolando('O Wi-Fi dorme junto com a tela', exato=True, depois=.8)
        bateria('Desligada')
        escuro()
        time.sleep(9 * LENTO)
        assert radios()[0] == 1, 'dormiu sem a economia'
        tecla(26, 1)

    @passo('bateria: enquanto uma HQ baixa, o Wi-Fi espera', 'bateria')
    def _():
        tempos(True)
        bateria('Ligada')
        link = mesa(get=1)['link']
        comeco()
        toca('Biblioteca', exato=True, depois=1.5)
        if not acha('Colar link do MEGA'):
            toca('Adicionar quadrinhos')
        toca('Colar link do MEGA')
        espera('Abrir no tablet')
        escreve(link)
        tecla(66, 2)
        toca('Guardar no tablet', 40)
        espera('Omnibus', 40)
        time.sleep(2)

        def prontas():
            return len(set(re.findall(r'Série Longa \d+\.cbz(?!\.part)', sh(f'ls -R /storage/sdcard/Android/data/{PKG}/files/HQs /mnt/sdcard/Android/data/{PKG}/files/HQs 2>/dev/null'))))

        # Uma internet lenta: doze HQs, uma depois da outra.
        mesa(set={'delay': 1300})
        try:
            segura('Pasta Séries')
            toca('Salvar a pasta')
            espera('Livres')
            toca('Salvar', exato=True, depois=2)
            foto('bateria-baixando')
            sh('am broadcast -a duo.vigia')
            tecla(26, .5)
            assert not acesa()
            visto = []
            fim = time.time() + 170 * LENTO
            while not visto or visto[-1][1] < 12:
                assert time.time() < fim, visto
                time.sleep(2)
                w = radios()[0]
                visto.append((w, prontas()))
                assert w == 1 or visto[-1][1] >= 12, f'o Wi-Fi dormiu no meio: {visto}'
            assert len(visto) > 6, f'chegaram antes do tempo, e este ensaio não disse nada: {visto}'
            assert logo(lambda: radios()[0] == 0, 40, 2), 'o Wi-Fi não dormiu depois que tudo chegou'
        finally:
            mesa(set={'delay': 60})
        tecla(26, 1.5)
        assert radios()[0] == 1
        foto('bateria-baixou')
        return f'esperou {2 * len(visto)} s, até a última'

    @passo('bateria: o Bluetooth sem nada conectado desliga, e volta com o Jogar', 'bateria')
    def _():
        tempos(True)
        bateria('Ligada')
        tecla(4, .8)
        tecla(4, .8)
        espera('Desenhar', exato=True)

        radios(azul=1)
        assert radios()[1] == 1
        assert logo(lambda: radios()[1] == 0, 28), 'ficou ligado à toa'
        toca('Todos os jogos', exato=True, depois=1)
        assert radios()[1] == 1, 'não voltou com o Jogar'
        # Com um controle conectado, ele não desliga.
        radios(controle=1)
        time.sleep(19 * LENTO)
        assert radios()[1] == 1, 'desligou com um controle conectado'
        radios(controle=0)
        assert logo(lambda: radios()[1] == 0, 28), 'não desligou depois que o controle saiu'
        # No escuro ele também tem o tempo dele, que não é o do Wi-Fi: dá para mandar um arquivo do celular.
        sh('am broadcast -a duo.vigia')
        if not acesa():  # Ninguém tocou nela durante a espera.
            tecla(26, 1.5)
        radios(azul=1, wifi=1)
        tecla(26, .3)
        assert not acesa()
        assert logo(lambda: radios()[0] == 0) and radios()[1] == 1, 'o Bluetooth foi junto com o Wi-Fi'
        assert logo(lambda: radios()[1] == 0, 35), 'no escuro, ficou ligado à toa'
        tecla(26, 1.5)
        tecla(4, 1)
        toca('Todos os jogos', exato=True, depois=1.5)
        assert radios()[1] == 1, 'não voltou com o Jogar'

    @passo('bateria: procurar as capas dos jogos espera a tomada', 'bateria')
    def _():
        tempos(False)
        bateria('Ligada')
        mesa(clear=True)
        capas = lambda: [l for l in mesa(get=1)['log'] if l.startswith('capa ')]
        jogo = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'jogos', 'old-towers.md')
        sh('mkdir -p /sdcard/Jogos/Mega')
        adb('push', jogo, '/sdcard/Jogos/Mega/Torres Antigas, As (Brazil).bin')
        estante()
        toca('Adicionar jogos', exato=True, depois=.8)
        toca('Procurar no tablet e no cartão', exato=True, depois=2)
        espera('As Torres Antigas', 40, exato=True)
        time.sleep(16 * LENTO)
        antes = set(arquivos(f'{CASA}/capas'))
        foto('bateria-capa-esperando')
        assert len([x for x in antes if not x.endswith('-caixa.jpg')]) == 12 and not capas(), (antes, capas())
        carga(80, True)
        assert logo(lambda: any('Old Towers' in x for x in capas()), 40, 2), 'nem na tomada ele buscou a capa'
        assert logo(lambda: set(arquivos(f'{CASA}/capas')) > antes, 60, 2), 'nem na tomada ele procurou'
        time.sleep(1.5)
        foto('bateria-capa-achada')
        carga(80)

    @passo('bateria: o jogo corre igual, com e sem ela', 'bateria')
    def _():
        tempos(False)
        r = {}
        for jeito in ('Desligada', 'Ligada'):
            bateria(jeito)
            estante()
            abre_jogo('Old Towers')
            time.sleep(1.5)
            segura_em(368, 938, 160)
            time.sleep(9)
            sai()
            time.sleep(1)
            x = sh(f'cat /data/data/{PKG}/shared_prefs/jogos.xml')
            r[jeito] = [int(re.search(rf'<int name="{q}-md" value="(\d+)"', x).group(1)) for q in ('ritmo', 'vistas')]
        assert r['Ligada'][0] >= r['Desligada'][0] - 2 and r['Ligada'][1] >= r['Desligada'][1] - 3, r
        bateria('Desligada')
        assert luz() == LUZ, luz()
        fecha()
        sh('dumpsys battery reset; settings put system screen_off_timeout 60000')
        return ', '.join(f'{k.lower()}: {v[0]}% da velocidade, {v[1]} imagens por segundo' for k, v in r.items())
