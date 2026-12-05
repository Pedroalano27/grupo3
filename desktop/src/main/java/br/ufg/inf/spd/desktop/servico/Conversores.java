package br.ufg.inf.spd.desktop.servico;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

/**
 * Conversão entre o texto das telas e os tipos das entidades.
 *
 * <p>O fuso é sempre explícito: as datas são digitadas no horário local e gravadas em UTC.
 * Os decimais aceitam vírgula ou ponto e são formatados com vírgula, sem depender do
 * {@link Locale} padrão da máquina.</p>
 */
public final class Conversores {

    /** Formato das datas nas telas. */
    public static final String FORMATO_DATA_HORA = "dd/MM/aaaa HH:mm:ss";

    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATA_HORA_SEM_SEGUNDOS =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);

    private Conversores() {
    }

    /**
     * @param texto texto digitado
     * @return se está nulo ou só com espaços
     */
    public static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }

    /**
     * Lê um decimal com vírgula ou ponto.
     *
     * @param texto texto digitado, por exemplo {@code -16,68}
     * @return o número
     * @throws IllegalArgumentException se não for um número finito
     */
    public static double decimal(String texto) {
        String limpo = texto.strip().replace(',', '.');
        if (!limpo.matches("[-+]?\\d+(\\.\\d+)?|[-+]?\\.\\d+")) {
            throw new IllegalArgumentException("número inválido: " + texto);
        }
        return Double.parseDouble(limpo);
    }

    /**
     * Formata um decimal com vírgula, sem zeros à direita.
     *
     * @param numero número, possivelmente nulo
     * @return o texto, ou vazio
     */
    public static String decimal(Double numero) {
        if (numero == null) {
            return "";
        }
        String texto = java.math.BigDecimal.valueOf(numero).stripTrailingZeros().toPlainString();
        return texto.replace('.', ',');
    }

    /**
     * Lê data e hora local ({@code dd/MM/aaaa HH:mm:ss}, segundos opcionais).
     *
     * @param texto texto digitado
     * @param fuso  fuso do horário digitado
     * @return o instante em UTC
     * @throws IllegalArgumentException se o texto não estiver no formato
     */
    public static Instant instante(String texto, ZoneId fuso) {
        String limpo = texto.strip();
        try {
            return LocalDateTime.parse(limpo, DATA_HORA).atZone(fuso).toInstant();
        } catch (DateTimeParseException comSegundos) {
            try {
                return LocalDateTime.parse(limpo, DATA_HORA_SEM_SEGUNDOS).atZone(fuso).toInstant();
            } catch (DateTimeParseException semSegundos) {
                throw new IllegalArgumentException("data inválida: " + texto, semSegundos);
            }
        }
    }

    /**
     * Formata um instante no horário local.
     *
     * @param instante instante, possivelmente nulo
     * @param fuso     fuso de exibição
     * @return o texto, ou vazio
     */
    public static String instante(Instant instante, ZoneId fuso) {
        return instante == null ? "" : DATA_HORA.format(instante.atZone(fuso));
    }
}
