package br.ufg.inf.spd.comum.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Normalizacao")
class NormalizacaoTest {

    @Test
    @DisplayName("e-mail: tira espaços das pontas e passa para minúsculas")
    void email() {
        assertThat(Normalizacao.email("  Ana.Souza@UFG.BR ")).isEqualTo("ana.souza@ufg.br");
        assertThat(Normalizacao.email(null)).isNull();
    }

    @Test
    @DisplayName("código: tira espaços das pontas e passa para maiúsculas, sem depender do idioma do sistema")
    void codigo() {
        assertThat(Normalizacao.codigo(" at-2026-0001 ")).isEqualTo("AT-2026-0001");
        // em turco, "i".toUpperCase() daria "İ"; com Locale.ROOT fica "I"
        assertThat(Normalizacao.codigo("go-iii")).isEqualTo("GO-III");
        assertThat(Normalizacao.codigo(null)).isNull();
    }
}
