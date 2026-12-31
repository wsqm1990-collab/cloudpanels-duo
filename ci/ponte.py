#!/usr/bin/env python3
"""A troca como vai ser no tablet: a versão publicada antes desta, com HQs da conta do MEGA, uma delas na página 40, uma página que a IA
já leu, uma coleção e o balão por balão ligado. A nova entra por cima: tudo continua, o que é novo é contado uma vez, nada se liga sozinho,
e os livros que já estavam na conta aparecem na estante deles, sem entrar no MEGA de novo."""
from mao import *
from conta import SENHA, biblioteca, sem_queda
from capas import qual
from leitor import barras, na_folha, segura_em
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
        foi.update(vozes=guardado('vozes'), leitura=leitura()[0])
        assert foi['vozes'], 'a página lida não ficou guardada'
        return f'{len(foi["leitura"])} escolhas guardadas'

    @passo('ponte: a nova por cima: a mesma página, sem perguntar nada de novo, e nada se liga sozinho', 'ponte')
    def _():
        r = adb('install', '-r', nova, timeout=240)
        assert 'Success' in r, r
        assert guardado('vozes') == foi['vozes'] and leitura()[0] == foi['leitura'], 'a troca mexeu no que estava guardado'
        abre()
        espera('Novo: um lugar para os seus livros', 40)
        time.sleep(1.6)
        foto('ponte-novidade')
        toca('Depois', exato=True, depois=1.5)
        espera('Página 40 de 60', 40)
        time.sleep(1)
        foto('ponte-inicio')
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

    @passo('ponte: os livros que já estavam no MEGA aparecem sozinhos, sem entrar de novo, e abrem', 'ponte')
    def _():
        fecha()
        abre()
        espera('Desenhar', 25)
        foto('ponte-inicio-livros')
        toca('Livros', exato=True, depois=2)
        espera('Um lugar só para eles', 20)
        toca('Começar', exato=True, depois=1)
        espera('Dom Casmurro', 150)
        time.sleep(5)
        foto('ponte-livros')
        t = textos()
        assert not any('Saga Omnibus' in x or 'Manual da geladeira' in x for x in t), t
        toca('Dom Casmurro', depois=1)
        livros.lendo(60)
        time.sleep(1)
        assert livros.tinta('ponte-livro') > .02
        tecla(4, 1.5)
        tecla(4, 1.5)
        # As HQs continuam as mesmas, com a lista refeita.
        todas()
        toca_rolando('Saga Omnibus 1', depois=3)
        aberta(40)
        tecla(4, 1.5)
        sem_queda()

    @passo('ponte: quem já usava o Quem é? continua vendo a tradução, agora com o texto original embaixo', 'ponte')
    def _():
        fecha()
        prefere('independent', quem=True)
        mesa(clear=1)
        todas()
        toca_rolando('Balões. ', depois=3)
        barras(False)
        segura_em(*na_folha(.3, .16))
        p, q = espera('O sinal voltou à meia-noite', 20), espera('The signal came back at midnight', 5)
        assert q[1] > p[1], f'o texto original não está embaixo: {p} e {q}'
        time.sleep(1)
        foto('ponte-traduzido')
        l = [x for x in mesa(get=1)['log'] if x.startswith('ia pagina')]
        assert not l, f'leu de novo a página que já tinha: {l}'
        sem_queda()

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
