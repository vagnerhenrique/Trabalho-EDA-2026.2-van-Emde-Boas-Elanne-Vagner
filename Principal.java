import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.StringTokenizer;

public final class Principal {
    private static final long AUSENTE = -1L;
    private static final long MAIOR_CHAVE = 0xFFFF_FFFFL;

    // As quatro tabelas são geradas uma única vez e usadas por toda a estrutura.
    private static final class TabulacaoSimples {
        private static final int[][] TABELAS = criarTabelas();

        private static int[][] criarTabelas() {
            int[][] tabelas = new int[4][256];
            SecureRandom sorteador = new SecureRandom();
            for (int[] tabela : tabelas) {
                for (int indice = 0; indice < tabela.length; indice++) {
                    tabela[indice] = sorteador.nextInt();
                }
            }
            return tabelas;
        }

        private static int dispersar(int chave) {
            return TABELAS[0][chave & 255]
                 ^ TABELAS[1][(chave >>> 8) & 255]
                 ^ TABELAS[2][(chave >>> 16) & 255]
                 ^ TABELAS[3][chave >>> 24];
        }
    }

    // Guarda apenas as entradas existentes. Um valor nulo indica uma posição livre.
    private static final class TabelaDispersao<T> {
        private static final int CAPACIDADE_MINIMA = 4;
        private int[] chaves = new int[CAPACIDADE_MINIMA];
        private Object[] valores = new Object[CAPACIDADE_MINIMA];
        private int quantidade;

        private int localizar(int chave) {
            int mascara = valores.length - 1;
            int posicao = TabulacaoSimples.dispersar(chave) & mascara;
            while (valores[posicao] != null && chaves[posicao] != chave) {
                posicao = (posicao + 1) & mascara;
            }
            return posicao;
        }

        @SuppressWarnings("unchecked")
        private T buscar(int chave) {
            return (T) valores[localizar(chave)];
        }

        // O método recebe uma chave nova e um valor não nulo.
        private void inserir(int chave, T valor) {
            if (quantidade == valores.length / 2) {
                redimensionar(Math.multiplyExact(valores.length, 2));
            }
            int posicao = localizar(chave);
            chaves[posicao] = chave;
            valores[posicao] = valor;
            quantidade++;
        }

        private void redimensionar(int capacidade) {
            int[] chavesAntigas = chaves;
            Object[] valoresAntigos = valores;
            chaves = new int[capacidade];
            valores = new Object[capacidade];
            for (int indice = 0; indice < valoresAntigos.length; indice++) {
                if (valoresAntigos[indice] != null) {
                    int posicao = localizar(chavesAntigas[indice]);
                    chaves[posicao] = chavesAntigas[indice];
                    valores[posicao] = valoresAntigos[indice];
                }
            }
        }

        private void remover(int chave) {
            int buraco = localizar(chave);
            if (valores[buraco] == null) return;
            int mascara = valores.length - 1;
            valores[buraco] = null;
            quantidade--;

            // Fecha o buraco sem criar lápides. Só move uma chave quando o
            // buraco está no caminho que ela percorreu desde sua posição original.
            int atual = (buraco + 1) & mascara;
            while (valores[atual] != null) {
                int origem = TabulacaoSimples.dispersar(chaves[atual]) & mascara;
                if (((buraco - origem) & mascara) < ((atual - origem) & mascara)) {
                    chaves[buraco] = chaves[atual];
                    valores[buraco] = valores[atual];
                    valores[atual] = null;
                    buraco = atual;
                }
                atual = (atual + 1) & mascara;
            }

            // A distância entre 12,5% e 50% evita crescer e encolher a toda hora.
            if (valores.length > CAPACIDADE_MINIMA && quantidade <= valores.length / 8) {
                redimensionar(valores.length / 2);
            }
        }
    }

    @FunctionalInterface
    private interface Visitante {
        void visitar(long chave) throws IOException;
    }

    // Cada nó divide o universo em duas metades de bits. Só cria clusters usados.
    private static final class NoVanEmdeBoas {
        private final int bits;
        private final int metade;
        private final long mascaraBaixa;
        private long minimo = AUSENTE;
        private long maximo = AUSENTE;
        private long mapa;
        private NoVanEmdeBoas resumo;
        private TabelaDispersao<NoVanEmdeBoas> clusters;

        private NoVanEmdeBoas(int bits) {
            this.bits = bits;
            metade = bits / 2;
            mascaraBaixa = (1L << metade) - 1;
        }

        private int parteAlta(long chave) {
            return (int) (chave >>> metade);
        }

        private long parteBaixa(long chave) {
            return chave & mascaraBaixa;
        }

        private long juntar(long alta, long baixa) {
            return (alta << metade) | baixa;
        }

