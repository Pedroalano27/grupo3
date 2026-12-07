package br.ufg.inf.spd.integrador;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Configuração lida pelo {@link Main}. */
@DisplayName("Main: intervalo da reconciliação")
class MainTest {

    @Test
    @DisplayName("sem valor, 5 min; 0 roda só na partida; inválido ou negativo volta ao padrão")
    void intervalo() {
        assertThat(Main.intervaloDaReconciliacao((String) null)).isEqualTo(Duration.ofMinutes(5));
        assertThat(Main.intervaloDaReconciliacao(" ")).isEqualTo(Duration.ofMinutes(5));
        assertThat(Main.intervaloDaReconciliacao("15")).isEqualTo(Duration.ofMinutes(15));
        assertThat(Main.intervaloDaReconciliacao(" 0 ")).isEqualTo(Duration.ZERO);
        assertThat(Main.intervaloDaReconciliacao("-1")).isEqualTo(Duration.ofMinutes(5));
        assertThat(Main.intervaloDaReconciliacao("cinco")).isEqualTo(Duration.ofMinutes(5));
    }
}
