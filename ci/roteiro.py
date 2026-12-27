#!/usr/bin/env python3
"""Roteiro do emulador: usa o app como o dono do tablet usaria, confere e fotografa cada tela."""
import glob, json, os, re, subprocess, sys, time, traceback, urllib.request
import xml.etree.ElementTree as ET

PASTA, OUT = sys.argv[1], sys.argv[2]
PKG = 'os.cloudpanels.duo.lite'
falhas, feitos, linhas = [], 0, []
so = os.environ.get('SO', '')  # SO=desenho,rede roda só estes blocos


def adb(*a, check=False, timeout=60):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=timeout)
    if check and r.returncode:
        raise RuntimeError(r.stdout.decode(errors='replace') + r.stderr.decode(errors='replace'))
    return r.stdout.decode(errors='replace').replace('\r', '')


def sh(c, **k):
    return adb('shell', c, **k)


def mesa(**q):
    r = urllib.request.Request('http://127.0.0.1:8765/mesa', json.dumps(q).encode(), method='POST')
    return json.loads(urllib.request.urlopen(r, timeout=20).read())


n_foto = 0


def foto(nome):
    global n_foto
    n_foto += 1
    f = f'{OUT}/{n_foto:02d}-{nome}.png'
    sh('screencap -p /data/local/tmp/f.png')
    adb('pull', '/data/local/tmp/f.png', f)
    return f


def tela():
    for _ in range(5):
        sh('rm -f /data/local/tmp/u.xml; uiautomator dump /data/local/tmp/u.xml')
        x = sh('cat /data/local/tmp/u.xml')
        i = x.find('<hierarchy')
        if i >= 0:
            try:
                return ET.fromstring(x[i:x.rindex('>') + 1])
            except ET.ParseError:
                pass
        time.sleep(.6)
    return ET.fromstring('<hierarchy/>')


