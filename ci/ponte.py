#!/usr/bin/env python3
"""A troca como vai ser no tablet: a versão publicada antes desta, com HQs da conta do MEGA, uma delas na página 40, uma página que a IA
já leu, uma coleção, e um livro do MEGA no meio, com uma marca, um grifo e a letra maior. A nova entra por cima: tudo continua, nada se liga
sozinho, e o livro abre na mesma página, com a marca, o grifo e a letra que tinha."""
from mao import *
from conta import SENHA, biblioteca, sem_queda
from capas import qual
from leitor import barras
from grifos import segura
import livros

CHAVE = 'sk-ant-ensaio-0000000000000000000000'
DADOS = f'/data/data/{PKG}'


def guardado(pasta):
    """O que há numa pasta do app, com o resumo de cada arquivo."""
    return dict((f.split('/')[-1], h) for h, f in re.findall(r'([0-9a-f]{32})\s+(\S+)', sh(f'for f in {DADOS}/files/{pasta}/*; do md5 $f; done')))


def leitura():
    """As escolhas dele na leitura."""
    x = sh(f'cat {DADOS}/shared_prefs/independent.xml')
    return dict(re.findall(r'<(?:int|boolean|string) name="([^"]+)"(?: value="([^"]*)")?', x)), x


def todas():
    biblioteca()
    toca('Todas as histórias   ', 40)
    time.sleep(1)


def ouve():
    if acha('Toque no lado direito'):
        ponto(300, 960, 1)
    if not acha('Mais', exato=True):
        ponto(300, 640, 1)
    toca('Mais', exato=True)
    toca('Ler esta página em voz alta')
    espera('meia-noite', 40)


