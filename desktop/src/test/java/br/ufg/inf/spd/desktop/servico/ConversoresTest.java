package br.ufg.inf.spd.desktop.servico;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Fuso e separador decimal são sempre explícitos: o resultado não depende da máquina. */
@DisplayName("Conversores (texto das telas)")
class ConversoresTest {

    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    @Test
    @DisplayName("decimal aceita vírgula e ponto, com sinal")
    void decimalComVirgulaOuPonto() {
        assertThat(Conversores.decimal("-16,68")).isEqualTo(-16.68);
        assertThat(Conversores.decimal(" -49.25 ")).isEqualTo(-49.25);
        assertThat(Conversores.decimal("+0,5")).isEqualTo(0.5);
        assertThat(Conversores.decimal(",5")).isEqualTo(0.5);
    }

    @Test
    @DisplayName("decimal recusa texto, separador de milhar e notação científica")
    void decimalInvalido() {
        assertThatThrownBy(() -> Conversores.decimal("abc")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Conversores.decimal("1.000,5")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Conversores.decimal("1e3")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Conversores.decimal("NaN")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("decimal formatado com vírgula e sem zeros à direita")
    void decimalFormatado() {
        assertThat(Conversores.decimal(-16.680)).isEqualTo("-16,68");
        assertThat(Conversores.decimal(2.0)).isEqualTo("2");
        assertThat(Conversores.decimal((Double) null)).isEmpty();
    }

    @Test
    @DisplayName("data local de Brasília vira o instante UTC correspondente (-03:00)")
    void instanteNoFuso() {
        assertThat(Conversores.instante("30/11/2026 20:41:12", BRASILIA))
                .isEqualTo(Instant.parse("2026-11-30T23:41:12Z"));
        assertThat(Conversores.instante("30/11/2026 20:41", BRASILIA))
                .isEqualTo(Instant.parse("2026-11-30T23:41:00Z"));
        assertThat(Conversores.instante("30/11/2026 20:41:12", ZoneOffset.UTC))
                .isEqualTo(Instant.parse("2026-11-30T20:41:12Z"));
    }

    @Test
    @DisplayName("ida e volta pela tela preserva o instante")
    void idaEVolta() {
        Instant instante = Instant.parse("2026-12-01T02:10:05Z");
        assertThat(Conversores.instante(Conversores.instante(instante, BRASILIA), BRASILIA)).isEqualTo(instante);
        assertThat(Conversores.instante(instante, BRASILIA)).isEqualTo("30/11/2026 23:10:05");
    }

    @Test
    @DisplayName("data inexistente ou fora do formato é recusada")
    void dataInvalida() {
        assertThatThrownBy(() -> Conversores.instante("31/02/2026 10:00:00", BRASILIA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Conversores.instante("2026-11-30T20:41:12Z", BRASILIA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Validacao guarda o primeiro erro de cada campo")
    void validacaoAcumulaErros() {
        Validacao v = new Validacao(BRASILIA);
        assertThat(v.decimalObrigatorio("latitude", "")).isZero();
        v.faixa("latitude", 0.0, -90, 90);
        v.decimal("longitude", "x");
        v.instante("inicio", "ontem");
        v.faixa("confianca", 1.5, 0, 1);

        assertThat(v.erros()).containsOnlyKeys("latitude", "longitude", "inicio", "confianca");
        assertThat(v.erros().get("latitude")).isEqualTo("obrigatório");
        assertThat(v.erros().get("confianca")).isEqualTo("deve ficar entre 0 e 1");
        assertThatThrownBy(v::lancarSeHouver).isInstanceOf(ValidacaoException.class);
    }
}
