package br.ufg.inf.spd.desktop.controller;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class ControladorCrudFxTest {

    @Test
    void buscaSemDiferenciarMaiusculasEmTodasAsColunas() {
        List<Function<String, Object>> valores = List.of(
                registro -> registro,
                registro -> "Estação " + registro);

        assertThat(ControladorCrudFx.correspondeBusca("cam-01", "CAM", valores)).isTrue();
        assertThat(ControladorCrudFx.correspondeBusca("cam-01", "ESTAÇÃO", valores)).isTrue();
        assertThat(ControladorCrudFx.correspondeBusca("cam-01", "xyz", valores)).isFalse();
    }

    @Test
    void buscaVaziaMantemTodosOsRegistros() {
        assertThat(ControladorCrudFx.correspondeBusca("cam-01", "   ", List.of())).isTrue();
    }

    @Test
    void formataContagemDaBusca() {
        assertThat(ControladorCrudFx.formatarContagemBusca(0, 0)).isEqualTo("Nenhum registro");
        assertThat(ControladorCrudFx.formatarContagemBusca(15, 15)).isEqualTo("Todos os 15 registros");
        assertThat(ControladorCrudFx.formatarContagemBusca(15, 3)).isEqualTo("3 de 15 registros");
    }

    @Test
    void ordenaPeloValorEmVezDoTexto() {
        Instant antes = Instant.parse("2026-01-31T10:00:00Z");
        Instant depois = Instant.parse("2026-02-01T10:00:00Z");

        // como texto dd/MM/aaaa, "31/01" ficaria depois de "01/02"
        assertThat(ControladorCrudFx.comparar(antes, depois)).isNegative();
        assertThat(ControladorCrudFx.comparar(9.5, 10.0)).isNegative();
        assertThat(ControladorCrudFx.comparar("abc", "ABD")).isNegative();
    }

    @Test
    void valoresVaziosVemPrimeiroNaOrdenacao() {
        assertThat(ControladorCrudFx.comparar(null, 1.0)).isNegative();
        assertThat(ControladorCrudFx.comparar(1.0, null)).isPositive();
        assertThat(ControladorCrudFx.comparar(null, null)).isZero();
    }
}