def passos(passo):
    velha, nova = glob.glob(f'{PASTA}/Versao_Da_Ponte.apk')[0], glob.glob(f'{PASTA}/Duo_Ensaio*.apk')[0]
    foi = {}

    @passo('ponte: na versão anterior, HQs da conta do MEGA, uma na página 40, uma lida pela IA, e uma coleção', 'ponte')
    def _():
        # Os livros já estão na conta: a versão anterior não os vê.
        livros.conta()
        mesa(conta={'pasta': livros.AQUI, 'codigo': None})
        adb('uninstall', PKG)
        r = adb('install', velha, timeout=240)
        assert 'Success' in r, r
        abre()
        espera('Este é o CLOUDE OS', 40)
        toca('Pular', exato=True)
        espera('Desenhar')
        biblioteca()
        toca('Adicionar quadrinhos', 40)
        toca('Entrar no MEGA', 40, exato=True)
        espera('Mostrar a senha', 40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve(SENHA)
        tecla(66, 1)
        espera('contando as pastas de dentro', 120)
        toca('HQs', 40, exato=True)
        toca('Quadrinhos', 40, exato=True)
        time.sleep(1)
        toca('Usar esta pasta', 40)
        espera('Omnibus', 90)
        todas()
        toca_rolando('Saga Omnibus 1', depois=3)
        ponto(300, 960, 1)
        if not acha('Páginas', exato=True):
            ponto(300, 660, 1)
        toca('Páginas', exato=True, depois=1)
        espera('Navegar pelas páginas')
        escreve('40')
        toca('Ir', exato=True, depois=0)
        aberta(40)
        tecla(4, 1.5)
        biblioteca()
        toca('Assistente', exato=True)
        toca('Digitar a chave', 20)
        espera('Salvar chave')
        escreve(CHAVE)
        toca('Salvar chave', depois=1)
        espera('Experimente perguntar', 30)
        todas()
        toca_rolando('Balões. ', depois=3)
        ouve()
        toca('Fechar', exato=True, depois=1.5)
        todas()
        toca('Selecionar', exato=True)
        toca('Avulsa pequena. ')
        toca('Balões. ')
        toca('Adicionar à coleção')
        toca('Nova coleção')
        escreve('Domingo')
        tecla(66, 1.5)
        fecha()
        prefere('independent', falas=1)
        # A última que ele leu é a da página 40.
        abre()
        toca('Biblioteca', exato=True, depois=1)
        toca('Todas as histórias   ', 40)
        toca_rolando('Saga Omnibus 1', depois=3)
        aberta(40)
        tecla(4, 1.5)
        fecha()
        # Um livro da conta, que a versão anterior já lê: algumas páginas, uma marca, um grifo e a letra maior.
        abre()
        toca('Livros', exato=True, depois=2)
        espera('Um lugar só para eles', 20)
        toca('Começar', exato=True, depois=1)
        espera('Dom Casmurro', 150)
        # Um PDF que ele disse que é livro.
        toca('Adicionar livros', exato=True, depois=1)
        toca('PDFs e textos de outras pastas', depois=1)
        toca('Manual da geladeira', depois=.8)
        toca('Pôr na estante: 1', exato=True, depois=1.5)
        espera('Manual da geladeira', 10)
        toca('Dom Casmurro', depois=1)
        livros.lendo(60)
        for _ in range(6): ponto(560, 700, .8)
        livros.barras()
        toca('Letras e página', exato=True, depois=1)
        toca('Letras maiores', depois=1.5)
        tecla(4, 1)
        livros.barras(False)
        ponto(585, 14, 1)
        foi.update(pagina=livros.contadas())
        livros.barras(False)
        segura(300, 256)  # No alto da página: o capítulo acaba no meio dela.
        espera('Significado', 10, exato=True)
        toca('Grifar de amarelo', exato=True, depois=1.5)
        foto('ponte-livro-antes')
        tecla(4, 1.5)
        fecha()
        foi.update(vozes=guardado('vozes'), leitura=leitura()[0], livros=guardado('livros'))
        assert foi['vozes'], 'a página lida não ficou guardada'
        return f'{len(foi["leitura"])} escolhas guardadas'

    @passo('ponte: a nova por cima: a mesma página, sem perguntar nada de novo, e nada se liga sozinho', 'ponte')
    def _():
        r = adb('install', '-r', nova, timeout=240)
        assert 'Success' in r, r
        assert guardado('vozes') == foi['vozes'] and leitura()[0] == foi['leitura'], 'a troca mexeu no que estava guardado'
        abre()
        espera('Página 40 de 60', 40)
        time.sleep(2.6)
        foto('ponte-inicio')
        assert not acha('Novo: '), 'contou de novo a novidade da versão anterior'
        toca('Ler', exato=True, depois=2.5)
        aberta(40, 30)
        barras()
        toca('Balão a balão', exato=True, depois=1)  # O nome do botão com o balão por balão ligado.
        acha_rolando('Quem é?', exato=True)
        foto('ponte-baloes')
        raiz = tela()
        valor = lambda nome: min((abs(acha(nome, raiz, exato=True)[1] - (int(re.findall(r'\d+', e.get('bounds'))[1]) + int(re.findall(r'\d+', e.get('bounds'))[3])) / 2), e.get('text')) for e in raiz.iter('node') if (e.get('text') or '') in ('Desligado', 'Ao tocar', 'Normal'))[1]
        assert valor('Balão por balão') == 'Ao tocar' and valor('Balões legíveis') == 'Desligado', textos()
        p, x = leitura()
        assert not any(f'name="{k}" value="true"' in x for k in ('quem', 'baloesTraduz', 'vozEscuro', 'vozCenas')), x[:900]
        mesa(clear=1)
        todas()
        toca_rolando('Balões. ', depois=3)
        ouve()
        l = [x for x in mesa(get=1)['log'] if x.startswith('ia')]
        assert not l, f'perguntou de novo o que já sabia: {l}'
        toca('Fechar', exato=True, depois=1.5)
        sem_queda()

    @passo('ponte: o livro abre na mesma página, com a marca, o grifo e a letra que tinha, e o dicionário abre', 'ponte')
    def _():
        fecha()
        abre()
        espera('Desenhar', 25)
        foto('ponte-inicio-livros')
        toca('Livros', exato=True, depois=2)
        espera('Adicionar livros', 20)
        assert not acha('Um lugar só para eles'), 'explicou de novo'
        espera('Dom Casmurro', 60)
        foto('ponte-livros')
        toca('Dom Casmurro', depois=1)
        livros.lendo(60)
        time.sleep(1)
        foto('ponte-livro-depois')
        assert livros.contadas() == foi['pagina'], f'{livros.contadas()} e era {foi["pagina"]}'
        toca('Sumário', exato=True, depois=1)
        toca('Marcas', exato=True, depois=1)
        foto('ponte-marca')
        assert acha('Tirar a marca', exato=True), textos()[:14]
        toca('Grifos', exato=True, depois=1)
        foto('ponte-grifo')
        assert acha('Salvar num arquivo', exato=True), textos()[:14]
        tecla(4, 1)
        livros.barras(False)
        segura(300, 256)
        toca('Significado', exato=True, depois=1.5)
        foto('ponte-palavra')
        espera('Dicionário Aberto', 10)
        tecla(4, 1)
        tecla(4, 1.5)
        # O que ele tinha escolhido continua na estante, também depois de olhar o MEGA outra vez.
        livros.estante()
        toca('Adicionar livros', exato=True, depois=1)
        toca('Do meu MEGA', exato=True, depois=1)
        toca('Procurar novos agora', exato=True, depois=5)
        livros.livro('Manual da geladeira')
        x = [sh(f'cat {DADOS}/shared_prefs/{n}.xml') for n in ('livros', 'livros-escolhidos')]
        assert '"escolhidos"' not in x[0] and '<string>' in x[1], x
        tecla(4, 1.5)
        # As HQs continuam as mesmas.
        todas()
        toca_rolando('Saga Omnibus 1', depois=3)
        aberta(40)
        tecla(4, 1.5)
        sem_queda()
        return f'página {foi["pagina"]}'

    @passo('ponte: a coleção continua, e as HQs em CB7 também', 'ponte')
    def _():
        biblioteca()
        toca('Coleções', exato=True)
        toca('Domingo', 20)
        espera('Avulsa pequena', 20)
        assert acha('2 quadrinhos'), textos()[:20]
        foto('ponte-colecao')
        fim = time.time() + 120 * LENTO
        while True:
            todas()
            try:
                toca_rolando('Nuvem 30', 9, depois=3)
                break
            except AssertionError:
                assert time.time() < fim, 'o CB7 da conta não apareceu'
        fim = time.time() + 60 * LENTO
        while qual(foto('ponte-cb7'), (0, 52, 600, 972)) != 1:
            assert time.time() < fim, 'o CB7 não abriu na página 1'
            time.sleep(2)
        sem_queda()
