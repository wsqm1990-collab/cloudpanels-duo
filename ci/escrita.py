#!/usr/bin/env python3
"""A parte de escrever, do jeito que o dono usaria: agenda, página do dia, cadernos, listas e lembretes."""
import math
import mao
from mao import *
from brisa import curva, onda, risca, roda, traz


def letra(x, y, alto=30, n=26, semente=1):
    """Uns rabiscos que parecem escrita."""
    return [(round(x + i * 5.2), round(y + alto / 2 * math.sin(i * 1.3 + semente) * (.6 + .4 * math.sin(i * .37 * semente)))) for i in range(n)]


def a_mao(linhas):
    """Escreve de verdade, letra por letra: cada linha é uma lista de traços (ci/letras.json)."""
    lote, t = [], 0
    def vai():
        nonlocal lote, t
        if lote:
            dedos(*lote)
        lote, t = [], 0
    for linha in linhas:
        for s in linha:
            if len(lote) + len(s) > 120:
                vai()
            lote.append((t, 'D', 0, [(0, *s[0], 14)]))
            for q in s[1:]:
                t += 8
                lote.append((t, 'M', 0, [(0, *q, 14)]))
            t += 8
            lote.append((t, 'U', 0, [(0, *s[-1], 14)]))
            t += 34
    vai()


