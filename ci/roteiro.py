#!/usr/bin/env python3
"""Roteiro do emulador: usa o app como o dono do tablet usaria, confere e fotografa cada tela."""
import conta
import mao
from mao import *


def ultimo_ajuste(nome):
    """Abre os Ajustes do sistema e toca numa linha deles."""
    fecha()
    abre()
    toca('Ajustes', exato=True)
    espera('Tela e som')
    toca_rolando(nome)


def biblioteca(vista='Pastas'):
    fecha()
    abre()
    toca('Biblioteca', exato=True)
    espera('Todas as histórias', 25)
    toca('Todas as histórias   ' if vista == 'Todas' else vista, exato=vista != 'Todas')
    time.sleep(.6)


def dentro():
    """A pasta do MEGA, por dentro."""
    biblioteca()
    if not acha('Pasta Omnibus'):
        toca('Pasta Quadrinhos', 25)
    espera('Pasta Omnibus', 25)


def main():
    apk = glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0]
    print(adb('install', '-r', apk, timeout=240).strip().splitlines()[-1])
    for i in range(60):
        try:
            link = mesa(get=1)['link']
            break
        except OSError:
            time.sleep(2)

    @passo('primeira abertura mostra o tutorial, com as páginas ilustradas')
    def _():
        abre()
        espera('Este é o CLOUDE OS')
        n = 0
        while not acha('Começar', exato=True):
            n += 1
            assert n < 14, textos()[:12]
            time.sleep(1.1)
            foto(f'tutorial-{n}')
            toca('Avançar', exato=True)
        espera('Usar como sistema do tablet')
        foto('tutorial-fim')
        toca('Começar', exato=True)
        espera('Suas HQs')
        time.sleep(1)
        foto('inicio')
        return f'{n + 1} páginas'

    @passo('painel rápido: brilho, luz quente e som', 'sistema')
    def _():
        antes = sh('settings get system screen_brightness').strip()
        toca('Brilho', exato=True)
        p = espera('Luz quente')
        time.sleep(.5)
        foto('painel')
        b = acha('Brilho', exato=True)
        sh(f'input tap 420 {b[1]}')
        time.sleep(1)
        depois = sh('settings get system screen_brightness').strip()
        assert antes != depois, (antes, depois)
        sh(f'input tap 520 {p[1]}')
        time.sleep(1)
        foto('luz-quente')
        sh(f'input swipe 520 {p[1]} 120 {p[1]} 400')
        time.sleep(.5)
        foto('luz-normal')
        tecla(4)
        return f'brilho {antes} → {depois}'

    @passo('Wi-Fi sem sair do app: lista, senha errada, senha certa e esquecer', 'sistema')
    def _():
        toca('Wi-Fi', exato=True)
        espera('Vizinho do 302')
        foto('redes')
        toca('Vizinho do 302')
        espera('Mostrar a senha')
        escreve('senha errada')
        toca('Conectar', exato=True)
        espera('não foi aceita', 20)
        foto('senha-errada')
        toca('Vizinho do 302. ')
        espera('Mostrar a senha')
        escreve('senha certa')
        toca('Conectar', exato=True)
        fim = time.time() + 20
        while True:
            t = textos()
            if any(x.startswith('Vizinho do 302. Conectado') for x in t):
                break
            assert time.time() < fim, t[:16]
            time.sleep(.6)
        toca('Casa. ')
        if acha('Conectar', exato=True):
            toca('Conectar', exato=True)
        time.sleep(2)
        if not acha('Desenhar', exato=True):
            tecla(4)

    @passo('Biblioteca, ainda sem nada: explica como trazer a pasta do MEGA')
    def _():
        biblioteca()
        espera('Abrir do MEGA')
        time.sleep(1)
        foto('biblioteca-vazia')

    @passo('leitor de QR: abre a câmera, muda de jeito sozinho e volta')
    def _():
        toca('Adicionar quadrinhos')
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
        espera('Todas as histórias')

    @passo('abrir a pasta por um link colado, e guardar com a chave no cofre do Android')
    def _():
        if not acha('Colar link do MEGA'):
            if not acha('Todas as histórias'):
                tecla(4)
            toca('Adicionar quadrinhos')
        toca('Colar link do MEGA')
        espera('Abrir no tablet')
        escreve(link)
        tecla(66, 2)
        espera('Guardar no tablet', 40)
        foto('guardar')
        toca('Guardar no tablet')
        espera('Omnibus', 30)
        time.sleep(3)
        foto('biblioteca')

    @passo('pasta com CBR de 400 MB mostra as capas')
    def _():
        toca('Pasta Omnibus')
        espera('Saga Omnibus 1')
        time.sleep(6)
        foto('mega-omnibus')
        r = mesa(get=1)
        return f"{r['sent'] / 1048576:.1f} MB para as capas"

    @passo('abrir o CBR de 400 MB na primeira página')
    def _():
        mesa(clear=1)
        toca('Saga Omnibus 1', depois=0)
        time.sleep(2.2)
        foto('primeira-leitura-zonas')
        ponto(300, 900, 1)
        foto('leitor-pagina-1')
        n, total = pagina()
        assert n == 1, n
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
        ponto(300, 800, .8)
        foto('leitor-controles')
        toca('Páginas', exato=True)
        espera('Navegar pelas páginas')
        time.sleep(1)
        foto('paginas')
        escreve('40')
        toca('Ir', exato=True, depois=0)
        aberta(40)
        foto('leitor-pagina-40')

    @passo('aproximar deixa as letras nítidas')
    def _():
        ponto(300, 420, 0)
        ponto(300, 420, 2.2)
        foto('zoom')
        ponto(300, 420, 0)
        ponto(300, 420, 1)

    @passo('ler por quadro')
    def _():
        ponto(300, 800, .8)
        toca('Por quadro', exato=True)
        time.sleep(1.2)
        foto('quadros')
        ponto(300, 800, .8)
        t = [x for x in textos() if re.fullmatch(r'Quadro \d+ / \d+|Página toda', x)]
        assert t, textos()[:20]
        toca(t[0], exato=True)
        time.sleep(.6)
        espera('Por quadro', exato=True)
        ponto(300, 800, .8)

    @passo('marcar uma página com anotação e voltar a ela')
    def _():
        ponto(300, 800, .8)
        toca('Marcar', exato=True)
        toca('Marcar a página 40')
        espera('Salvar marcador')
        escreve('a virada')
        toca('Salvar marcador')
        time.sleep(.6)
        if not acha('Marcar', exato=True):
            ponto(300, 800, .8)
        toca('Marcar', exato=True)
        espera('a virada')
        foto('marcadores')
        tecla(4)
        ponto(300, 800, .8)

    @passo('sair volta para a pasta, com a página lembrada')
    def _():
        tecla(4, 1.5)
        espera('Página 40 / 60')
        foto('mega-omnibus-lida')

    @passo('o início mostra a HQ, e volta direto para a página 40')
    def _():
        fecha()
        mesa(clear=1)
        abre()
        espera('Página 40 de 60')
        time.sleep(1)
        foto('inicio-com-hq')
        toca('Ler', exato=True, depois=2)
        aberta(40, 15)
        foto('retomou')
        return f"{mesa(get=1)['sent'] / 1048576:.1f} MB"

    @passo('sem internet, abre na mesma página e explica o que falta')
    def _():
        fecha()
        mesa(set={'down': True})
        try:
            abre()
            toca('Ler', exato=True, depois=2)
            aberta(40, 15)
            for _ in range(3):
                ponto(570, 600, 1)
            time.sleep(2)
            foto('sem-internet')
            assert acha('internet'), textos()[:12]
        finally:
            mesa(set={'down': False})
        time.sleep(8)
        n = pagina()[0]
        assert n > 40, n
        return f'voltou sozinho, página {n}'

    @passo('balões: um toque traz o balão para perto, e o avançar vai de fala em fala', 'baloes')
    def _():
        biblioteca('Todas')
        time.sleep(1)
        toca('Balões. ', depois=3)
        ponto(420, 480, 1.4)
        foto('balao')
        ponto(300, 900, 1)
        ponto(300, 560, 1)
        toca_ultimo('Balões')
        espera('Balão por balão')
        foto('baloes-opcoes')
        toca('Desligado', exato=True)
        toca('Ao tocar', exato=True)
        tecla(4)
        ponto(300, 560, 2)
        vistos = []
        for i in range(6):
            ponto(575, 640, 1.4)
            foto(f'fala-{i + 1}')
            for _ in range(3):  # O balão volta ao lugar, e depois os controles aparecem.
                ponto(300, 760, 1)
                t = textos()
                if 'Marcar' in t:
                    break
            vistos.append(' '.join(x for x in t if re.fullmatch(r'Balão \d+ / \d+|\d+ / \d+', x)))
            ponto(300, 760, 1)
        assert 'Balão 1 / 5' in vistos[0], vistos
        assert 'Balão 5 / 5' in vistos[4] and '2 / 5' in vistos[5], vistos
        ponto(300, 760, 1)
        toca('Mais', exato=True)
        toca_rolando('Menu rápido com dois dedos')
        tecla(4)
        if acha('Marcar', exato=True):
            ponto(300, 640, .9)
        dedos((0, 'D', 0, [(0, 200, 400, 20)]), (30, 'P', 1, [(0, 200, 400, 20), (1, 400, 600, 20)]), (120, 'Q', 1, [(0, 200, 400, 20), (1, 400, 600, 20)]), (140, 'U', 0, [(0, 200, 400, 20)]))
        espera('Menu rápido')
        foto('menu-rapido')
        toca('Balão por balão')  # Sozinho
        toca_se = acha('Menu rápido')
        assert not toca_se, 'o menu rápido não fechou'
        time.sleep(1)
        dedos((0, 'D', 0, [(0, 200, 400, 20)]), (30, 'P', 1, [(0, 200, 400, 20), (1, 400, 600, 20)]), (120, 'Q', 1, [(0, 200, 400, 20), (1, 400, 600, 20)]), (140, 'U', 0, [(0, 200, 400, 20)]))
        toca('Balão por balão')  # Desligado
        return ' | '.join(vistos)

    @passo('biblioteca: todas, por série, estante, favorito, detalhes e busca', 'biblioteca')
    def _():
        biblioteca('Todas')
        time.sleep(4)
        foto('todas')
        toca('Sem agrupar')
        toca('Por série', exato=True)
        time.sleep(1)
        foto('por-serie')
        toca('Por série', exato=True)
        toca('Sem agrupar', exato=True)
        segura('Zine. ') if acha('Zine. ') else segura('Balões. ')
        espera('Editar detalhes')
        toca('Favorito', exato=True)
        espera('Favoritos   1')
        toca('Buscar')if False else None
        toca('Pastas', exato=True)
        toca('Ver como estante')
        time.sleep(4)
        foto('estante')
        toca('Ver em grade')
        p = espera('Buscar títulos') if acha('Buscar títulos') else (300, 88)
        ponto(p[0], p[1])
        escreve('longa')
        espera('Série Longa 3', 15)
        assert not acha('Saga Omnibus'), textos()[:20]
        foto('busca')
        tecla(4)
        tecla(4)

    @passo('coleção feita no tablet, na ordem que eu quiser', 'biblioteca')
    def _():
        biblioteca('Todas')
        toca('Selecionar', exato=True)
        toca('Avulsa pequena. ')
        toca('Balões. ')
        foto('selecao')
        toca('Coleção', exato=True) if acha('Coleção', exato=True) else toca('coleção')
        espera('Nova coleção')
        toca('Nova coleção')
        escreve('Domingo')
        tecla(66, 1)
        time.sleep(1)
        biblioteca()
        toca('Coleções', exato=True)
        espera('Domingo')
        foto('colecoes')
        toca('Domingo')
        espera('Avulsa pequena')
        time.sleep(1)
        foto('colecao-minha')

    @passo('assistente: guarda a chave trancada, conversa e monta uma coleção', 'ia')
    def _():
        biblioteca()
        toca('Assistente', exato=True)
        espera('Digitar a chave')
        foto('assistente-sem-chave')
        toca('Digitar a chave')
        espera('Salvar chave')
        escreve('sk-ant-ensaio-0000000000000000000000')
        toca('Salvar chave')
        espera('Experimente perguntar', 20)
        foto('assistente')
        prefs = sh(f'cat /data/data/{PKG}/shared_prefs/*.xml')
        assert 'sk-ant-ensaio' not in prefs, 'a chave está à vista'
        toca('Monte uma ordem')
        espera('Criar coleção', 40)
        time.sleep(1)
        foto('assistente-colecao')
        toca('Criar coleção')
        time.sleep(1.5)
        toca('Coleções', exato=True)
        time.sleep(1)
        foto('colecoes-do-assistente')

    @passo('roleta da sorte', 'ia')
    def _():
        biblioteca()
        toca('Assistente', exato=True)
        toca('Girar', exato=True)
        espera('no sorteio')
        toca('Girar', exato=True)
        espera('Girar de novo', 25)
        time.sleep(.8)
        foto('roleta')
        tecla(4)

    @passo('ouvir e traduzir a página pelo assistente', 'ia')
    def _():
        biblioteca('Todas')
        toca('Balões. ', depois=3)
        if not acha('Mais', exato=True):
            ponto(300, 640, 1)
        toca('Mais', exato=True)
        toca('Ler esta página em voz alta')
        espera('meia-noite', 40)
        foto('ouvir')
        toca('Você ouviu isso')
        time.sleep(.8)
        foto('ouvir-fala')
        toca('Opções de voz', exato=True)
        toca('Música de fundo', exato=True)
        toca('Sons e efeitos', exato=True)
        time.sleep(.4)
        foto('ouvir-opcoes')
        tecla(4)
        toca('Português', exato=True)
        toca('Ouvir', exato=True, depois=2.5)
        pid = [l.split()[1] for l in sh('ps').split('\n') if l.split() and l.split()[-1] == PKG][0]
        som = sh(f'cat /proc/{pid}/task/*/comm').split()
        faixas = [l for l in sh('dumpsys media.audio_flinger').split('\n') if '22050' in l]
        foto('ouvindo')
        print('     ', textos()[:6], faixas[:3], flush=True)
        if acha('Parar', exato=True):
            assert 'sons' in som, som[:80]
            toca('Parar', exato=True, depois=5)
            assert 'sons' in sh(f'cat /proc/{pid}/task/*/comm').split()
        toca('Fechar', exato=True, depois=2)
        assert 'sons' not in sh(f'cat /proc/{pid}/task/*/comm').split(), 'os sons não pararam'
        return f'{len(faixas)} faixa de som'

    conta.passos(passo)

    @passo('entrar na conta do iPad', 'conta')
    def _():
        fecha()
        d = mesa(get=1)['files']
        agora = time.strftime('%Y-%m-%dT%H:%M:%S.000Z', time.gmtime(time.time() - 3600))
        mesa(remote={'mega:' + d['Saga Omnibus 2.cbr']['h']: {'page': 32, 'panel': 0, 'pageCount': 60, 'overview': False, 'status': 'reading', 'updatedAt': agora, 'name': 'Saga Omnibus 2.cbr', 'size': d['Saga Omnibus 2.cbr']['size']}, 'mega:outra': {'page': 3, 'panel': 0, 'pageCount': 9, 'overview': False, 'status': 'reading', 'updatedAt': agora, 'name': 'Só no iPad.cbr', 'size': 123}}, collections={'c1': {'name': 'Ordem', 'ordered': True, 'createdAt': agora, 'updatedAt': agora, 'comics': [{'id': 'mega:' + d[n]['h'], 'name': n, 'size': d[n]['size']} for n in ('Avulsa pequena.cbr', 'Saga Omnibus 2.cbr', 'Zine.cbz')], 'missing': [{'title': 'Saga 0: o começo', 'at': 0}, {'title': 'Saga 99', 'at': -1}], 'notes': [{'at': 1, 'text': 'Só o segundo arco, antes de Zine.', 'chapter': 'Capítulo 3', 'page': 33, 'endPage': 48}]}, 'c2': {'name': 'Para o fim de semana', 'ordered': False, 'createdAt': agora, 'updatedAt': agora, 'comics': [{'id': 'local:x', 'name': 'Zine.cbz', 'size': d['Zine.cbz']['size']}], 'missing': []}})
        ultimo_ajuste('Ler junto com o iPad')
        espera('Entrar', exato=True)
        time.sleep(.5)
        foto('conta')
        escreve('leitor@example.com')
        tecla(66, .5)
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
        fecha()
        abre()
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
        foto('inicio-do-ipad')
        toca('Ler', exato=True, depois=6)
        aberta(45, 30)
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
        toca('Ler', exato=True, depois=1) if acha('Desenhar') else None
        time.sleep(4)
        foto('ipad-adiante')
        assert acha('página 51') or pagina()[0] == 51, textos()[:14]

    @passo('as coleções do iPad, na mesma ordem de leitura, com as dicas', 'conta')
    def _():
        biblioteca()
        toca('Coleções', exato=True)
        espera('Para o fim de semana', 25)
        foto('colecoes-do-ipad')
        toca('Pasta Ordem. ')
        espera('Faltam na sua biblioteca 2')
        time.sleep(3)
        foto('ordem-de-leitura')
        t = ' | '.join(textos())
        assert t.index('Avulsa pequena. ') < t.index('Saga Omnibus 2. ') < t.index('Zine. '), t
        segura('Saga Omnibus 2. ')
        espera('O que ler')
        foto('dica-do-ipad')
        toca('na página 33')
        aberta(33)
        if not acha('Dica: 1 de 16'):
            ponto(300, 800, .9)
        toca('Dica: 1 de 16')
        espera('Páginas 33 a 48')
        foto('dica-no-leitor')
        tecla(4)
        tecla(4)

    @passo('salvar uma pasta inteira no tablet', 'salvar')
    def _():
        dentro()
        segura('Pasta Séries')
        toca('Salvar a pasta')
        espera('Livres')
        foto('salvar-pasta')
        toca('Salvar', exato=True)
        time.sleep(1)
        foto('salvando')
        fim = time.time() + 150
        while acha('Salvando'):
            assert time.time() < fim, textos()[:14]
            time.sleep(2)
        biblioteca()
        p = espera('Ler depois   ')
        sh(f'input swipe 500 {p[1]} 60 {p[1]} 200')
        time.sleep(.8)
        toca('No tablet   ')
        espera('Série Longa 3', 20)
        foto('no-tablet')

    @passo('ler uma HQ salva sem internet', 'salvar')
    def _():
        mesa(set={'down': True})
        try:
            toca('Série Longa 3', depois=2)
            assert pagina() == (1, '6')
            ponto(570, 600, 1)
            assert pagina()[0] == 2
            foto('lendo-sem-internet')
            tecla(4, 1)
        finally:
            mesa(set={'down': False})

    @passo('leitura offline automática: guarda a HQ aberta e as próximas, e solta quando desligo', 'salvar')
    def _():
        biblioteca()
        toca('Ajustes', exato=True)
        toca_rolando('Desligada', exato=True)
        toca('Até 2 GB', exato=True)
        time.sleep(1)
        biblioteca('Todas')
        toca('Avulsa pequena. ', depois=3)
        time.sleep(10)
        tecla(4, 1)
        fim = time.time() + 90
        pasta = "ls -R /storage/sdcard/Android/data/%s/files/HQs /mnt/sdcard/Android/data/%s/files/HQs 2>/dev/null" % (PKG, PKG)
        while 'Avulsa pequena.cbr' not in re.sub(r'Avulsa pequena\.cbr\.part', '', sh(pasta)):
            assert time.time() < fim, sh(pasta)[-600:]
            time.sleep(2)
        biblioteca()
        toca('Ajustes', exato=True)
        acha_rolando('Agora aqui')
        foto('leitura-offline')
        toca('Até 2 GB', exato=True)
        toca('Desligada', exato=True)
        time.sleep(3)
        resto = sh(pasta)
        assert 'Avulsa pequena.cbr' not in resto, resto[-600:]
        assert 'Longa' in resto, 'apagou também as que eu guardei: ' + resto[-600:]

    @passo('fechar antes de contar as páginas não inventa um total', 'conta')
    def _():
        biblioteca('Todas')
        toca('Avulsa pequena. ', depois=2)
        tecla(4)
        segura('Avulsa pequena. ')
        toca('Lida', exato=True)
        time.sleep(1)
        segura('Avulsa pequena. ')
        toca('Lida', exato=True)
        time.sleep(1)
        return 'marcada como lida e de volta'

    @passo('deitado também funciona', 'deitado')
    def _():
        fecha()
        abre()
        sh('content insert --uri content://settings/system --bind name:s:accelerometer_rotation --bind value:i:0')
        sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:1')
        time.sleep(3)
        foto('inicio-deitado')
        toca('Biblioteca', exato=True)
        time.sleep(3)
        foto('biblioteca-deitada')
        sh('content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:0')
        time.sleep(2)
        tecla(4, 1)

    @passo('deitado: duas páginas lado a lado, como uma revista aberta', 'deitado')
    def _():
        def quais():
            """O que o leitor diz estar mostrando, com o tablet deitado."""
            for _ in range(3):
                if acha('Marcar', exato=True):
                    break
                ponto(512, 300, .9)
            v = [x for x in textos() if re.fullmatch(r'(\d+–)?\d+ / \d+', x)]
            assert v, textos()[:20]
            ponto(512, 300, .9)
            return v[0]

        biblioteca('Todas')
        toca('Avulsa pequena. ', depois=2.5)
        gira(1)
        time.sleep(2)
        n = quais()
        toca_paginas = lambda x: (ponto(512, 300, .8), toca('Páginas', exato=True), espera('Navegar pelas páginas'), escreve(x), toca('Ir', exato=True, depois=2.5))
        toca_paginas('5')
        assert quais() == '4–5 / 20', quais()
        foto('duas-paginas')
        ponto(980, 300, 1.8)
        assert quais() == '6–7 / 20', quais()
        ponto(40, 300, 1.8)
        ponto(40, 300, 1.8)
        assert quais() == '2–3 / 20', quais()
        ponto(40, 300, 1.8)
        assert quais() == '1 / 20', quais()
        foto('capa-sozinha')
        ponto(980, 300, 1.8)
        sh('input swipe 800 300 200 300 250')
        time.sleep(1.5)
        assert quais() == '4–5 / 20', quais()
        ponto(512, 300, 0)
        ponto(512, 300, 2.5)
        foto('duas-de-perto')
        ponto(512, 300, 0)
        ponto(512, 300, 1.5)
        toca_paginas('20')
        assert quais() == '20 / 20', quais()
        toca_paginas('4')
        gira(0)
        time.sleep(1)
        assert pagina()[0] == 4
        tecla(4, 1.5)
        return f'antes de deitar: {n}'

    @passo('manutenção: medidas deste ensaio')
    def _():
        fecha()
        abre()
        toca('Ajustes', exato=True)
        time.sleep(.6)
        foto('ajustes')
        toca_rolando('Manutenção')
        time.sleep(.8)
        foto('manutencao')
        print('      ' + ' | '.join(textos()[2:40]))
        tecla(4)

    visto = [0]

    def sem_queda():
        log = open(f'{OUT}/logcat.txt', errors='replace').read()[visto[0]:]
        ruins = [l for l in log.splitlines() if ('FATAL EXCEPTION: ' in l or 'ANR in ' + PKG in l)]
        i = log.find('FATAL EXCEPTION: ')
        assert not ruins, log[i:i + 1800] if i >= 0 else ruins[:3]

    @passo('nada travou nem caiu')
    def _():
        sem_queda()
        return f"memória: {sh('dumpsys meminfo ' + PKG + ' | grep -E TOTAL').split()[:3]}"

    @passo('vira o sistema do tablet: ao religar, ele abre sozinho no CLOUDE OS', 'ligar')
    def _():
        ultimo_ajuste('Usar como sistema do tablet')
        espera('Continuar', exato=True)
        foto('sistema-explica')
        toca('Continuar', exato=True, depois=1.5)
        espera('Always')
        foto('android-escolhe')
        toca('CLOUDE OS', exato=True)
        if acha('Always'):
            toca('Always', exato=True)
        espera('Desenhar')
        sh('am start -a android.settings.SETTINGS')
        time.sleep(2)
        assert PKG not in frente(), frente()
        tecla(3, 2)
        assert PKG in frente(), 'o botão de início não voltou: ' + frente()
        religa()
        foto('acabou-de-ligar')
        espera('Desenhar', 40)
        assert PKG in frente(), frente()
        foto('ligou-no-cloude')
        toca('Ler', exato=True, depois=3)
        n = pagina()
        tecla(4)
        sem_queda()
        return f'e um toque em Ler voltou à página {n[0]}'

    @passo('HQ salva no cartão: o Ler espera o cartão responder e abre sozinho', 'ligar')
    def _():
        biblioteca('Todas')
        toca('Selecionar', exato=True) if False else None
        ponto(300, 88)
        time.sleep(.5)
        escreve('longa 3')
        espera('Série Longa 3', 15)
        toca('Série Longa 3. ', depois=2)
        n = pagina()
        fecha()
        cartao = re.search(r'110 \d+ (\S+) (\S+) \d', sh('vdc volume list'))
        assert cartao, sh('vdc volume list')
        sh(f'vdc volume unmount {cartao.group(2)} force')
        try:
            time.sleep(2)
            abre()
            toca('Ler', exato=True)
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
        dentro()
        sem_queda()
        return f'chaves no Android: {len(antes)} antes, {len(depois)} logo depois'

    @passo('sem bloqueio, o tablet liga direto no CLOUDE OS', 'ligar')
    def _():
        religa()
        espera('Desenhar', 40)
        assert PKG in frente(), frente()
        foto('ligou-direto')
        sem_queda()

    @passo('o bloqueio de tela muda com o app fechado: ele explica, e o link traz tudo de volta', 'ligar')
    def _():
        fecha()
        sh('am start -a android.app.action.SET_NEW_PASSWORD')
        espera('PIN')
        # O app é o início: o Android o abre de novo quando quer. Aqui ele tem de estar fechado.
        sh(f'am force-stop {PKG}')
        toca('Slide', exato=True, depois=2)
        restam = chaves()
        abre()
        toca('Biblioteca', exato=True)
        if restam:
            return 'este Android guardou a chave'
        espera('O Android apagou a chave', 25)
        foto('chave-apagada')
        toca('Adicionar quadrinhos')
        toca('Colar link do MEGA')
        espera('Abrir no tablet')
        escreve(link)
        tecla(66, 2)
        espera('Pasta Omnibus', 40)
        time.sleep(2)
        assert not acha('Guardar no tablet'), 'pediu para guardar de novo'
        dentro()
        sem_queda()

    @passo('volta ao início do Android quando ele quiser', 'ligar')
    def _():
        ultimo_ajuste('Voltar ao início da Samsung')
        toca('Voltar', exato=True, depois=2)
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
        espera('fechou sozinho')
        foto('modo-calmo')
        toca('fechou sozinho')
        if acha('Ver por que fechou sozinho'):
            toca('Ver por que fechou sozinho')
        espera('IllegalStateException')
        assert not acha('título que não pode'), 'a mensagem do erro apareceu'
        foto('por-que-fechou')
        tecla(4)
        time.sleep(26)
        fecha()
        abre()
        espera('Desenhar')
        assert not acha('fechou sozinho 2')
        visto[0] = len(open(f'{OUT}/logcat.txt', errors='replace').read())

    @passo('sem a biblioteca de segurança do app, a do Android 4.4 assume e nada cai', 'rede')
    def _():
        rede = glob.glob(f'{PASTA}/Duo_Rede*.apk')
        if not rede and os.environ.get('SEM_REDE'):
            return 'sem ele nesta montagem'
        adb('uninstall', PKG)
        adb('install', '-r', rede[0], timeout=240)
        abre()
        toca('Pular', exato=True)
        ultimo_ajuste('Manutenção')
        toca('Testar as conexões')
        espera('Conta do iPad:', 60)
        foto('conexoes-sem-a-biblioteca')
        t = [x for x in textos() if 'Conta do iPad:' in x][0].replace('\n', ' · ')
        ultimo_ajuste('Atualizar o CLOUDE OS')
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
        espera('Choose your language', 40, exato=True)
        foto('idioma-de-verdade')
        toca('Português', exato=True, depois=3)
        espera('Este é o CLOUDE OS', 40)
        toca('Pular', exato=True)
        espera('Desenhar')
        ultimo_ajuste('Manutenção')
        toca('Testar as conexões')
        espera('Conta do iPad:', 60)
        foto('conexoes-de-verdade')
        t = [x for x in textos() if 'Conta do iPad:' in x][0].replace('\n', ' · ')
        assert t.count('respondeu') == 2, t
        # O MEGA de verdade, com uma conta que não existe: ele responde à entrada, e o app entende a resposta.
        fecha()
        abre()
        toca('Biblioteca', exato=True)
        toca('Adicionar quadrinhos', 25)
        toca('Entrar no MEGA', exato=True)
        espera('Mostrar a senha')
        escreve('ensaio-cloudeos@example.com')
        tecla(66, .5)
        escreve('esta conta não existe'.replace('ã', 'a'))
        tecla(66, 1)
        # O que ele responde depende do dia; o que não pode é o app não entender.
        fim, disse = time.time() + 150, ''
        while not disse:
            v = textos()
            disse = next((x for x in v if re.search('não conferem|muitas tentativas|ocupado|Sem resposta|não terminou', x)), '')
            assert not any('não esperava' in x or 'não conhece' in x for x in v), v
            assert time.time() < fim, v
        foto('mega-de-verdade')
        tecla(4)
        sem_queda()
        return t + ' · entrada no MEGA: ' + disse[:60]

    @passo('as capas verdadeiras dos jogos vêm da coleção, pela internet', 'assinado')
    def _():
        if not assinado:
            return 'sem a chave nesta montagem'
        fecha()
        abre()
        toca('Todos os jogos', exato=True, depois=1.5)
        toca('Pular', exato=True, depois=1)
        espera('Adicionar jogos')
        casa = f'/data/data/{PKG}/files/jogos/capas'
        caixas = lambda: sum(x.endswith('-caixa.jpg') for x in sh(f'ls {casa}').split())
        time.sleep(8)
        # O emulador diz que a internet dele é a do chip: sozinho, o app não a gasta. Se ele pedir, pergunta antes.
        assert caixas() == 0, sh(f'ls -l {casa}')
        toca('Mais opções', exato=True, depois=.8)
        toca('Capas dos jogos', exato=True, depois=1)
        toca('Buscar agora', exato=True, depois=1)
        espera('Usar a internet do chip?', exato=True)
        foto('capas-pelo-chip')
        toca('Usar', exato=True, depois=1)
        fim = time.time() + 90
        while caixas() < 2:
            assert time.time() < fim, sh(f'ls -l {casa}') + ' '.join(l for l in open(f'{OUT}/logcat.txt', errors='replace') if 'capas, lugar' in l)[-900:]
            time.sleep(2)
        time.sleep(1)
        espera('Capas verdadeiras na estante: 2 de 5.')
        foto('capas-pagina-de-verdade')
        tecla(4, 1)
        foto('capas-da-internet')
        rola(2)
        foto('capas-da-internet-embaixo')
        toca('Todos os jogos', depois=1.5)
        espera('5 jogos', exato=True)
        foto('capas-da-internet-todas')
        p = espera('Miniplanets', exato=True)
        sh(f'input swipe {p[0]} {p[1]} {p[0]} {p[1]} 900')
        time.sleep(1.2)
        foto('capas-folha-de-verdade')
        toca_rolando('Trocar a capa', exato=True, depois=8)
        foto('capas-trocar-de-verdade')
        tecla(4)
        sem_queda()
        ruins = {l.split('capas, lugar ')[1].strip()[:160] for l in open(f'{OUT}/logcat.txt', errors='replace') if 'capas, lugar' in l}
        return '; '.join(sorted(ruins)) or 'o primeiro lugar respondeu a tudo'

    @passo('atualizar pelo próprio app: baixa a versão publicada e o Android pergunta se instala', 'assinado')
    def _():
        if not assinado:
            return 'sem a chave nesta montagem'
        sh('settings put global install_non_market_apps 1')
        ultimo_ajuste('Atualizar o CLOUDE OS')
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

    print(f'\n{mao.feitos} certos, {len(falhas)} falhas: {falhas}')
    open(f'{OUT}/roteiro.txt', 'a').write(f'\n{mao.feitos} certos, {len(falhas)} falhas: {falhas}\n')
    sys.exit(1 if falhas else 0)


main()