        private NoVanEmdeBoas buscarCluster(int indice) {
            return clusters == null ? null : clusters.buscar(indice);
        }

        // Com quatro bits, todos os 16 valores cabem em uma palavra de máquina.
        private void atualizarExtremosDoMapa() {
            if (mapa == 0) {
                minimo = maximo = AUSENTE;
            } else {
                minimo = Long.numberOfTrailingZeros(mapa);
                maximo = 63 - Long.numberOfLeadingZeros(mapa);
            }
        }

        // A chave deve ser distinta. A classe do multiconjunto garante isso.
        private void inserir(long chave) {
            if (bits <= 4) {
                mapa |= 1L << chave;
                atualizarExtremosDoMapa();
                return;
            }
            if (minimo == AUSENTE) {
                minimo = maximo = chave;
                return;
            }

            // O menor elemento fica fora dos clusters. Isso torna a criação
            // do primeiro elemento de um cluster uma operação constante.
            if (chave < minimo) {
                long anterior = minimo;
                minimo = chave;
                chave = anterior;
            }
            int alta = parteAlta(chave);
            long baixa = parteBaixa(chave);
            NoVanEmdeBoas cluster = buscarCluster(alta);
            if (cluster == null) {
                if (clusters == null) {
                    clusters = new TabelaDispersao<>();
                    resumo = new NoVanEmdeBoas(bits - metade);
                }
                cluster = new NoVanEmdeBoas(metade);
                cluster.inserir(baixa);
                clusters.inserir(alta, cluster);
                resumo.inserir(alta);
            } else {
                cluster.inserir(baixa);
            }
            if (chave > maximo) maximo = chave;
        }

        // A chave deve existir. A classe do multiconjunto verifica antes de chamar.
        private void remover(long chave) {
            if (bits <= 4) {
                mapa &= ~(1L << chave);
                atualizarExtremosDoMapa();
                return;
            }
            if (minimo == maximo) {
                minimo = maximo = AUSENTE;
                return;
            }
            if (chave == minimo) {
                // Promove o menor elemento dos clusters para ocupar o mínimo.
                int primeiro = (int) resumo.minimo;
                NoVanEmdeBoas cluster = buscarCluster(primeiro);
                chave = juntar(primeiro, cluster.minimo);
                minimo = chave;
            }
            int alta = parteAlta(chave);
            NoVanEmdeBoas cluster = buscarCluster(alta);
            cluster.remover(parteBaixa(chave));
            if (cluster.minimo == AUSENTE) {
                clusters.remover(alta);
                resumo.remover(alta);
                if (resumo.minimo == AUSENTE) {
                    // Sem referências, o coletor de lixo pode recuperar a memória.
                    resumo = null;
                    clusters = null;
                }
            }
            if (chave == maximo) {
                if (resumo == null) {
                    maximo = minimo;
                } else {
                    int ultimo = (int) resumo.maximo;
                    maximo = juntar(ultimo, buscarCluster(ultimo).maximo);
                }
            }
        }

        private long sucessor(long chave) {
            if (minimo == AUSENTE || chave >= maximo) return AUSENTE;
            if (chave < minimo) return minimo;
            if (bits <= 4) {
                long candidatos = mapa & (-1L << (chave + 1));
                return Long.numberOfTrailingZeros(candidatos);
            }
            int alta = parteAlta(chave);
            long baixa = parteBaixa(chave);
            NoVanEmdeBoas cluster = buscarCluster(alta);
            if (cluster != null && baixa < cluster.maximo) {
                return juntar(alta, cluster.sucessor(baixa));
            }
            // Se não há sucessor neste cluster, procura o próximo no resumo.
            long proximo = resumo.sucessor(alta);
            return proximo == AUSENTE ? AUSENTE : juntar(proximo, buscarCluster((int) proximo).minimo);
        }

        private long predecessor(long chave) {
            if (minimo == AUSENTE || chave <= minimo) return AUSENTE;
            if (chave > maximo) return maximo;
            if (bits <= 4) {
                long candidatos = mapa & ((1L << chave) - 1);
                return 63 - Long.numberOfLeadingZeros(candidatos);
            }
            int alta = parteAlta(chave);
            long baixa = parteBaixa(chave);
            NoVanEmdeBoas cluster = buscarCluster(alta);
            if (cluster != null && baixa > cluster.minimo) {
                return juntar(alta, cluster.predecessor(baixa));
            }
            long anterior = resumo.predecessor(alta);
            return anterior == AUSENTE ? minimo : juntar(anterior, buscarCluster((int) anterior).maximo);
        }

