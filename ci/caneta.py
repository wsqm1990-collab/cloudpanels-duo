"""Da caneta para o texto: a folha da agenda, o formulário, a página do dia e o laço."""
from mao import *
from conta import sem_queda

CHAVE = 'sk-ant-ensaio-0000000000000000000000'


def agenda():
    fecha()
    abre()
    toca('Escrever', exato=True, depois=1.2)
    if acha('Começar', exato=True):
        foto('escrever-boas-vindas')
        toca('Começar', exato=True)
    toca('Agenda', exato=True, depois=.8)
    espera('Marcar com a caneta')


def valor(dica):
    """O que está num campo de texto."""
    return [e.get('text') for e in tela().iter('node') if e.get('class') == 'android.widget.EditText']


def passos(passo):
    @passo('caneta: sem a chave da IA, os dois jeitos, e o teclado abre', 'caneta')
    def _():
        # Uma segunda-feira no meio do mês: numa quinta, a que vem já é daqui a uma semana, e a data aparece sem o dia; e no fim do mês ela é noutro.
        import datetime
        d = datetime.date(*map(int, sh('date +%Y-%m').strip().split('-')), 8)
        d += datetime.timedelta((7 - d.weekday()) % 7)
        sh(f"echo $(date +%Y%m%d) > /data/local/tmp/hoje; date -s {d:%Y%m%d}.100000")
        agenda()
        foto('agenda-com-a-caneta')
        toca('Marcar com a caneta', exato=True, depois=1)
        espera('Pelo teclado do tablet')
        foto('caneta-dois-jeitos')
        toca('Escrever agora', exato=True, depois=1.5)
        espera('O que é?')
        foto('caneta-pelo-teclado')
        tecla(4)
        if acha('O que é?'):
            tecla(4)

    @passo('caneta: ligar a IA leva ao lugar da chave', 'caneta')
    def _():
        toca('Marcar com a caneta', exato=True, depois=1)
        toca('Ligar a IA', exato=True, depois=2)
        espera('Digitar a chave', 25)
        foto('caneta-ligar-a-ia')
        toca('Digitar a chave')
        espera('Salvar chave')
        escreve(CHAVE)
        toca('Salvar chave', depois=3)

    @passo('caneta: escreve na folha, e o compromisso vem com o dia e a hora', 'caneta')
    def _():
        agenda()
        toca('Marcar com a caneta', exato=True, depois=1.2)
        espera('Virar texto', exato=True)
        foto('folha-da-caneta')
        escreve_a_mao('Dentista', 50, 300, 34)
        escreve_a_mao('quinta 15h', 50, 424, 34)
        time.sleep(.8)
        f = foto('folha-escrita')
        assert tinta(f, (40, 230, 400, 310)) > 900 and tinta(f, (40, 350, 480, 440)) > 900, 'a caneta não escreveu na folha'
        # Dois dedos desfazem aqui também, e o que saiu volta.
        mexe((0, 130, 52, parado(200, 700)), (30, 140, 56, parado(320, 720)))
        time.sleep(.5)
        g = foto('folha-desfeita')
        assert tinta(g, (40, 350, 480, 440)) < tinta(f, (40, 350, 480, 440)), 'dois dedos não desfizeram'
        toca('Refazer', exato=True)
        toca('Virar texto', exato=True, depois=.5)
        foto('folha-lendo')
        espera('Confira e salve', 25)
        time.sleep(.8)
        foto('confira')
        v = valor('')
        assert 'Dentista' in v and any('Levar os exames' in x for x in v), v
        t = ' '.join(textos()).lower()
        assert '15:00' in t and any(x in t for x in ('quinta', 'amanhã', 'hoje')), t[:500]  # Na véspera, a quinta se chama amanhã.
        toca('Salvar', exato=True, depois=1)
        toca('Mês', exato=True, depois=1)
        assert any('Dentista' in x for x in textos()), textos()[:40]
        foto('agenda-marcada')

    @passo('caneta: várias coisas na mesma folha, e ele escolhe quais marcar', 'caneta')
    def _():
        mesa(set={'agenda': 'varios'})
        toca('Marcar com a caneta', exato=True, depois=1.2)
        assert tinta(foto('folha-nova'), (40, 350, 480, 440)) < 60, 'a folha de antes continuou escrita'
        escreve_a_mao('feira sexta 9h', 50, 300, 30)
        escreve_a_mao('aniversário mãe dia 12', 40, 424, 24)
        escreve_a_mao('pagar a luz', 50, 548, 30)
        toca('Virar texto', exato=True)
        espera('Achei 3 para a agenda', 25)
        foto('achei-tres')
        toca('Pagar a luz', exato=True)
        if not acha('Marcar 2', exato=True):  # O nome e a chave têm o mesmo texto: a chave é a da direita.
            for e in tela().iter('node'):
                if 'Pagar a luz' in (e.get('content-desc') or ''):
                    x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', e.get('bounds')))
                    ponto((x1 + x2) // 2, (y1 + y2) // 2)
        toca('Marcar 2', exato=True, depois=1.2)
        foto('marcadas')

    @passo('caneta: sem internet, o que foi escrito espera na folha', 'caneta')
    def _():
        mesa(set={'agenda': 'um', 'down': True})
        toca('Marcar com a caneta', exato=True, depois=1.2)
        escreve_a_mao('Dentista quinta', 40, 300, 28)
        toca('Virar texto', exato=True)
        espera('continua aqui', 60)
        f = foto('sem-internet')
        toca('Voltar', exato=True, depois=1)
        espera('Marcar com a caneta')
        toca('Marcar com a caneta', exato=True, depois=1.5)
        g = foto('voltou-escrita')
        assert tinta(g, (40, 240, 560, 320)) > 900, 'o que ele tinha escrito sumiu'
        mesa(set={'down': False})
        toca('Virar texto', exato=True)
        espera('Confira e salve', 25)
        tecla(4)

    @passo('caneta: no formulário, a anotação escrita à mão', 'caneta')
    def _():
        if not acha('Marcar', exato=True):
            tecla(4)
        toca('Marcar', exato=True, depois=1)
        espera('O que é?')
        tecla(4, .8)  # Só o teclado.
        if not acha('O que é?'):
            toca('Marcar', exato=True, depois=1)
        toca('Escrever a anotação com a caneta', exato=True, depois=1.2)
        espera('Virar texto', exato=True)
        escreve_a_mao('Rua das Flores', 40, 300, 28)
        toca('Virar texto', exato=True)
        espera('Rua das Flores, 120', 25)
        foto('anotacao-digitada')
        toca('Escrever com a caneta o que é', exato=True, depois=1.2)
        escreve_a_mao('Dentista quinta 15h', 30, 300, 24)
        toca('Virar texto', exato=True)
        fim = time.time() + 25 * LENTO
        while 'Dentista' not in valor(''):
            assert time.time() < fim, valor('')
            time.sleep(.5)
        t = ' '.join(textos())
        assert '15:00' in t, t[:400]
        foto('formulario-preenchido')
        tecla(4)
        if acha('O que é?'):
            tecla(4)

    @passo('caneta: uma lista escrita à mão', 'caneta')
    def _():
        mesa(set={'escrita': '- pão\n- leite\n□ café'})
        toca('Listas', exato=True, depois=.8)
        if not acha('Mais uma linha'):
            toca('Nova lista', exato=True, depois=1)
            escreve('compras')
            toca('Criar', exato=True, depois=1.2)
        espera('Mais uma linha')
        toca('Escrever a lista com a caneta', exato=True, depois=1.2)
        escreve_a_mao('pão', 40, 300, 28)
        escreve_a_mao('leite', 40, 424, 28)
        escreve_a_mao('café', 40, 548, 28)
        toca('Virar texto', exato=True)
        espera('café', 25, exato=True)
        t = textos()
        assert 'pão' in t and 'leite' in t, t[:40]
        foto('lista-escrita-a-mao')
        mesa(set={'escrita': None})
        toca('Agenda', exato=True, depois=1)

    @passo('caneta: a página do dia vira texto no mesmo lugar, e desfazer traz a letra de volta', 'caneta')
    def _():
        toca('Dia', exato=True, depois=1)
        toca('Página do dia', exato=True, depois=2)
        espera('Caneta', exato=True)
        assert not acha('Virar texto', exato=True), 'o botão apareceu com a página em branco'
        escreve_a_mao('Dentista quinta 15h', 100, 400, 20)
        time.sleep(1.6)
        espera('Virar texto', exato=True)
        f = foto('dia-escrito')
        toca('Virar texto', exato=True)
        espera('Trocar a letra pelo texto', 25)
        espera('Marcar na agenda: Dentista')
        foto('virou-texto')
        toca('Trocar a letra pelo texto', exato=True, depois=1.5)
        g = foto('dia-digitado')
        toca('Desfazer', exato=True, depois=1)
        h = foto('dia-de-volta')
        n = [tinta(x, (90, 350, 560, 425)) for x in (f, g, h)]
        assert n[1] != n[0] and abs(n[2] - n[0]) < n[0] * .05, f'trocar e desfazer: {n}'
        return f'{n}'

    @passo('caneta: só o que está no laço', 'caneta')
    def _():
        mesa(set={'escrita': None, 'agenda': 'nenhum'})
        toca('Caneta', exato=True)
        escreve_a_mao('pão e leite', 100, 560, 20)
        time.sleep(.8)
        toca('Laço', exato=True)
        mexe((0, 900, 22, lambda t: (330 + 255 * math.cos(2 * math.pi * t / 880), 548 + 48 * math.sin(2 * math.pi * t / 880))))
        espera('Repetir', exato=True)
        foto('laco-virar-texto')
        toca('Virar texto', exato=True)
        espera('Trocar a letra pelo texto', 25)
        foto('laco-virou-texto')
        toca('Trocar a letra pelo texto', exato=True, depois=1.5)
        f = foto('laco-digitado')
        assert tinta(f, (90, 350, 560, 425)) > 300, 'o que estava fora do laço mudou'
        toca('Voltar', exato=True, depois=1.5)
        mesa(set={'agenda': 'um'})
        sem_queda()

    @passo('caneta: com o tablet deitado', 'caneta')
    def _():
        agenda()
        gira(1)
        try:
            espera('Marcar com a caneta')
            foto('deitado-agenda')
            toca('Marcar com a caneta', exato=True, depois=1.5)
            escreve_a_mao('Dentista quinta 15h', 60, 250, 34)
            time.sleep(.6)
            f = foto('deitado-folha')
            assert tinta(f, (50, 170, 900, 270)) > 900, 'a caneta não escreveu com o tablet deitado'
            gira(0)
            g = foto('em-pe-de-novo')
            assert tinta(g, (50, 170, 600, 270)) > 600, 'o que estava escrito sumiu ao virar o tablet'
            toca('Virar texto', exato=True)
            espera('Confira e salve', 25)
            gira(1)
            foto('deitado-confira')
            tecla(4)
        finally:
            gira(0)
            sh('date -s $(cat /data/local/tmp/hoje).110000')
