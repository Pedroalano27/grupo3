package br.ufg.inf.spd.comum.dados;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** Regras comuns dos construtores dos payloads. */
final class Datas {

    private Datas() {
    }

    /** Trunca em milissegundos; {@code null} continua {@code null}. */
    static Instant ms(Instant instante) {
        return instante == null ? null : instante.truncatedTo(ChronoUnit.MILLIS);
    }

    /** Exige id preenchido e as duas datas da raiz. */
    static void exigirRaiz(String id, Instant criadoEm, Instant atualizadoEm) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id obrigatório");
        }
        Objects.requireNonNull(criadoEm, "criadoEm");
        Objects.requireNonNull(atualizadoEm, "atualizadoEm");
    }
}
