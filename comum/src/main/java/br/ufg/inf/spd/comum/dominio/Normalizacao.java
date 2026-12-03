package br.ufg.inf.spd.comum.dominio;

import java.util.Locale;

/**
 * Normalização dos campos únicos do domínio, igual nos dois bancos.
 *
 * <p>O índice único do SQLite e o do MongoDB comparam texto exatamente. Sem normalizar,
 * {@code Ana@UFG.br} e {@code ana@ufg.br} seriam pesquisadores diferentes num banco e
 * poderiam colidir no outro depois da sincronização. As duas aplicações chamam estes métodos
 * nos {@code set} dos campos únicos, então o valor gravado é sempre o mesmo.</p>
 */
public final class Normalizacao {

    private Normalizacao() {
    }

    /**
     * Normaliza um e-mail: sem espaços nas pontas e em minúsculas.
     *
     * @param email e-mail digitado (pode ser nulo)
     * @return e-mail normalizado, ou nulo
     */
    public static String email(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * Normaliza um código (de estação ou de evento): sem espaços nas pontas e em maiúsculas.
     *
     * @param codigo código digitado (pode ser nulo)
     * @return código normalizado, ou nulo
     */
    public static String codigo(String codigo) {
        return codigo == null ? null : codigo.strip().toUpperCase(Locale.ROOT);
    }
}
