package br.ufg.inf.spd.api.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Leitura dos parâmetros de consulta (da URL) que os controladores recebem num mapa: na
 * listagem ({@link ControladorCrud#listar(Map)}) e nas buscas próprias, como
 * {@code /proximas}.
 *
 * <p>Um valor que não pode ser convertido gera {@link ParametroInvalidoException} (400). Um
 * parâmetro ausente ou em branco devolve {@code null}, exceto em
 * {@link #numeroObrigatorio}, que também dá 400 nesse caso.</p>
 * <pre>{@code
 * Filtros.aceitar(filtros, Set.of("status", "de", "ate"));
 * StatusEvento status = Filtros.enumeracao(filtros, "status", StatusEvento.class);
 * Instant de = Filtros.instante(filtros, "de");
 * }</pre>
 */
public final class Filtros {

    private Filtros() {
    }

    /**
     * Recusa parâmetros que o recurso não conhece, para um erro de digitação não virar uma
     * listagem sem filtro.
     *
     * @param filtros parâmetros recebidos
     * @param aceitos nomes aceitos pelo recurso
     * @throws ParametroInvalidoException se vier algum nome fora de {@code aceitos}
     */
    public static void aceitar(Map<String, String> filtros, Set<String> aceitos) {
        Set<String> desconhecidos = new TreeSet<>(filtros.keySet());
        desconhecidos.removeAll(aceitos);
        if (!desconhecidos.isEmpty()) {
            String nome = desconhecidos.iterator().next();
            String permitidos = aceitos.isEmpty() ? "nenhum" : String.join(", ", new TreeSet<>(aceitos));
            throw new ParametroInvalidoException(nome,
                    "Parâmetro não aceito: " + String.join(", ", desconhecidos) + ". Aceitos: " + permitidos + ".");
        }
    }

    /**
     * Lê um texto.
     *
     * @param filtros parâmetros recebidos
     * @param nome    nome do parâmetro
     * @return o valor sem espaços nas pontas, ou {@code null}
     */
    public static String texto(Map<String, String> filtros, String nome) {
        String valor = filtros.get(nome);
        return valor == null || valor.isBlank() ? null : valor.strip();
    }

    /**
     * Lê o nome de uma constante de enumeração, sem diferenciar maiúsculas de minúsculas.
     *
     * @param filtros parâmetros recebidos
     * @param nome    nome do parâmetro
     * @param tipo    enumeração esperada
     * @param <E>     tipo da enumeração
     * @return a constante, ou {@code null}
     * @throws ParametroInvalidoException se o valor não for uma constante de {@code tipo}
     */
    public static <E extends Enum<E>> E enumeracao(Map<String, String> filtros, String nome, Class<E> tipo) {
        String valor = texto(filtros, nome);
        if (valor == null) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, valor.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ParametroInvalidoException(nome, "Valor inválido para " + nome + ": " + valor
                    + ". Use um destes: " + Arrays.toString(tipo.getEnumConstants()) + ".");
        }
    }

    /**
     * Lê um instante no formato ISO-8601 em UTC, por exemplo {@code 2026-11-30T23:41:12Z}.
     *
     * @param filtros parâmetros recebidos
     * @param nome    nome do parâmetro
     * @return o instante, ou {@code null}
     * @throws ParametroInvalidoException se o valor não estiver no formato
     */
    public static Instant instante(Map<String, String> filtros, String nome) {
        String valor = texto(filtros, nome);
        if (valor == null) {
            return null;
        }
        try {
            return Instant.parse(valor);
        } catch (DateTimeParseException e) {
            throw new ParametroInvalidoException(nome, "Data inválida em " + nome + ": " + valor
                    + ". Use ISO-8601 em UTC, por exemplo 2026-11-30T23:41:12Z.");
        }
    }

    /**
     * Lê um número que precisa vir e ficar dentro de uma faixa. Diferente dos outros métodos,
     * não devolve {@code null}: a ausência também é erro.
     *
     * @param filtros parâmetros recebidos
     * @param nome    nome do parâmetro
     * @param minimo  menor valor aceito
     * @param maximo  maior valor aceito
     * @return o número
     * @throws ParametroInvalidoException se faltar, não for número ou ficar fora da faixa
     */
    public static double numeroObrigatorio(Map<String, String> filtros, String nome, double minimo, double maximo) {
        String valor = texto(filtros, nome);
        if (valor == null) {
            throw new ParametroInvalidoException(nome, "Parâmetro obrigatório: " + nome + ".");
        }
        double numero;
        try {
            numero = Double.parseDouble(valor);
        } catch (NumberFormatException e) {
            throw new ParametroInvalidoException(nome, "Número inválido em " + nome + ": " + valor + ".");
        }
        if (Double.isNaN(numero) || numero < minimo || numero > maximo) {
            throw new ParametroInvalidoException(nome, nome + " deve ficar entre " + simples(minimo)
                    + " e " + simples(maximo) + ": " + valor + ".");
        }
        return numero;
    }

    /**
     * Confere se o período não está invertido.
     *
     * @param de  início do período, ou {@code null}
     * @param ate fim do período, ou {@code null}
     * @throws ParametroInvalidoException se {@code ate} for anterior a {@code de}
     */
    public static void conferirPeriodo(Instant de, Instant ate) {
        if (de != null && ate != null && ate.isBefore(de)) {
            throw new ParametroInvalidoException("ate", "O fim do período (ate) é anterior ao início (de).");
        }
    }

    /** Escreve o número sem casas decimais inúteis: 2000.0 vira "2000", -90.0 vira "-90". */
    private static String simples(double numero) {
        return BigDecimal.valueOf(numero).stripTrailingZeros().toPlainString();
    }
}
