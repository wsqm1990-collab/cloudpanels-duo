"""A conta do MEGA: entrar com e-mail e senha, escolher a pasta, ler, acompanhar o que muda lá, e sair."""
from mao import *

SENHA = 'senha-do-mega'
visto = [0]


def anotado():
    return open(f'{OUT}/logcat.txt', errors='replace').read()


def sem_queda():
    log = anotado()[visto[0]:]
    i = log.find('FATAL EXCEPTION')
    assert i < 0, log[i:i + 1500]


def mostra():
    """A folha da senha não deixa tirar foto: na versão de ensaio, uma ordem de fora libera."""
    sh('am broadcast -a duo.mostra')
    time.sleep(.9)


def apaga(n):
    for _ in range(n):
        tecla(67, .04)


def biblioteca():
    fecha()
    abre()
    toca('Biblioteca', exato=True)
    espera('Adicionar quadrinhos', 25)
    time.sleep(1.5)


def quantas():
    t = [x for x in textos() if x.startswith('Todas as histórias   ')]
    return int(re.sub(r'\D', '', t[0].split('   ')[-1]) or 0) if t else 0


def passos(passo):
    visto[0] = len(anotado())

    @passo('do tutorial, a página do MEGA leva direto à entrada', 'mega')
    def _():
        fecha()
        sh(f'am start -W -n {PKG}/os.cloudpanels.cloude.Desk --es destino tutorial')
        espera('Este é o CLOUDE OS')
        for _ in range(2):
            toca('Avançar', exato=True, depois=1)
        espera('Suas HQs vêm do MEGA')
        for _ in range(5):
            time.sleep(1)
            foto('tutorial-mega')
        toca('Entrar no MEGA agora')
        espera('Mostrar a senha', 30)
        tecla(4)
        tecla(4)
        espera('Suas HQs vêm do MEGA', 10)
        toca('Voltar', exato=True)
        toca('Voltar', exato=True)
        toca('Pular', exato=True)
        espera('Desenhar', exato=True)
        sem_queda()

    @passo('entrar no MEGA: senha errada, duas etapas, e as pastas da conta', 'mega')
    def _():
        biblioteca()
        toca('Adicionar quadrinhos')
        espera('Entrar no MEGA', exato=True)
        foto('adicionar')
        toca('Entrar no MEGA', exato=True)
        espera('Mostrar a senha')
        mostra()
        foto('mega-entrar')
        # Um e-mail comprido: do fim dele, a tecla Enter tem de descer para a senha, e não para o olho.
        escreve('um-leitor-de-nome-comprido@example.com')
        tecla(66, .5)
        escreve('errada')
        tecla(66, 1)
        espera('não conferem', 25)
        apaga(8)
        toca('um-leitor-de-nome-comprido@example.com')
        tecla(123, .2)
        apaga(40)
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve('errada')
        tecla(66, 1)
        espera('não conferem', 25)
        foto('mega-senha-errada')
        apaga(8)
        toca('Mostrar a senha')
        escreve(SENHA)
        assert acha(SENHA), textos()[:14]
        toca('Esconder a senha')
        # O MEGA de verdade pede uma conta demorada a quem entra; a resposta sai por sorte, antes ou depois.
        antes = mesa(get=1)['solved']
        mesa(set={'challenge': True, 'ease': 192})
        tecla(66, .5)
        fim, viu = time.time() + 170, False
        while not acha('duas etapas. Digite'):
            if not viu and acha('respondendo sozinho'):
                viu = True
                mostra()
                foto('mega-verificacao')
            assert time.time() < fim, textos()[:14]
        assert mesa(get=1)['solved'] == antes + 1
        mostra()
        foto('mega-duas-etapas')
        escreve('000000')
        tecla(66, 1)
        espera('O código não confere', 25)
        escreve('123456')
        tecla(66, 1)
        espera('Escolha a pasta das HQs', 25)
        espera('contando as pastas de dentro', 25)
        t = textos()
        assert 'HQs' in t and 'Fotos' in t and 'Sem HQs' in t and not any('Jogada fora' in x for x in t), t
        foto('mega-pastas')
        return ' · '.join(x for x in t if 'HQs aqui' in x)

    @passo('escolher uma pasta de dentro da conta: ela fica guardada, e a HQ abre', 'mega')
    def _():
        toca('HQs', exato=True)
        espera('Quadrinhos', exato=True)
        time.sleep(.5)
        foto('mega-dentro')
        toca('Só na conta', exato=True)
        espera('3 HQs aqui')
        foto('mega-usar')
        toca('Usar esta pasta')
        espera('Especial 1', 40)
        assert not acha('Guardar esta pasta?')
        time.sleep(4)
        foto('mega-na-biblioteca')
        assert acha('Pasta Lidas'), textos()[:20]
        toca('Especial 1. ')
        time.sleep(3)
        ponto(300, 900, 1.5)
        foto('mega-lendo')
        n, total = pagina()
        assert (n, total) == (1, '6'), (n, total)
        tecla(4)
        # A senha não está em arquivo nenhum do app, nem no que o Android anota.
        achou = sh(f'grep -rl {SENHA} /data/data/{PKG} 2>&1; echo fim').split()
        assert achou == ['fim'], achou
        log = adb('logcat', '-d', timeout=60)
        assert SENHA not in log and 'leitor@example.com' not in log, 'a senha ou o e-mail apareceu nas anotações do Android'

    @passo('a pasta que já veio por um link, agora pela conta: nenhuma HQ aparece duas vezes', 'mega')
    def _():
        biblioteca()
        antes = quantas()
        tinha = bool(acha('Pasta Quadrinhos'))
        toca('Adicionar quadrinhos')
        toca('Escolher uma pasta do meu MEGA')
        espera('contando as pastas de dentro', 25)
        toca('HQs', exato=True)
        toca('Quadrinhos', exato=True)
        espera('Usar esta pasta', 25)
        time.sleep(.5)
        toca('Usar esta pasta')
        espera('Pasta Omnibus', 40)
        time.sleep(2)
        biblioteca()
        depois = quantas()
        foto('mega-duas-pastas')
        assert depois == antes if tinha else depois > antes, (tinha, antes, depois)
        return f'{antes} HQs antes, {depois} depois'

    @passo('o que muda no MEGA aparece quando a biblioteca abre', 'mega')
    def _():
        mesa(conta={'nova': 'Especial 3.cbz', 'em': '/HQs/Só na conta', 'mover': 'Especial 1.cbz', 'para': '/HQs/Só na conta/Lidas'})
        mesa(conta={'renomear': 'Especial 2.cbz', 'como': 'Especial Dois.cbz'})
        mesa(clear=1)
        biblioteca()
        toca('Pasta Só na conta')
        espera('Especial 3', 25)
        time.sleep(1)
        t = textos()
        foto('mega-mudou')
        assert any(x.startswith('Especial Dois') for x in t) and not any(x.startswith('Especial 1') for x in t), t
        toca('Pasta Lidas')
        espera('Especial 1')
        r = mesa(get=1)['log']
        assert not [x for x in r if '/cs' in x and '&n=' in x and 'sid=' in x], r
        return f"{len([x for x in r if '/cs' in x or '/sc' in x])} pedidos ao MEGA"

    @passo('sem internet, as HQs da conta continuam na lista', 'mega')
    def _():
        mesa(set={'down': True})
        biblioteca()
        toca('Pasta Só na conta')
        espera('Especial 3', 25)
        time.sleep(3)
        foto('mega-sem-internet')
        mesa(set={'down': False})

    @passo('o MEGA encerra a entrada: o app pede para entrar de novo, e tudo volta', 'mega')
    def _():
        mesa(conta={'encerrar': 1})
        biblioteca()
        espera('Toque aqui', 30)
        foto('mega-encerrou')
        toca('Toque aqui')
        espera('Entrar de novo no MEGA')
        assert acha('leitor@example.com')
        escreve(SENHA)
        toca('Uso verificação em duas etapas')
        toca('Código de 6 números')
        escreve('123456')
        tecla(66, 1)
        fim = time.time() + 40
        while acha('Entrar de novo no MEGA') or acha('Toque aqui') or acha('Atualizando'):
            assert time.time() < fim, textos()[:16]
            time.sleep(.6)
        toca('Pasta Só na conta')
        espera('Especial 3')
        sem_queda()

    @passo('sair da conta: as pastas dela saem, e nada fica no tablet', 'mega')
    def _():
        fecha()
        abre()
        toca('Ajustes', exato=True)
        toca_rolando('Pastas do MEGA')
        toca('Conta do MEGA', 30)
        espera('Sair da conta neste tablet')
        foto('mega-conta')
        toca('Sair da conta neste tablet')
        espera('Sair da conta do MEGA?')
        toca('Sair', exato=True)
        time.sleep(4)
        assert not acha('Pasta Só na conta'), textos()[:20]
        arquivos = sh(f'ls /data/data/{PKG}/files').split()
        assert not [x for x in arquivos if x.startswith('conta-')], arquivos
        assert mesa(get=1)['sessoes'] == 0
        biblioteca()
        foto('mega-saiu')
        sem_queda()

    @passo('desistir no meio da entrada não deixa a conta aberta', 'mega')
    def _():
        mesa(clear=1, conta={'codigo': None}, set={'delay': 2500})
        toca('Adicionar quadrinhos')
        toca('Entrar no MEGA', exato=True)
        espera('Mostrar a senha')
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve(SENHA)
        tecla(66, .5)
        espera('Entrando…')
        toca('Fechar', exato=True)
        fim = time.time() + 40
        while not [x for x in mesa(get=1)['log'] if x.startswith('POST /cs') and 'sid=' in x] or mesa(get=1)['sessoes']:
            assert time.time() < fim, mesa(get=1)['log'][-6:]
            time.sleep(1)
        mesa(conta={'codigo': '123456'}, set={'delay': 60})
        toca('Adicionar quadrinhos')
        assert acha('Entrar no MEGA', exato=True), textos()[:12]
        tecla(4)
        sem_queda()

    @passo('uma conta de antes de 2018, que guarda a senha de outro jeito, também entra', 'mega')
    def _():
        mesa(conta={'codigo': None, 'v': 1})
        toca('Adicionar quadrinhos')
        toca('Entrar no MEGA', exato=True)
        espera('Mostrar a senha')
        escreve('leitor@example.com')
        tecla(66, .5)
        escreve(SENHA)
        t = time.time()
        tecla(66, .5)
        espera('contando as pastas de dentro', 60)
        t = time.time() - t
        tecla(4)
        fecha()
        abre()
        toca('Ajustes', exato=True)
        toca_rolando('Pastas do MEGA')
        toca('Conta do MEGA', 30)
        toca('Sair da conta neste tablet')
        toca('Sair', exato=True)
        time.sleep(3)
        assert mesa(get=1)['sessoes'] == 0
        mesa(conta={'codigo': '123456', 'v': 2})
        sem_queda()
        return f'{t:.0f} s até as pastas'


if __name__ == '__main__':
    print('Use partes.py com a palavra conta')
