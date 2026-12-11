package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import br.ufg.inf.spd.desktop.modelo.Evento;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

class EventoControllerTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private static Evento evento(ClassificacaoEvento classificacao, StatusEvento status, String inicioUtc) {
        Evento e = new Evento();
        e.setClassificacao(classificacao);
        e.setStatus(status);
        e.setInicio(inicioUtc == null ? null : Instant.parse(inicioUtc));
        return e;
    }

    @Test
    void semCriteriosAceitaTodos() {
        Predicate<Evento> filtro = EventoController.filtro(null, null, null, null, FUSO);

        assertThat(filtro.test(evento(null, null, null))).isTrue();
    }

    @Test
    void filtraPorClassificacaoESituacao() {
        ClassificacaoEvento classificacao = ClassificacaoEvento.values()[0];
        ClassificacaoEvento outra = ClassificacaoEvento.values()[1];
        Predicate<Evento> filtro = EventoController.filtro(classificacao, StatusEvento.ABERTO, null, null, FUSO);

        assertThat(filtro.test(evento(classificacao, StatusEvento.ABERTO, "2026-01-10T12:00:00Z"))).isTrue();
        assertThat(filtro.test(evento(outra, StatusEvento.ABERTO, "2026-01-10T12:00:00Z"))).isFalse();
        assertThat(filtro.test(evento(classificacao, StatusEvento.CONFIRMADO, "2026-01-10T12:00:00Z"))).isFalse();
    }

    @Test
    void periodoUsaODiaNoFusoLocal() {
        LocalDate dia = LocalDate.of(2026, 1, 10);

        // 01:00 UTC ainda é dia 9 em São Paulo (UTC-3)
        assertThat(EventoController.noPeriodo(Instant.parse("2026-01-10T01:00:00Z"), dia, dia, FUSO)).isFalse();
        assertThat(EventoController.noPeriodo(Instant.parse("2026-01-10T12:00:00Z"), dia, dia, FUSO)).isTrue();
    }

    @Test
    void periodoAbertoEmUmDosLados() {
        Instant inicio = Instant.parse("2026-01-10T12:00:00Z");

        assertThat(EventoController.noPeriodo(inicio, LocalDate.of(2026, 1, 11), null, FUSO)).isFalse();
        assertThat(EventoController.noPeriodo(inicio, LocalDate.of(2026, 1, 10), null, FUSO)).isTrue();
        assertThat(EventoController.noPeriodo(inicio, null, LocalDate.of(2026, 1, 9), FUSO)).isFalse();
    }

    @Test
    void eventoSemInicioSaiQuandoHaFiltroDePeriodo() {
        assertThat(EventoController.noPeriodo(null, LocalDate.of(2026, 1, 1), null, FUSO)).isFalse();
        assertThat(EventoController.noPeriodo(null, null, null, FUSO)).isTrue();
    }
}
