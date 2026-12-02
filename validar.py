"""Testes diferenciais opcionais. Execute após make build, com Python 3."""


from bisect import bisect_left, bisect_right, insort
from collections import Counter
from random import Random
from subprocess import run

LIMITE = 2**32 - 1


def validar(operacoes, nome):
    chaves = []
    contagens = Counter()
    esperado = []
    for linha in operacoes:
        partes = linha.split()
        comando = partes[0]
        chave = int(partes[1]) if len(partes) > 1 else None
        if comando == 'INC':
            if contagens[chave] == 0:
                insort(chaves, chave)
            contagens[chave] += 1
        elif comando == 'REM':
            if contagens[chave] > 0:
                contagens[chave] -= 1
                if contagens[chave] == 0:
                    chaves.pop(bisect_left(chaves, chave))
                    del contagens[chave]
        elif comando == 'SUC':
            indice = bisect_right(chaves, chave)
            esperado.extend((linha, str(chaves[indice]) if indice < len(chaves) else 'inf'))
        elif comando == 'PRE':
            indice = bisect_left(chaves, chave) - 1
            esperado.extend((linha, str(chaves[indice]) if indice >= 0 else '-inf'))
        elif comando == 'IMP':
            esperado.extend((linha, ', '.join(str(c) for c in chaves for _ in range(contagens[c]))))
    entrada = ('\n'.join(operacoes) + '\n').encode()
    resposta = ('\n'.join(esperado) + ('\n' if esperado else '')).encode()
    obtido = run(['java', 'Principal'], input=entrada, capture_output=True, check=True).stdout
    if obtido != resposta:
        raise AssertionError(f'{nome}: saída diferente da referência')
    print(f'{nome}: {len(operacoes):,} operações, comparação byte a byte OK')


def principal():
    sorteador = Random(20261201)
    for nome, universo in [('denso', 256), ('esparso', 2**32), ('misto', 65536)]:
        operacoes = ['IMP', 'PRE 0', f'SUC {LIMITE}']
        limites = [0, 1, 15, 16, 255, 256, 65535, 65536, 2**31-1, 2**31, LIMITE]
        conjunto = [sorteador.randrange(universo) for _ in range(3000)] + limites
        for indice in range(100000):
            comando = sorteador.choices(['INC', 'REM', 'SUC', 'PRE'], [35, 35, 15, 15])[0]
            chave = sorteador.choice(conjunto) if sorteador.random() < .85 else sorteador.randrange(2**32)
            operacoes.append(f'{comando} {chave}')
            if indice % 2000 == 0:
                operacoes.append('IMP')
        validar(operacoes, nome)

    # Cresce e esvazia a tabela repetidas vezes, com chaves em muitos clusters.
    operacoes = []
    chaves = [(i << 16) | (i & 65535) for i in range(20000)]
    for _ in range(3):
        sorteador.shuffle(chaves)
        operacoes.extend(f'INC {c}' for c in chaves)
        operacoes.append('IMP')
        sorteador.shuffle(chaves)
        for i, chave in enumerate(chaves):
            operacoes.append(f'REM {chave}')
            if i % 50 == 0:
                operacoes.extend((f'PRE {chave}', f'SUC {chave}'))
        operacoes.extend(('IMP', 'SUC 0', f'PRE {LIMITE}'))
    validar(operacoes, 'crescimento e esvaziamento')


if __name__ == '__main__':
    principal()
