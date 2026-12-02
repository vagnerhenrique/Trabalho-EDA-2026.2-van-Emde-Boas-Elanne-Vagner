# Árvore van Emde Boas esparsa — EDA 2026.2

## Alunos:

###  Maria Elanne Mendes Rodrigues (603463) Vagner Henrique (matrícula: 603486 )

Implementação em **Java 17**, sem bibliotecas externas. Todo o algoritmo está em `Principal.java`. O programa mantém um multiconjunto de inteiros não negativos de 32 bits, com suporte a INC, REM, SUC, PRE e IMP. O projeto segue o [enunciado oficial](https://github.com/victoitor/Trabalho-EDA-2026.2-vEB/blob/main/TRABALHO.md).

## Compilar e executar

No Linux, com JDK 17 ou posterior e GNU Make:

```sh
make build
make run INPUT=testes/teste06.in
make test
```

O comando `make run` usa `entrada.in` por padrão. Os comandos de compilação e execução não aparecem na saída padrão, de modo que `make run INPUT=testes/teste06.in > saida.out` produz somente a resposta do programa.

No Windows, pelo terminal do VS Code, sem Make:

```powershell
javac --release 17 -encoding UTF-8 Principal.java
java Principal testes/teste06.in
```

Também é possível usar a entrada padrão executando `java Principal` sem argumentos. Os testes diferenciais opcionais requerem Python 3: `python validar.py` após a compilação. O algoritmo principal não depende de Python.

## Projeto da estrutura

A raiz representa o universo de 32 bits. Um nó de largura superior a quatro bits divide uma chave em metade alta (identificador de cluster) e metade baixa (posição no cluster). Os clusters não vazios são mantidos por uma tabela de dispersão própria. O resumo, também uma vEB, guarda os índices dos clusters existentes. Cada nó não vazio mantém seu mínimo e máximo em campos separados; nos nós internos, o mínimo não é repetido nos clusters. O máximo é uma informação de cache.

A decomposição é 32 → 16 → 8 → 4 bits. No último nível, os 16 valores possíveis são representados em uma única máscara de bits, sem vetor de clusters. Operações de deslocamento e contagem de zeros encontram os vizinhos diretamente. Um nó interno contendo apenas uma chave não aloca tabela nem resumo.

As multiplicidades são mantidas numa segunda tabela de dispersão própria, com exatamente um registro por chave distinta. A árvore é o índice ordenado das chaves distintas; duplicatas alteram exclusivamente o contador. A árvore recebe uma inclusão apenas na transição de zero para uma ocorrência e uma remoção apenas na transição de uma para zero. Utiliza-se `long` para representar corretamente os valores de 0 a 4294967295 e os contadores. A chave é convertida para `int` apenas para a dispersão: os 32 bits são preservados, inclusive o bit de sinal.

### Dispersão e memória

- Simple tabulation hashing: quatro tabelas de 256 inteiros de 32 bits, inicializadas uma vez com `SecureRandom`. A chave é dividida em quatro bytes e os quatro valores consultados são combinados com XOR. Todas as tabelas de dispersão compartilham a mesma função.
- Endereçamento aberto, tentativa linear circular, capacidade inicial 4 e sempre potência de dois.
- Crescimento por duplicação quando a próxima inserção ultrapassaria 50% da capacidade; redução pela metade quando a ocupação chega a 12,5% ou menos, respeitando a capacidade mínima. A histerese evita redimensionamentos alternados.
- Remoção por deslocamento retroativo (backward-shift deletion): desloca apenas entradas cujo caminho de sondagem passa pelo buraco criado. Não há lápides acumuladas.
- Ao esvaziar um cluster, remove-se sua referência da tabela e seu identificador do resumo. Ao esvaziar o resumo, as duas referências são descartadas. A JVM recupera a memória por coleta de lixo.

## Classes, estruturas e funções

Todas as classes abaixo estão em `Principal.java`.

| Classe ou interface | Responsabilidade |
|---|---|
| `Principal` | Entrada, saída, seleção das operações e ponto de entrada da JVM. |
| `TabulacaoSimples` | Geração e compartilhamento das tabelas de dispersão aleatórias. |
| `TabelaDispersao<T>` | Tabela genérica própria com tentativa linear, redimensionamento e remoção sem lápides. |
| `NoVanEmdeBoas` | Nó recursivo com extremos, resumo, clusters sob demanda e caso-base por máscara de bits. |
| `Ocorrencias` | Registro mutável com o número de ocorrências de uma chave distinta. |
| `Multiconjunto` | Combina índice ordenado e tabela de multiplicidades. |
| `Visitante` | Interface de visitação ordenada de uma chave. |
| `Impressao` | Visitante que escreve as chaves e repetições com separadores corretos. |

| Classe | Método ou construtor | Descrição |
|---|---|---|
| Principal | `main` | Abre o arquivo de entrada (ou stdin), prepara o fluxo de saída e chama o processamento. |
| Principal | `lerChave` | Converte e valida um valor decimal no universo de 32 bits sem sinal. |
| Principal | `escreverLinha` | Escreve texto seguido de LF. |
| Principal | `processar` | Lê e interpreta as linhas do enunciado; envia somente a saída especificada. |
| TabulacaoSimples | `criarTabelas` | Sorteia as 1024 palavras compartilhadas. |
| TabulacaoSimples | `dispersar` | Combina quatro consultas por XOR. |
| TabelaDispersao | `localizar` | Localiza a chave ou a primeira posição livre na sequência de sondagem. |
| TabelaDispersao | `buscar` | Retorna o valor associado ou `null`. |
| TabelaDispersao | `inserir` | Insere uma chave nova, crescendo antes da inserção se necessário. |
| TabelaDispersao | `redimensionar` | Realoca os vetores e redistribui as entradas vivas. |
| TabelaDispersao | `remover` | Exclui uma entrada, corrige a sondagem e encolhe se necessário. |
| NoVanEmdeBoas | `NoVanEmdeBoas` | Inicializa um nó vazio com a largura e a máscara da metade baixa. |
| NoVanEmdeBoas | `parteAlta` | Extrai a metade alta. |
| NoVanEmdeBoas | `parteBaixa` | Extrai a metade baixa. |
| NoVanEmdeBoas | `juntar` | Reconstrói a chave a partir das metades. |
| NoVanEmdeBoas | `buscarCluster` | Consulta a tabela, sem criar clusters. |
| NoVanEmdeBoas | `atualizarExtremosDoMapa` | Atualiza mínimo e máximo a partir dos bits ativos. |
| NoVanEmdeBoas | `inserir` | Insere uma chave distinta, promovendo o menor valor quando necessário. |
| NoVanEmdeBoas | `remover` | Exclui uma chave existente e desaloca logicamente os clusters vazios. |
| NoVanEmdeBoas | `sucessor` | Retorna a menor chave estritamente maior, ou AUSENTE. |
| NoVanEmdeBoas | `predecessor` | Retorna a maior chave estritamente menor, ou AUSENTE. |
| NoVanEmdeBoas | `percorrer` | Visita o mínimo e os clusters em ordem (ou os bits ativos no caso-base). |
| Multiconjunto | `incluir` | Incrementa a multiplicidade ou insere uma chave nova. |
| Multiconjunto | `remover` | Decrementa a multiplicidade e exclui a chave se chegar a zero. |
| Multiconjunto | `sucessor` | Delega a consulta à árvore. |
| Multiconjunto | `predecessor` | Delega a consulta à árvore. |
| Multiconjunto | `imprimir` | Inicia a visitação em ordem e encerra a linha. |
| Visitante | `visitar` | Contrato de processamento de uma chave durante a visitação. |
| Impressao | `Impressao` | Inicializa o visitante, o fluxo de saída e o acesso às contagens. |
| Impressao | `visitar` | Escreve uma chave tantas vezes quanto sua multiplicidade. |

`main` é o único método com nome obrigatório em inglês, por convenção da JVM. As classes de biblioteca mantêm seus nomes originais.

Outros arquivos: `Makefile` (build, run, test e clean); `testes/` (os oito pares oficiais de entrada e saída); `validar.py` (testes diferenciais opcionais); `RESULTADOS.txt` (registro da validação).

## Correção e complexidade

**Invariantes:** cada resumo contém precisamente os índices dos clusters não vazios; todo valor distinto de um nó interno está no seu mínimo ou em exatamente um dos seus clusters; o máximo reflete a maior chave; nos nós-folha, um bit ativo representa uma chave existente; a tabela de contagens tem um registro positivo por chave da raiz.

A inserção em um cluster vazio custa tempo constante no próprio cluster, e a atualização recursiva ocorre no resumo; em um cluster já ocupado, só ocorre no cluster. A remoção tem raciocínio simétrico: a atualização do resumo só ocorre quando o cluster fica vazio. O sucessor e o predecessor consultam o extremo do cluster para decidir se continuam nele ou no resumo, evitando duas buscas recursivas completas. Se a chave consultada estiver fora dos extremos, a resposta é imediata.

Com dispersão esperada constante para conjuntos de chaves independentes das tabelas aleatórias (modelo usual de hashing), e redimensionamento amortizado, temos T(w) ≤ T(w/2) + O(1), portanto O(log w) esperado amortizado para inclusão, remoção, sucessor e predecessor (consultas não provocam redimensionamentos). O caso-base por máscara interrompe a recursão em quatro bits. Não se afirma limite de pior caso constante para sondagem linear nem resistência a adversários adaptativos.

**Espaço para o universo exigido:** seja n a quantidade de chaves distintas. Em cada nível, um nó com k chaves origina no máximo k−1 chaves nos clusters e no máximo k−1 índices no resumo. Portanto, a quantidade total de entradas lógicas em um nível é no máximo duas vezes a do nível anterior. Para as quatro larguras 32, 16, 8, 4, o total é limitado por (1+2+4+8)n = 15n. Cada nó não vazio tem pelo menos uma entrada; as capacidades das tabelas são proporcionais ao número de entradas existentes (fator constante pela política de redimensionamento), e a tabela de contagens contém n registros. Assim, para w=32, o espaço vivo é O(n+1), incluindo a raiz e as tabelas de tabulação de tamanho fixo. O limite não pressupõe que o universo inteiro seja alocado. Esta demonstração é específica à largura fixa pedida, não uma garantia uniforme em w arbitrário. O tamanho da heap reservado pela JVM pode não diminuir imediatamente após remoções.

**Impressão:** percorre a estrutura e os resumos em ordem, sem ordenar nem armazenar uma lista intermediária. O custo esperado para w=32 é O(n+m), onde m é o número de ocorrências impressas; a saída usa um buffer de tamanho fixo. O custo de conversão decimal é limitado por dez dígitos por chave.

## Fundamentação científica

A implementação é uma combinação de técnicas consolidadas, com uma decisão de engenharia para os subuniversos pequenos. Não é uma reprodução integral nem uma alegação de novidade científica em relação aos trabalhos abaixo.

1. PĂTRAŞCU, M.; THORUP, M. **The Power of Simple Tabulation Hashing.** Journal of the ACM, 59(3), 2012. DOI: https://doi.org/10.1145/2220357.2220361. Fundamenta a dispersão por tabulação simples e suas garantias esperadas para sondagem linear.
2. DINKLAGE, P.; FISCHER, J.; HERLEZ, A. **Engineering Predecessor Data Structures for Dynamic Integer Sets.** SEA 2021. DOI: https://doi.org/10.4230/LIPIcs.SEA.2021.7. Inspira a redução de universo e a escolha de representações compactas para conjuntos pequenos.
3. **Understanding the Moments of Tabulation Hashing via Chaoses.** ICALP 2022. DOI: https://doi.org/10.4230/LIPIcs.ICALP.2022.74. Pesquisa moderna sobre as propriedades probabilísticas da tabulação.

## Validação

Compilado com OpenJDK 21 usando `--release 17`. Os oito testes oficiais passaram por comparação byte a byte (`cmp`). As cópias dos 16 arquivos de testes correspondem aos respectivos hashes Git do repositório original. Os quatro cenários diferenciais adicionais executaram 422.571 operações, com comparação integral da saída contra uma referência independente. A semente dos cenários de teste é fixa; a função de dispersão usa novos valores aleatórios por execução. Os testes não demonstram desempenho ótimo nem aprovação em testes privados do professor.