        // Visita os valores em ordem sem ordenar uma lista auxiliar.
        private void percorrer(Visitante visitante) throws IOException {
            if (minimo == AUSENTE) return;
            if (bits <= 4) {
                long restantes = mapa;
                while (restantes != 0) {
                    visitante.visitar(Long.numberOfTrailingZeros(restantes));
                    restantes &= restantes - 1;
                }
                return;
            }
            visitante.visitar(minimo);
            if (resumo != null) {
                resumo.percorrer(alta -> {
                    NoVanEmdeBoas cluster = buscarCluster((int) alta);
                    cluster.percorrer(baixa -> visitante.visitar(juntar(alta, baixa)));
                });
            }
        }
    }

    private static final class Ocorrencias {
        private long quantidade = 1;
    }

    // Separa o índice ordenado das contagens. Repetições não criam nós na árvore.
    private static final class Multiconjunto {
        private final NoVanEmdeBoas raiz = new NoVanEmdeBoas(32);
        private final TabelaDispersao<Ocorrencias> contagens = new TabelaDispersao<>();

        private void incluir(long chave) {
            Ocorrencias registro = contagens.buscar((int) chave);
            if (registro != null) {
                registro.quantidade = Math.incrementExact(registro.quantidade);
            } else {
                contagens.inserir((int) chave, new Ocorrencias());
                raiz.inserir(chave);
            }
        }

        private void remover(long chave) {
            Ocorrencias registro = contagens.buscar((int) chave);
            if (registro == null) return;
            if (--registro.quantidade == 0) {
                contagens.remover((int) chave);
                raiz.remover(chave);
            }
        }

        private long sucessor(long chave) {
            return raiz.sucessor(chave);
        }

        private long predecessor(long chave) {
            return raiz.predecessor(chave);
        }

        private void imprimir(BufferedWriter saida) throws IOException {
            raiz.percorrer(new Impressao(saida, contagens));
            saida.write('\n');
        }
    }

    private static final class Impressao implements Visitante {
        private final BufferedWriter saida;
        private final TabelaDispersao<Ocorrencias> contagens;
        private boolean primeiro = true;

        private Impressao(BufferedWriter saida, TabelaDispersao<Ocorrencias> contagens) {
            this.saida = saida;
            this.contagens = contagens;
        }

        @Override
        public void visitar(long chave) throws IOException {
            long quantidade = contagens.buscar((int) chave).quantidade;
            String texto = Long.toString(chave);
            for (long repeticao = 0; repeticao < quantidade; repeticao++) {
                if (!primeiro) saida.write(", ");
                saida.write(texto);
                primeiro = false;
            }
        }
    }

    private static long lerChave(String texto) {
        long chave = Long.parseLong(texto);
        if (chave < 0 || chave > MAIOR_CHAVE) {
            throw new IllegalArgumentException("Chave fora do universo de 32 bits: " + texto);
        }
        return chave;
    }

    private static void escreverLinha(BufferedWriter saida, String texto) throws IOException {
        saida.write(texto);
        saida.write('\n');
    }

    private static void processar(BufferedReader entrada, BufferedWriter saida) throws IOException {
        Multiconjunto conjunto = new Multiconjunto();
        String linha;
        while ((linha = entrada.readLine()) != null) {
            StringTokenizer partes = new StringTokenizer(linha);
            if (!partes.hasMoreTokens()) continue;
            String operacao = partes.nextToken();
            switch (operacao) {
                case "INC":
                    conjunto.incluir(lerChave(partes.nextToken()));
                    break;
                case "REM":
                    conjunto.remover(lerChave(partes.nextToken()));
                    break;
                case "SUC":
                    long sucessor = conjunto.sucessor(lerChave(partes.nextToken()));
                    escreverLinha(saida, linha);
                    escreverLinha(saida, sucessor == AUSENTE ? "inf" : Long.toString(sucessor));
                    break;
                case "PRE":
                    long predecessor = conjunto.predecessor(lerChave(partes.nextToken()));
                    escreverLinha(saida, linha);
                    escreverLinha(saida, predecessor == AUSENTE ? "-inf" : Long.toString(predecessor));
                    break;
                case "IMP":
                    escreverLinha(saida, linha);
                    conjunto.imprimir(saida);
                    break;
                default:
                    throw new IllegalArgumentException("Operação desconhecida: " + operacao);
            }
        }
        saida.flush();
    }

    // O Makefile entrega o caminho do arquivo. Sem argumento, lê a entrada padrão.
    public static void main(String[] argumentos) throws IOException {
        try (BufferedReader entrada = argumentos.length == 0
                ? new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))
                : Files.newBufferedReader(Path.of(argumentos[0]), StandardCharsets.UTF_8)) {
            BufferedWriter saida = new BufferedWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8));
            processar(entrada, saida);
        }
    }
}
