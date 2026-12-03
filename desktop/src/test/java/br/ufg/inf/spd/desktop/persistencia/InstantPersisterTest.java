package br.ufg.inf.spd.desktop.persistencia;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("InstantPersister")
class InstantPersisterTest {

    @Test
    @DisplayName("formata em UTC com milissegundos e largura fixa")
    void formata() {
        assertThat(InstantPersister.formatar(Instant.parse("2026-11-25T23:10:00Z")))
                .isEqualTo("2026-11-25T23:10:00.000Z");
        assertThat(InstantPersister.formatar(Instant.parse("2026-01-02T03:04:05.678999Z")))
                .isEqualTo("2026-01-02T03:04:05.678Z");
        assertThat(InstantPersister.formatar(null)).isNull();
    }

    @Test
    @DisplayName("lê ISO-8601 com ou sem fração de segundo")
    void interpreta() {
        assertThat(InstantPersister.interpretar("2026-11-25T23:10:00.123Z"))
                .isEqualTo(Instant.parse("2026-11-25T23:10:00.123Z"));
        assertThat(InstantPersister.interpretar("2026-11-25T23:10:00Z"))
                .isEqualTo(Instant.parse("2026-11-25T23:10:00Z"));
        assertThat(InstantPersister.interpretar(null)).isNull();
    }

    @Test
    @DisplayName("ordem alfabética do texto é a ordem cronológica")
    void ordenacao() {
        List<Instant> instantes = List.of(
                Instant.parse("2026-11-25T23:10:00Z"),
                Instant.parse("2026-11-25T23:10:00.5Z"),
                Instant.parse("2026-11-25T23:09:59.999Z"),
                Instant.parse("2025-12-31T23:59:59Z"));

        List<Instant> pelaOrdemDoTexto = instantes.stream()
                .sorted((a, b) -> InstantPersister.formatar(a).compareTo(InstantPersister.formatar(b)))
                .toList();

        assertThat(pelaOrdemDoTexto).isEqualTo(instantes.stream().sorted().toList());
    }

    @Test
    @DisplayName("texto inválido gera erro de leitura")
    void textoInvalido() {
        assertThatThrownBy(() -> InstantPersister.interpretar("ontem"))
                .isInstanceOf(java.time.format.DateTimeParseException.class);
    }

    @Test
    @DisplayName("o ORMLite encontra a instância única")
    void singleton() {
        assertThat(InstantPersister.getSingleton()).isSameAs(InstantPersister.getSingleton());
        assertThat(Stream.of(InstantPersister.getSingleton().getAssociatedClasses()))
                .containsExactly(Instant.class);
    }
}
