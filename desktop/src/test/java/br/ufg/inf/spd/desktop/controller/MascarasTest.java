package br.ufg.inf.spd.desktop.controller;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class MascarasTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Test
    void decimalFicaComVirgulaESemZerosSobrando() {
        assertThat(Mascaras.normalizarDecimal("-16.680")).isEqualTo("-16,68");
        assertThat(Mascaras.normalizarDecimal(" 5,0 ")).isEqualTo("5");
        assertThat(Mascaras.normalizarDecimal("")).isEmpty();
    }

    @Test
    void decimalIncompletoFicaComoFoiDigitado() {
        assertThat(Mascaras.normalizarDecimal("-")).isEqualTo("-");
    }

    @Test
    void dataSemHoraComecaNaMeiaNoite() {
        assertThat(Mascaras.normalizarDataHora("25/12/2026", FUSO)).isEqualTo("25/12/2026 00:00:00");
    }

    @Test
    void dataSemSegundosGanhaSegundos() {
        assertThat(Mascaras.normalizarDataHora("25/12/2026 08:30", FUSO)).isEqualTo("25/12/2026 08:30:00");
    }

    @Test
    void dataInvalidaFicaComoFoiDigitada() {
        assertThat(Mascaras.normalizarDataHora("31/02/2026", FUSO)).isEqualTo("31/02/2026");
    }

    @Test
    void avisaCoordenadaForaDaFaixa() {
        assertThat(Mascaras.avisoDeFaixa("91", -90, 90)).isEqualTo("deve ficar entre -90 e 90");
        assertThat(Mascaras.avisoDeFaixa("-90,5", -90, 90)).isNotNull();
        assertThat(Mascaras.avisoDeFaixa("45,2", -90, 90)).isNull();
        assertThat(Mascaras.avisoDeFaixa("", -90, 90)).isNull();
        assertThat(Mascaras.avisoDeFaixa("-", -90, 90)).isNull();
    }

    @Test
    void avisaFimAntesDoInicio() {
        assertThat(Mascaras.avisoDePeriodo("02/01/2026 10:00", "01/01/2026 10:00", FUSO))
                .isEqualTo("não pode ser anterior ao início");
        assertThat(Mascaras.avisoDePeriodo("01/01/2026 10:00", "01/01/2026 10:00:00", FUSO)).isNull();
        assertThat(Mascaras.avisoDePeriodo("01/01/2026", "", FUSO)).isNull();
        assertThat(Mascaras.avisoDePeriodo("lixo", "01/01/2026", FUSO)).isNull();
    }
}
