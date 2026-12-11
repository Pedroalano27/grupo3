package br.ufg.inf.spd.desktop.controller;

import org.junit.jupiter.api.Test;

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
}