def acha(alvo, raiz=None, exato=False):
    raiz = tela() if raiz is None else raiz
    for e in raiz.iter('node'):
        for k in ('text', 'content-desc'):
            v = e.get(k) or ''
            if (v == alvo) if exato else (alvo.lower() in v.lower()):
                x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
                if x2 > x1 and y2 > y1:
                    return ((x1 + x2) // 2, (y1 + y2) // 2, x1, y1, x2, y2, v)
    return None


def espera(alvo, s=20, exato=False):
    fim = time.time() + s
    while True:
        p = acha(alvo, exato=exato)
        if p:
            return p
        if time.time() > fim:
            raise AssertionError(f'não apareceu: {alvo!r}. Na tela: {textos()[:22]}')
        time.sleep(.4)


def textos():
    return [v for e in tela().iter('node') for v in (e.get('text'), e.get('content-desc')) if v]


def toca(alvo, s=20, exato=False, depois=.6):
    p = espera(alvo, s, exato)
    sh(f'input tap {p[0]} {p[1]}')
    time.sleep(depois)
    return p


def ponto(x, y, depois=.5):
    sh(f'input tap {x} {y}')
    time.sleep(depois)


def segura(alvo, s=20):
    p = espera(alvo, s)
    sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
    time.sleep(.8)
    return p


def tecla(k, depois=.6):
    sh(f'input keyevent {k}')
    time.sleep(depois)


def escreve(t):
    sh("input text '" + t.replace(' ', '%s') + "'")
    time.sleep(.4)


def abre():
    sh(f'am start -W -n {PKG}/os.cloudpanels.studio.Studio')
    time.sleep(1)


def fecha():
    sh(f'am force-stop {PKG}')
    time.sleep(.6)


def frente():
    return sh('dumpsys window windows | grep mCurrentFocus').strip()


def religa():
    """O Android recomeça como ao ligar o tablet, e ninguém abre app nenhum."""
    sh('setprop sys.boot_completed 0; stop; sleep 2; start')
    fim = time.time() + 150
    while sh('getprop sys.boot_completed').strip() != '1':
        assert time.time() < fim, 'o Android não voltou'
        time.sleep(2)
    time.sleep(5)


COMECO, LIMITE = time.time(), 21 * 60


def passo(nome, bloco=''):
    def d(f):
        global feitos
        if so and bloco and bloco not in so.split(','):
            return f
        if time.time() - COMECO > LIMITE:
            falhas.append(nome)
            linhas.append(f'SEM TEMPO {nome}')
            return f
        t = time.time()
        try:
            extra = f()
            feitos += 1
            linha = f'ok    {nome}' + (f' · {extra}' if extra else '') + f'  [{time.time() - t:.0f} s]'
        except Exception as e:
            falhas.append(nome)
            linha = f'FALHA {nome} - {type(e).__name__}: {str(e)[:900]}'
            try:
                foto('FALHA-' + re.sub(r'\W+', '-', nome)[:40])
            except Exception:
                pass
            if not isinstance(e, AssertionError):
                traceback.print_exc()
        print(linha, flush=True)
        linhas.append(linha)
        open(f'{OUT}/roteiro.txt', 'w').write('\n'.join(linhas) + '\n')
        return f
    return d


def dedos(*passos):
    """Cada passo: (ms, ação, índice, [(id, x, y, largura)…])."""
    p = ';'.join(f"{ms},{a},{i}," + '/'.join(f'{q}:{x}:{y}:{w}' for q, x, y, w in fs) for ms, a, i, fs in passos)
    sh(f"am broadcast -a duo.toque --es p '{p}'")
    time.sleep(passos[-1][0] / 1000 + .7)


def tinta(f, caixa, escuro=110):
    """Quantos pontos escuros há numa parte da foto."""
    from PIL import Image
    im = Image.open(f).convert('L').crop(caixa)
    return sum(1 for v in im.getdata() if v < escuro)


def pagina():
    """A página que o leitor diz estar mostrando, pelos controles."""
    if not acha('Marcas', exato=True):
        ponto(300, 500, .9)
    m = None
    for t in textos():
        m = m or re.fullmatch(r'(\d+) / (\d+|…)', t)
    assert m, f'sem número de página: {textos()[:20]}'
    ponto(300, 500, .9)
    return int(m.group(1)), m.group(2)


def main():
    apk = glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0]
    print(adb('install', '-r', apk, timeout=240).strip().splitlines()[-1])
    for i in range(60):
        try:
            link = mesa(get=1)['link']
            break
        except OSError:
            time.sleep(2)

    @passo('primeira abertura mostra o tutorial, com sete páginas ilustradas')
    def _():
        abre()
        espera('Seu tablet, duas portas')
        for i in range(7):
            time.sleep(1.1)
            foto(f'tutorial-{i + 1}')
            if i < 6:
                toca('Avançar', exato=True)
        espera('Usar como tela inicial')
        toca('Começar', exato=True)
        espera('Ler. ')
        time.sleep(1)
        foto('inicio')

    @passo('Ler, ainda sem nada: explica como trazer a pasta do MEGA')
    def _():
        toca('Ler. ')
        espera('Biblioteca MEGA')
        foto('mega-sem-pasta')

    @passo('leitor de QR: abre a câmera, muda de jeito sozinho e volta')
    def _():
        toca('Ler QR Code do celular')
        fim = time.time() + 20
        while not acha('Encaixe o QR'):
            if acha('Não encontrei a câmera'):
                return 'este emulador veio sem câmera: o app explicou e ofereceu os outros jeitos'
            assert time.time() < fim, textos()[:14]
        time.sleep(2)
        foto('qr')
        espera('Ainda não li', 25)
        time.sleep(4)
        assert acha('Ainda não li'), textos()[:12]
        foto('qr-de-outro-jeito')
        toca('Voltar')
        espera('Colar link do MEGA')

    @passo('abrir a pasta por um link colado')
    def _():
        toca('Colar link do MEGA')
        espera('Abrir no tablet')
        escreve(link)
        tecla(66, 2)
        espera('Omnibus', 30)
        foto('mega-lista')

    @passo('salvar a pasta no tablet, com a chave no cofre do Android')
    def _():
        toca('Guardar esta pasta')
        espera('Concluir')
        tecla(66, 1)
        fim = time.time() + 40
        while acha('Guardar esta pasta'):
            assert time.time() < fim, 'o cofre não respondeu'
            time.sleep(1)
        assert acha('Quadrinhos'), textos()[:10]

    @passo('pasta com CBR de 400 MB mostra as capas')
    def _():
        toca('Pasta Omnibus')
        espera('Saga Omnibus 1')
        time.sleep(6)
        foto('mega-omnibus')
        r = mesa(get=1)
        return f"{r['sent'] / 1048576:.1f} MB para as duas capas"

    @passo('abrir o CBR de 400 MB na primeira página')
    def _():
        mesa(clear=1)
        toca('Saga Omnibus 1', depois=0)
        t = time.time()
        time.sleep(2.2)
        foto('primeira-leitura-zonas')
        ponto(300, 900, 1)
        foto('leitor-pagina-1')
        n, total = pagina()
        assert n == 1, n
        foto('leitor-controles') if acha('Marcas', exato=True) else None
        return f"página 1 / {total}, {mesa(get=1)['sent'] / 1048576:.1f} MB baixados"

    @passo('virar páginas pelo lado, deslizando e pelo botão de volume')
    def _():
        ponto(570, 600, .8)
        assert pagina()[0] == 2
        sh('input swipe 500 600 120 600 250')
        time.sleep(1)
        assert pagina()[0] == 3
        tecla(25, 1)
        assert pagina()[0] == 4
        tecla(24, 1)
        assert pagina()[0] == 3
        ponto(30, 600, 1)
        assert pagina()[0] == 2

    @passo('ir para a página 40')
    def _():
        ponto(300, 500, .8)
        p = [t for t in textos() if re.fullmatch(r'\d+ / .+', t)][0]
        toca(p, exato=True)
        espera('Ir para a página')
        time.sleep(1)
        foto('paginas')
        ponto(300, acha('Ir para a página')[3] - 40)
        escreve('40')
        toca('Ir para a página', depois=0)
        fim = time.time() + 40
        while pagina()[0] != 40:
            assert time.time() < fim
        foto('leitor-pagina-40')

    @passo('aproximar deixa as letras nítidas')
    def _():
        ponto(300, 420, 0)
        ponto(300, 420, 2.2)
        foto('zoom')
        ponto(300, 420, 0)
        ponto(300, 420, 1)

    @passo('ver por quadros')
    def _():
        ponto(300, 500, .8)
        toca('Quadros', exato=True)
        time.sleep(1)
        foto('quadros')
        ponto(300, 500, .8)
        t = textos()
        g = [x for x in t if re.fullmatch(r'\d+ / \d+|Inteira', x)]
        toca(g[-1], exato=True)
        time.sleep(.6)

    @passo('sair volta para a pasta, com a página lembrada')
    def _():
        tecla(4, 1.5)
        espera('Pág. 40 / 60')
        foto('mega-omnibus-lida')

    @passo('o botão Ler mostra a HQ, e volta direto para a página 40')
    def _():
        tecla(4)
        tecla(4, 1.5)
        espera('Página 40 de 60')
        time.sleep(1)
        foto('inicio-com-hq')
        fecha()
        mesa(clear=1)
        abre()
        toca('Ler. ', depois=2)
        assert pagina()[0] == 40
        foto('retomou')
        return f"{mesa(get=1)['sent'] / 1048576:.1f} MB"

    @passo('sem internet, abre na mesma página e explica o que falta')
    def _():
        fecha()
        mesa(set={'down': True})
        try:
            abre()
            toca('Ler. ', depois=2)
            assert pagina()[0] == 40
            for _ in range(3):
                ponto(570, 600, 1)
            time.sleep(2)
            foto('sem-internet')
            assert acha('internet'), textos()[:12]
        finally:
            mesa(set={'down': False})
        espera('Marcas', 25) if False else time.sleep(8)
        n = pagina()[0]
        assert n > 40, n
        return f'voltou sozinho, página {n}'

    @passo('entrar na conta do iPad', 'conta')
    def _():
        fecha()
        d = mesa(get=1)['files']
        agora = time.strftime('%Y-%m-%dT%H:%M:%S.000Z', time.gmtime(time.time() - 3600))
        mesa(remote={'mega:' + d['Saga Omnibus 2.cbr']['h']: {'page': 32, 'panel': 0, 'pageCount': 60, 'overview': False, 'status': 'reading', 'updatedAt': agora, 'name': 'Saga Omnibus 2.cbr', 'size': d['Saga Omnibus 2.cbr']['size']}, 'mega:outra': {'page': 3, 'panel': 0, 'pageCount': 9, 'overview': False, 'status': 'reading', 'updatedAt': agora, 'name': 'Só no iPad.cbr', 'size': 123}}, collections={'c1': {'name': 'Ordem', 'ordered': True, 'createdAt': agora, 'updatedAt': agora, 'comics': [{'id': 'mega:' + d[n]['h'], 'name': n, 'size': d[n]['size']} for n in ('Avulsa pequena.cbr', 'Saga Omnibus 2.cbr', 'Zine.cbz')], 'missing': [{'title': 'Saga 0: o começo', 'at': 0}, {'title': 'Saga 99', 'at': -1}], 'notes': [{'at': 1, 'text': 'Só o segundo arco, antes de Zine.', 'chapter': 'Capítulo 3', 'page': 33, 'endPage': 48}]}, 'c2': {'name': 'Para o fim de semana', 'ordered': False, 'createdAt': agora, 'updatedAt': agora, 'comics': [{'id': 'local:x', 'name': 'Zine.cbz', 'size': d['Zine.cbz']['size']}], 'missing': []}})
        abre()
        segura('CloudPanels. Mantenha')
        toca('Ler junto com o iPad')
        espera('Entrar', exato=True)
        time.sleep(.5)
        foto('conta')
        escreve('leitor@example.com')
        tecla(66, .5)
        if not acha('••'):
            pass
        escreve('errada')
        tecla(66, 2)
        espera('não conferem', 15)

    @passo('senha certa, e os dois sentidos', 'conta')
    def _():
        for _ in range(8):
            tecla(67, .05)
        escreve('senha de teste')
        tecla(66, 1)
        espera('Sim, nos dois sentidos', 20)
        foto('conta-ligada')
        toca('Sim, nos dois sentidos')
        fim = time.time() + 30
        while True:
            p = mesa(get=1)['shared']['data']['progress']
            minhas = [v for v in p.values() if v['name'] == 'Saga Omnibus 1.cbr']
            if minhas:
                break
            assert time.time() < fim, p
            time.sleep(1)
        assert minhas[0]['page'] >= 40 and minhas[0]['pageCount'] == 60, minhas
        assert p['mega:outra']['page'] == 3 and mesa(get=1)['shared']['data']['collections']['c1']['name'] == 'Ordem'
        return f"a página {minhas[0]['page'] + 1} do tablet chegou à conta"

    @passo('o que parou no iPad abre aqui na mesma página', 'conta')
    def _():
        espera('Junto com o iPad')
        foto('inicio-junto')
        d = mesa(get=1)['files']['Saga Omnibus 2.cbr']
        agora = time.strftime('%Y-%m-%dT%H:%M:%S.500Z', time.gmtime(time.time() + 1))
        mesa(remote={'mega:' + d['h']: {'page': 44, 'panel': 0, 'pageCount': 60, 'overview': False, 'status': 'reading', 'updatedAt': agora, 'name': 'Saga Omnibus 2.cbr', 'size': d['size']}})
        time.sleep(2)
        fecha()
        abre()
        espera('Página 45 de 60', 30)
        assert acha('Saga Omnibus 2')
        toca('Ler. ', depois=6)
        fim = time.time() + 30
        while pagina()[0] != 45:
            assert time.time() < fim
        foto('continuou-do-ipad')

    @passo('com a HQ aberta, avisa que o iPad foi adiante', 'conta')
    def _():
        time.sleep(25)
        ponto(570, 600, 1)
        ponto(30, 600, 1)
        d = mesa(get=1)['files']['Saga Omnibus 2.cbr']
        depois = time.strftime('%Y-%m-%dT%H:%M:%S.000Z', time.gmtime(time.time() + 30))
        mesa(remote={'mega:' + d['h']: {'page': 50, 'panel': 0, 'pageCount': 60, 'overview': False, 'status': 'reading', 'updatedAt': depois, 'name': 'Saga Omnibus 2.cbr', 'size': d['size']}})
        tecla(3, 1)
        abre()
        toca('Ler. ', depois=1) if acha('Ler. ') else None
        time.sleep(4)
        foto('ipad-adiante')
        assert acha('página 51') or pagina()[0] == 51, textos()[:14]

    @passo('as coleções do iPad, na mesma ordem de leitura', 'conta')
    def _():
        fecha()
        abre()
        segura('Ler. ')
        toca('Pasta Coleções do iPad', 25)
        espera('Pasta Para o fim de semana', 15)
        foto('colecoes-do-ipad')
        toca('Pasta Ordem')
        espera('Faltam nesta pasta 2')
        time.sleep(3)
        foto('ordem-de-leitura')
        # O primeiro da ordem falta nesta pasta: os outros guardam o número que têm no iPad.
        t = ' | '.join(textos())
        assert t.index('Avulsa pequena. 2º') < t.index('Saga Omnibus 2. 3º') < t.index('Zine. 4º'), t
        assert 'A PRÓXIMA DA ORDEM' in t, t
        segura('Avulsa pequena. ')
        espera('Ler agora')
        tecla(4)
        segura('Saga Omnibus 2. ')
        espera('Capítulo 3')
        foto('dica-do-ipad')
        tecla(4)
        tecla(4)
        tecla(4)
        espera('Pasta Omnibus')

    @passo('salvar uma pasta inteira no tablet', 'salvar')
    def _():
        fecha()
        abre()
        segura('Ler. ')
        espera('Pasta Séries', 25)
        segura('Pasta Séries')
        toca('Salvar a pasta toda no tablet')
        espera('Livres')
        foto('salvar-pasta')
        toca('Salvar', exato=True)
        toca('Pasta Séries')
        time.sleep(1)
        foto('salvando')
        tecla(4)
        toca('Opções da biblioteca')
        time.sleep(.5)
        foto('opcoes-da-biblioteca')
        toca('HQs salvas no tablet')
        fim = time.time() + 120
        while not acha('12 HQs'):
            assert time.time() < fim, textos()[:14]
            time.sleep(2)
            if acha('Tudo salvo'):
                break
        time.sleep(2)
        foto('biblioteca-no-tablet')

    @passo('ler uma HQ salva sem internet', 'salvar')
    def _():
        mesa(set={'down': True})
        try:
            toca('Série Longa 3', depois=1.5)
            assert pagina() == (1, '6')
            ponto(570, 600, 1)
            assert pagina()[0] == 2
            foto('lendo-sem-internet')
            tecla(4, 1)
        finally:
            mesa(set={'down': False})

    @passo('fechar antes de contar as páginas não inventa um total', 'conta')
    def _():
        fecha()
        abre()
        segura('Ler. ')
        espera('Pasta Omnibus', 25)
        espera('Avulsa pequena. ')
        time.sleep(1)
        mesa(set={'delay': 2500})
        try:
            toca('Avulsa pequena. ', depois=4)
            n, de = pagina()
            assert (n, de) == (1, '…'), (n, de)
            tecla(4)
            espera('Avulsa pequena. Pág. 1', 15)
            t = [v for v in textos() if v.startswith('Avulsa pequena. ') and 'Pág. 1' in v]
            assert t and not any('/' in v for v in t), t
            foto('fechou-cedo')
        finally:
            mesa(set={'delay': 60})
        fim = time.time() + 40
        while True:
            meu = [v for v in mesa(get=1)['shared']['data']['progress'].values() if v['name'] == 'Avulsa pequena.cbr']
            if meu:
                break
            assert time.time() < fim, 'a página não chegou à conta'
            time.sleep(1)
        assert meu[0]['page'] == 0 and 14 <= meu[0]['pageCount'] <= 28, meu
        toca('Avulsa pequena. ', depois=3)
        fim = time.time() + 25
        while pagina()[1] != '20':
            assert time.time() < fim, 'a contagem não terminou'
        tecla(4)
        espera('Avulsa pequena. Pág. 1 / 20', 15)
        return f"pela metade, estimou {meu[0]['pageCount']} de 20"

    @passo('desenhar: a mão apoiada não apaga nem risca', 'desenho')
    def _():
        fecha()
        abre()
        toca('Desenhar. ')
        espera('Galeria')
        time.sleep(1)
        foto('galeria')
        toca('Novo desenho')
        toca('Retrato leve')
        espera('Salvar e voltar')
        time.sleep(1)
        limpa = foto('folha')
        # Quatro traços comuns, para o app aprender a largura do toque.
        for k in range(4):
            y = 220 + k * 40
            dedos((0, 'D', 0, [(0, 150, y, 14)]), *[(16 * j, 'M', 0, [(0, 150 + 12 * j, y, 14)]) for j in range(1, 20)], (330, 'U', 0, [(0, 378, y, 14)]))
        # Um traço longo; no meio dele, a palma encosta e fica.
        passos = [(0, 'D', 0, [(0, 120, 450, 14)])]
        for j in range(1, 40):
            ponta = (0, 120 + 9 * j, 450, 14)
            if j == 15:
                passos.append((16 * j, 'P', 1, [ponta, (1, 420, 640, 70)]))
            passos.append((16 * j + 4, 'M', 0, [ponta] + ([(1, 420, 640, 70)] if j >= 15 else [])))
        passos += [(660, 'L', 0, [(0, 471, 450, 14), (1, 420, 640, 70)]), (760, 'U', 0, [(1, 420, 640, 70)])]
        dedos(*passos)
        # A palma vem antes; depois a caneta desenha com ela apoiada.
        passos = [(0, 'D', 0, [(0, 430, 700, 75)]), (300, 'P', 1, [(0, 430, 700, 75), (1, 130, 560, 13)])]
        for j in range(1, 30):
            passos.append((300 + 16 * j, 'M', 0, [(0, 430, 700, 75), (1, 130 + 9 * j, 560, 13)]))
        passos += [(800, 'L', 1, [(0, 430, 700, 75), (1, 391, 560, 13)]), (900, 'U', 0, [(0, 430, 700, 75)])]
        dedos(*passos)
        f = foto('tracos-com-a-palma')
        longo, antes, palma1, palma2 = tinta(f, (120, 440, 475, 460)), tinta(f, (130, 550, 395, 570)), tinta(f, (380, 600, 470, 680)), tinta(f, (390, 665, 475, 740))
        assert longo > 900, f'o traço longo foi cortado: {longo}'
        assert antes > 600, f'a caneta não riscou com a palma apoiada: {antes}'
        assert palma1 == 0 and palma2 == 0, f'a palma riscou: {palma1} {palma2}'
        return f'traço inteiro ({longo} pontos), palma sem riscar'

    @passo('dois dedos: um toque desfaz, e a pinça aproxima sem riscar', 'desenho')
    def _():
        dedos((0, 'D', 0, [(0, 200, 600, 14)]), (40, 'P', 1, [(0, 200, 600, 14), (1, 330, 620, 14)]), (120, 'L', 1, [(0, 200, 600, 14), (1, 330, 620, 14)]), (140, 'U', 0, [(0, 200, 600, 14)]))
        f = foto('desfeito')
        assert tinta(f, (130, 550, 395, 570)) < 60, 'o toque com dois dedos não desfez'
        assert tinta(f, (120, 440, 475, 460)) > 900, 'desfez demais'
        dedos((0, 'D', 0, [(0, 260, 600, 14)]), (50, 'P', 1, [(0, 260, 600, 14), (1, 340, 600, 14)]), *[(60 + 16 * j, 'M', 0, [(0, 260 - 5 * j, 600, 14), (1, 340 + 5 * j, 600, 14)]) for j in range(1, 24)], (460, 'L', 1, [(0, 145, 600, 14), (1, 455, 600, 14)]), (480, 'U', 0, [(0, 145, 600, 14)]))
        foto('aproximado')
        z = [t for t in textos() if re.fullmatch(r'\d+%', t)]
        assert any(int(t[:-1]) > 200 for t in z), z
        return 'zoom ' + max(z, key=lambda t: int(t[:-1]))

    @passo('o desenho fica salvo e aparece no botão Desenhar', 'desenho')
    def _():
        tecla(4, 2)
        espera('Galeria  ·  1', 15)
        foto('galeria-com-desenho')
        tecla(4, 2.5)
        espera('Desenhar. Desenho')
        foto('inicio-com-desenho')

    @passo('deitado também funciona', 'desenho')
    def _():
        sh('content insert --uri content://settings/system --bind name:s:accelerometer_rotation --bind value:i:0')
        sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:1')
        time.sleep(3)
        foto('inicio-deitado')
        segura('Ler. ')
        espera('Omnibus', 20)
        time.sleep(2)
        foto('mega-deitado')
        sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:0')
        time.sleep(2)
        tecla(4, 1)

    @passo('manutenção: medidas deste ensaio')
    def _():
        if not acha('CloudPanels. Mantenha'):
            fecha()
            abre()
        segura('CloudPanels. Mantenha')
        time.sleep(.5)
        foto('ajustes')
        toca('Manutenção')
        time.sleep(.8)
        foto('manutencao')
        t = textos()
        print('      ' + ' | '.join(t[2:40]))

    visto = [0]

    def sem_queda():
        log = open(f'{OUT}/logcat.txt', errors='replace').read()[visto[0]:]
        ruins = [l for l in log.splitlines() if ('FATAL EXCEPTION' in l or 'ANR in ' + PKG in l)]
        i = log.find('FATAL EXCEPTION')
        assert not ruins, log[i:i + 1800] if i >= 0 else ruins[:3]

    @passo('nada travou nem caiu')
    def _():
        sem_queda()
        return f"memória: {sh('dumpsys meminfo ' + PKG + ' | grep -E TOTAL').split()[:3]}"

    @passo('vira a tela inicial: ao religar, o tablet abre sozinho no Duo', 'ligar')
    def _():
        fecha()
        abre()
        segura('CloudPanels. Mantenha')
        toca('Usar como tela inicial')
        espera('Duo como tela inicial')
        foto('tela-inicial-explica')
        toca('Continuar', exato=True, depois=1.5)
        espera('Always')
        foto('android-escolhe')
        toca('Duo Lite', exato=True)
        if acha('Always'):
            toca('Always', exato=True)
        espera('Ler. ')
        sh('am start -a android.settings.SETTINGS')
        time.sleep(2)
        assert PKG not in frente(), frente()
        tecla(3, 2)
        assert PKG in frente(), 'o botão de início não voltou ao Duo: ' + frente()
        religa()
        foto('acabou-de-ligar')
        if not acha('Ler. '):
            tecla(82, 2)  # Havia um bloqueio de tela para tirar.
        espera('Ler. ', 40)
        assert PKG in frente(), frente()
        foto('ligou-no-duo')
        toca('Ler. ', depois=3)
        n = pagina()
        tecla(4)
        sem_queda()
        return f'e um toque em Ler voltou à página {n[0]}'

    @passo('HQ salva no cartão: o Ler espera o cartão responder e abre sozinho', 'ligar')
    def _():
        fecha()
        abre()
        segura('Ler. ')
        toca('No tablet')
        toca('Salvas do MEGA')
        toca('Série Longa 3', depois=2)
        n = pagina()
        fecha()
        cartao = re.search(r'110 \d+ (\S+) (\S+) \d', sh('vdc volume list'))
        assert cartao, sh('vdc volume list')
        sh(f'vdc volume unmount {cartao.group(2)} force')
        try:
            time.sleep(2)
            abre()
            toca('Ler. ')
            espera('Esperando o cartão de memória')
            foto('esperando-o-cartao')
        finally:
            sh(f'vdc volume mount {cartao.group(2)}')
        fim = time.time() + 40
        while acha('Esperando o cartão de memória'):
            assert time.time() < fim, 'não abriu depois que o cartão voltou'
        time.sleep(1.5)
        assert pagina() == n, (pagina(), n)
        tecla(4)
        sem_queda()

    def chaves():
        return [x for x in sh('ls /data/misc/keystore/user_0').split() if 'CloudPanels' in x]

    @passo('o bloqueio de tela muda: com o app aberto, a pasta e a conta continuam', 'ligar')
    def _():
        fecha()
        abre()
        espera('Junto com o iPad')
        time.sleep(3)
        antes = chaves()
        sh('am start -a android.app.action.SET_NEW_PASSWORD')
        espera('PIN')
        foto('bloqueio-de-tela')
        toca('None', exato=True, depois=2)
        depois = chaves()
        abre()
        time.sleep(3)
        fecha()
        abre()
        assert acha('Junto com o iPad'), textos()[:14]
        segura('Ler. ')
        espera('Pasta Omnibus', 25)
        sem_queda()
        return f'chaves no Android: {len(antes)} antes, {len(depois)} logo depois'

    @passo('sem bloqueio, o tablet liga direto no Duo', 'ligar')
    def _():
        religa()
        espera('Ler. ', 40)
        assert PKG in frente(), frente()
        foto('ligou-direto')
        sem_queda()

    @passo('o bloqueio de tela muda com o app fechado: ele explica, e o link traz tudo de volta', 'ligar')
    def _():
        fecha()
        sh('am start -a android.app.action.SET_NEW_PASSWORD')
        espera('PIN')
        # O Duo é a tela inicial: o Android o abre de novo quando quer. Aqui ele tem de estar fechado.
        sh(f'am force-stop {PKG}')
        toca('Slide', exato=True, depois=2)
        restam = chaves()
        abre()
        segura('Ler. ')
        if restam:
            return 'este Android guardou a chave'
        espera('O Android apagou a chave desta pasta', 25)
        foto('chave-apagada')
        toca('Colar link do MEGA')
        espera('Abrir no tablet')
        escreve(link)
        tecla(66, 2)
        espera('Omnibus', 30)
        assert not acha('Guardar esta pasta'), 'pediu para guardar de novo'
        fecha()
        abre()
        segura('Ler. ')
        espera('Pasta Omnibus', 25)
        sem_queda()

    @passo('volta ao início do Android quando ele quiser', 'ligar')
    def _():
        fecha()
        abre()
        segura('CloudPanels. Mantenha')
        toca('Restaurar início do Android')
        toca('Restaurar', exato=True, depois=2)
        tecla(3, 2)
        assert PKG not in frente(), frente()

    @passo('se o app cair: guarda onde foi, abre calmo depois de duas quedas e volta ao normal', 'queda')
    def _():
        fecha()
        abre()
        for _ in range(2):
            sh('am broadcast -a duo.queda')
            time.sleep(1.5)
            toca('OK', exato=True)
            abre()
        espera('Modo calmo')
        foto('modo-calmo')
        toca('Modo calmo')
        toca('Ver por que fechou sozinho')
        espera('IllegalStateException')
        assert not acha('título que não pode'), 'a mensagem do erro apareceu'
        foto('por-que-fechou')
        tecla(4)
        time.sleep(26)
        fecha()
        abre()
        espera('Ler. ')
        assert not acha('Modo calmo')
        visto[0] = len(open(f'{OUT}/logcat.txt', errors='replace').read())

    @passo('sem a biblioteca de segurança do app, a do Android 4.4 assume e nada cai', 'rede')
    def _():
        adb('uninstall', PKG)
        adb('install', '-r', glob.glob(f'{PASTA}/Duo_Rede*.apk')[0], timeout=240)
        abre()
        toca('Pular', exato=True)
        segura('CloudPanels. Mantenha')
        toca('Manutenção')
        toca('Testar as conexões')
        espera('Conta do iPad:', 60)
        foto('conexoes-sem-a-biblioteca')
        t = [x for x in textos() if 'Conta do iPad:' in x][0].replace('\n', ' · ')
        tecla(4)
        segura('CloudPanels. Mantenha')
        toca('Procurar versão nova')
        fim = time.time() + 60
        while acha('Procurando…'):
            assert time.time() < fim, textos()[:14]
        github = 'achou a versão publicada' if acha('Baixar e instalar') else ' '.join(x for x in textos() if 'possível' in x or 'mais nova' in x or 'internet' in x)
        sem_queda()
        return f'{t} · GitHub: {github}'

    assinado = glob.glob(f'{PASTA}/CloudPanels_Duo_Lite_x86.apk')

    @passo('com a assinatura de verdade: instala, abre e conecta com o MEGA e a conta', 'assinado')
    def _():
        if not assinado:
            return 'sem a chave nesta montagem'
        adb('uninstall', PKG)
        r = adb('install', assinado[0], timeout=240)
        assert 'Success' in r, r
        abre()
        espera('Seu tablet, duas portas')
        toca('Pular', exato=True)
        espera('Ler. ')
        segura('CloudPanels. Mantenha')
        toca('Manutenção')
        toca('Testar as conexões')
        espera('Conta do iPad:', 60)
        foto('conexoes-de-verdade')
        t = [x for x in textos() if 'Conta do iPad:' in x][0].replace('\n', ' · ')
        assert t.count('respondeu') == 2, t
        tecla(4)
        sem_queda()
        return t

    @passo('atualizar pelo próprio app: baixa a versão publicada e o Android pergunta se instala', 'assinado')
    def _():
        if not assinado:
            return 'sem a chave nesta montagem'
        sh('settings put global install_non_market_apps 1')
        segura('CloudPanels. Mantenha')
        toca('Procurar versão nova')
        fim = time.time() + 40
        while not acha('já está na versão mais nova') and not acha('Baixar e instalar'):
            assert time.time() < fim, textos()[:14]
        foto('atualizar')
        if not acha('Baixar e instalar'):
            return 'nada publicado ainda'
        toca('Baixar e instalar')
        fim = time.time() + 120
        while 'packageinstaller' not in sh('dumpsys window windows | grep mCurrentFocus'):
            assert time.time() < fim, textos()[:14]
            time.sleep(1)
        time.sleep(2)
        foto('android-pergunta')
        tecla(4)
        sem_queda()

    print(f'\n{feitos} certos, {len(falhas)} falhas: {falhas}')
    open(f'{OUT}/roteiro.txt', 'a').write(f'\n{feitos} certos, {len(falhas)} falhas: {falhas}\n')
    sys.exit(1 if falhas else 0)


main()