def tinta_da_caneta(n):
    """A enésima cor da caneta."""
    toca('Caneta', exato=True)
    if not acha('Espessura'):
        toca('Caneta', exato=True)
    v = [list(map(int, re.findall(r'-?\d+', e.get('bounds')))) for e in tela().iter('node') if e.get('content-desc') == 'Tinta']
    ponto((v[n][0] + v[n][2]) // 2, (v[n][1] + v[n][3]) // 2, .8)


def relogio(hora):
    """Acerta o relógio do Android simulado, para os lembretes não fazerem esperar."""
    dia = sh('date +%Y%m%d').strip()
    sh(f'date -s {dia}.{hora}')
    time.sleep(1)


def escrever(parte=None):
    fecha()
    abre()
    toca('Escrever', exato=True, depois=1.2)
    if acha('Começar', exato=True):
        toca('Começar', exato=True)
    if parte:
        toca(parte, exato=True)


def passos(passo):
    @passo('escrever: a porta nova e a agenda do mês', 'escrita')
    def _():
        fecha()
        abre()
        time.sleep(1)
        foto('inicio-tres-portas')
        toca('Escrever', exato=True, depois=1.5)
        espera('Página do dia')
        foto('escrever-boas-vindas')
        toca('Começar', exato=True)
        time.sleep(.5)
        foto('agenda-mes')

    @passo('escrever: marcar um compromisso, um que repete e uma tarefa', 'escrita')
    def _():
        toca('Marcar', exato=True)
        espera('O que é?')
        escreve('dentista')
        time.sleep(.6)
        foto('marcar')
        toca('Dia inteiro', exato=True)
        espera('Começa às')
        toca('Hora 14', exato=True)
        toca('Minuto 30', exato=True)
        foto('marcar-hora')
        toca('Pronto', exato=True)
        toca('Não repete', exato=True)
        time.sleep(.4)
        foto('marcar-repetir')
        toca('Toda semana', exato=True)
        # O que tem hora já vem com aviso, e dá para mudar.
        toca('30 minutos antes', exato=True)
        toca('1 hora antes', exato=True)
        toca('1 hora antes', exato=True)
        toca('30 minutos antes', exato=True)
        time.sleep(.4)
        foto('marcar-pronto')
        toca('Salvar', exato=True, depois=1)
        toca('Marcar', exato=True)
        escreve('comprar nanquim')
        toca('Tarefa', exato=True)
        toca('Salvar', exato=True, depois=1)
        toca('Marcar', exato=True)
        escreve('aula de desenho')
        toca('Dia inteiro', exato=True)
        toca('Hora 15', exato=True)
        toca('Pronto', exato=True)
        toca('Salvar', exato=True, depois=1)
        foto('agenda-mes-cheia')
        toca('Semana', exato=True)
        time.sleep(.6)
        foto('agenda-semana')
        toca('Dia', exato=True)
        time.sleep(1)
        foto('agenda-dia')
        assert acha('dentista'), textos()[:30]
        toca('Por fazer: comprar nanquim')
        time.sleep(.6)
        foto('agenda-dia-riscada')
        toca('dentista, 14:30')
        espera('Compromisso')
        foto('mudar-compromisso')
        tecla(4)
        if acha('Salvar', exato=True):
            tecla(4)

    @passo('escrever: a página do dia, à mão', 'escrita')
    def _():
        toca('Página do dia', exato=True, depois=2)
        espera('Caneta', exato=True)
        foto('pagina-do-dia')
        for i in range(4):
            risca(letra(150, 300 + i * 60, semente=i + 1), passo_ms=9)
        time.sleep(1)
        f = foto('pagina-do-dia-escrita')
        assert tinta(f, (140, 260, 300, 520), 90) > 300, 'a caneta não escreveu'
        toca('Voltar', exato=True, depois=2)
        espera('Página do dia')
        time.sleep(.6)
        foto('agenda-dia-com-pagina')

    @passo('escrever: caderno novo, com papel e capa', 'escrita')
    def _():
        toca('Cadernos', exato=True)
        time.sleep(.5)
        foto('cadernos-vazio')
        toca('Caderno novo', exato=True)
        espera('Capa')
        escreve('ideias da serie')
        time.sleep(.4)
        foto('caderno-novo')
        toca('Papel: ')
        espera('Roteiro de HQ')
        time.sleep(.4)
        foto('papeis')
        toca('Pontilhado', exato=True)
        toca('Usar este papel', exato=True)
        toca('Criar', exato=True, depois=2)
        espera('Caneta', exato=True)
        time.sleep(.6)
        foto('caderno-aberto')

    @passo('escrever: canetas, marca-texto, borracha, laço e texto digitado', 'escrita')
    def _():
        for i in range(5):
            risca(letra(120, 200 + i * 62, n=60, semente=i + 1), passo_ms=7)
        toca('Caneta', exato=True)
        time.sleep(.4)
        foto('caneta-opcoes')
        toca('Nanquim', exato=True)
        tecla(4)
        risca(letra(120, 530, 46, n=70, semente=3), passo_ms=8)
        toca('Marca-texto', exato=True)
        risca([(110 + 8 * i, 262) for i in range(46)], passo_ms=9)
        time.sleep(1)
        antes = foto('escrita-com-marca')
        toca('Borracha', exato=True)
        risca([(200 + 4 * i, 320) for i in range(20)], passo_ms=14)
        time.sleep(1)
        f = foto('escrita-apagada')
        assert tinta(f, (110, 300, 440, 345), 90) < tinta(antes, (110, 300, 440, 345), 90) * .3, 'a borracha não apagou'
        toca('Desfazer', exato=True)
        time.sleep(1)
        f = foto('escrita-desfeita')
        assert tinta(f, (110, 300, 440, 345), 90) > tinta(antes, (110, 300, 440, 345), 90) * .7, 'não voltou o que foi apagado'
        toca('Laço', exato=True)
        risca([(90, 480), (300, 470), (510, 480), (520, 530), (510, 585), (300, 590), (90, 580), (85, 530), (90, 482)], passo_ms=30)
        time.sleep(.5)
        foto('laco')
        espera('Repetir', exato=True)
        risca([(300, 530 + 8 * i) for i in range(20)], passo_ms=14)
        time.sleep(1)
        foto('laco-movido')
        toca('Pronto', exato=True)
        toca('Digitar', exato=True)
        ponto(130, 820, .8)
        espera('Escreva aqui')
        escreve('capitulo 3')
        toca('Pronto', exato=True, depois=1)
        foto('digitado')

    @passo('escrever: outra página, a vista de todas e o papel', 'escrita')
    def _():
        toca('Próxima página', exato=True, depois=1.2)
        espera('2 / 2', exato=True)
        toca('Caneta', exato=True)
        risca(letra(120, 240, n=70, semente=5), passo_ms=8)
        time.sleep(.6)
        # Dois dedos para o lado viram a página.
        dedos((0, 'D', 0, [(0, 200, 600, 14)]), (30, 'P', 1, [(0, 200, 600, 14), (1, 260, 640, 14)]), *[(40 + 14 * j, 'M', 0, [(0, 200 + 11 * j, 600, 14), (1, 260 + 11 * j, 640, 14)]) for j in range(1, 20)], (330, 'L', 1, [(0, 409, 600, 14), (1, 469, 640, 14)]), (350, 'U', 0, [(0, 409, 600, 14)]))
        time.sleep(1.2)
        espera('1 / 2', exato=True)
        toca('1 / 2', exato=True, depois=1.5)
        foto('todas-as-paginas')
        toca('Página 2', exato=True, depois=1.2)
        toca('Mais', exato=True)
        time.sleep(.4)
        foto('caderno-mais')
        toca('Papel', exato=True)
        toca('Roteiro de HQ', exato=True)
        toca('Noite', exato=True)
        toca('Usar este papel', exato=True, depois=1.2)
        foto('papel-roteiro')

    @passo('escrever: uma página inteira, com letra pequena', 'escrita')
    def _():
        if not acha('Caderno novo', exato=True):
            toca('Voltar', exato=True, depois=1.5)
        toca('Caderno novo', exato=True)
        espera('Capa')
        escreve('roteiros')
        toca('Papel: ')
        toca('Pautado', exato=True)
        toca('Usar este papel', exato=True)
        toca('Criar', exato=True, depois=2)
        espera('Caneta', exato=True)
        linhas = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'letras.json')))
        t = time.time()
        tinta_da_caneta(0)
        a_mao(linhas[:6])
        tinta_da_caneta(2)
        a_mao(linhas[6:7])
        tinta_da_caneta(0)
        a_mao(linhas[7:])
        toca('Marca-texto', exato=True)
        risca([(70 + 9 * i, 363) for i in range(41)], passo_ms=9)
        time.sleep(1)
        foto('roteiro-a-mao')
        toca('Voltar', exato=True, depois=1.5)
        foto('dois-cadernos')
        toca('Caderno ideias da serie', depois=2)
        espera('Caneta', exato=True)
        return f'{sum(len(l) for l in linhas)} traços em {time.time() - t:.0f} s'

    @passo('escrever: exportar o caderno em PDF', 'escrita')
    def _():
        toca('Mais', exato=True)
        toca('Exportar em PDF', exato=True)
        toca('O caderno todo')
        espera('Pronto', 40, exato=True)
        time.sleep(.4)
        tecla(4)
        f = traz('Download/CLOUDE*OS/*.pdf')
        toca('Voltar', exato=True, depois=1.5)
        foto('cadernos')
        return f'{os.path.getsize(f) // 1024} KB'

    @passo('escrever: listas', 'escrita')
    def _():
        toca('Listas', exato=True)
        time.sleep(.4)
        foto('listas-vazias')
        toca('Compras', exato=True, depois=1)
        for t in ('papel a3', 'nanquim preto', 'borracha', 'cafe'):
            toca('Mais uma linha')
            escreve(t)
            tecla(66, .8)
        tecla(4)
        time.sleep(.5)
        if acha('Lista Compras', exato=True):
            toca('Lista Compras', exato=True)
        toca('Por fazer: borracha')
        time.sleep(.5)
        foto('lista')
        toca('papel a3', exato=True)
        toca('Sem data', exato=True)
        toca('Amanhã', exato=True)
        time.sleep(.4)
        foto('lista-linha')
        toca('Salvar', exato=True, depois=.8)
        foto('lista-com-data')
        toca('Voltar', exato=True)
        time.sleep(.4)
        foto('listas')

    @passo('escrever: o lembrete toca na hora, e o despertador também', 'escrita')
    def _():
        escrever('Agenda')
        hoje = sh('date +%Y%m%d').strip()
        relogio('100000')
        toca('Marcar', exato=True)
        escreve('ligar para a clinica')
        toca('Dia inteiro', exato=True)
        toca('Hora 10', exato=True)
        toca('Minuto 5', exato=True)
        toca('Pronto', exato=True)
        toca('30 minutos antes' if acha('30 minutos antes', exato=True) else 'Sem lembrete', exato=True)
        toca('Na hora', exato=True)
        toca('Salvar', exato=True, depois=1)
        tecla(4, 1)
        relogio('100455')
        espera('ligar para a clinica', 25)
        espera('Entendi', exato=True)
        time.sleep(.5)
        foto('lembrete')
        toca('Entendi', exato=True)
        assert not acha('Entendi', exato=True)
        time.sleep(.5)
        foto('inicio-com-agenda')
        return hoje

    @passo('escrever: deitado', 'escrita')
    def _():
        escrever('Agenda')
        gira(1)
        for m in ('Mês', 'Semana', 'Dia'):
            toca(m, exato=True)
            time.sleep(.8)
            foto('deitado-' + m.lower().replace('ê', 'e'))
        toca('Página do dia', exato=True, depois=2)
        foto('deitado-pagina')
        toca('Voltar', exato=True, depois=1)
        toca('Listas', exato=True)
        time.sleep(.6)
        foto('deitado-listas')
        gira(0)

    @passo('escrever: tudo continua lá depois de fechar', 'escrita')
    def _():
        escrever('Agenda')
        toca('Dia', exato=True)
        time.sleep(.8)
        assert acha('dentista') and acha('Feito: comprar nanquim'), textos()[:30]
        toca('Cadernos', exato=True)
        toca('Caderno ideias da serie', depois=2)
        espera('2 / 2', exato=True) if acha('2 / 2', exato=True) else espera('1 / 2', exato=True)
        time.sleep(.8)
        foto('caderno-de-novo')
        toca('Voltar', exato=True, depois=1)
        toca('Listas', exato=True)
        espera('Lista Compras')
        toca('Procurar', exato=True)
        escreve('nanquim')
        tecla(66, 1)
        espera('nanquim preto')
        foto('busca-escrever')
        tecla(4)

    @passo('escrever: com a tela apagada, o despertador acende o tablet e toca até alguém desligar', 'escrita')
    def _():
        def acesa():
            return 'Awake' in sh('dumpsys power | grep mWakefulness=')
        escrever('Agenda')
        relogio('102900')
        toca('Marcar', exato=True)
        escreve('acordar')
        toca('Dia inteiro', exato=True)
        toca('Hora 10', exato=True)
        toca('Minuto 30', exato=True)
        toca('Pronto', exato=True)
        assert acha('Na hora', exato=True), 'não lembrou o aviso de sempre'
        toca('Tocar como despertador', exato=True)
        toca('Salvar', exato=True, depois=1)
        tecla(4, 1)
        sh('am broadcast -a duo.vigia')
        tecla(26, 2)
        assert not acesa(), 'a tela não apagou'
        relogio('102955')
        time.sleep(9)
        assert acesa(), 'a tela não acendeu'
        espera('Entendi', exato=True)
        foto('despertador')
        time.sleep(4)
        assert acha('acordar') and 'STREAM_ALARM' in sh('dumpsys audio'), textos()[:10]
        toca('Daqui a 10 min', exato=True, depois=1)
        assert not acha('Entendi', exato=True)
        relogio('103955')
        espera('acordar', 25)
        toca('Entendi', exato=True)
