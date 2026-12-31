#!/usr/bin/env python3
"""As HQs do ensaio do leitor: fechadas.py pasta. Em pasta/aqui, as que vão para o tablet; em pasta/mega, a que fica no MEGA de mentira."""
import os, subprocess, sys, zipfile

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
PAG = f'{RAIZ}/tests/e2e/paginas'


def folha(n):
    return f'{PAG}/{n:03d}.jpg'


def bloco(saida, ordem, pasta):
    """Um CB7 com as páginas fora de ordem, e outras coisas no meio."""
    texto = f'{os.path.dirname(saida)}/leia.txt'
    open(texto, 'w').write('Isto não é uma página.\n' * 90)
    itens = [f'{folha(n)}={pasta}/pag {n}.jpg' for n in ordem]
    itens.insert(3, f'{texto}={pasta}/leia.txt')
    subprocess.run([sys.executable, f'{RAIZ}/tests/pack/sete.py', saida, 'lzma2', '16', *itens], check=True)
    os.remove(texto)


def cbz(saida, itens):
    with zipfile.ZipFile(saida, 'w', zipfile.ZIP_STORED) as z:
        for nome, de in itens:
            z.write(de, nome)


def main(d):
    os.makedirs(f'{d}/aqui', exist_ok=True)
    os.makedirs(f'{d}/mega', exist_ok=True)
    bloco(f'{d}/aqui/Bloco 24.cb7', [3, 1, 2, *range(4, 25)], 'Bloco 24')
    bloco(f'{d}/mega/Nuvem 30.cb7', [*range(2, 31), 1], 'Nuvem 30')
    seis = [(f'p{n}.jpg', folha(n)) for n in range(1, 7)]
    cbz(f'{d}/aqui/Farol 001 (1997).cbz', seis)
    cbz(f'{d}/aqui/Farol 002 (1998).cbz', [('p01.jpg', f'{PAG}/nomes.jpg'), ('p02.jpg', f'{PAG}/miudos.jpg')] + [(f'p{n + 2:02d}.jpg', folha(n)) for n in range(1, 7)])
    cbz(f'{d}/aqui/Saga Omnibus 3.cbz', [(f'pag {n}.jpg', folha(n)) for n in range(1, 61)])
    # Um volume que já diz onde começa cada capítulo: uma pasta para cada um.
    cbz(f'{d}/aqui/Volume com pastas (TPB).cbz', [(f'Volume/Capítulo {1 + (n - 1) // 4}/{n:02d}.jpg', folha(n)) for n in range(1, 13)])


if __name__ == '__main__':
    main(sys.argv[1])
