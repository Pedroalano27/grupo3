package br.ufg.inf.spd.api.persistencia;

import br.ufg.inf.spd.api.exemplo.DocumentoExemplo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GeradorDeId e DocumentoBase")
class GeradorDeIdTest {

    private final GeradorDeId gerador = new GeradorDeId();

    @ParameterizedTest(name = "id = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("gera UUID quando o id está vazio")
    void geraUuid(String idInicial) {
        DocumentoExemplo documento = new DocumentoExemplo("Mesa", 1);
        documento.setId(idInicial);

        gerador.onBeforeConvert(documento, "exemplos");

        assertThat(UUID.fromString(documento.getId())).isNotNull();
    }

    @Test
    @DisplayName("mantém o id já preenchido")
    void mantemId() {
        DocumentoExemplo documento = new DocumentoExemplo("Mesa", 1);
        documento.setId("uuid-do-sqlite");

        assertThat(gerador.onBeforeConvert(documento, "exemplos").getId()).isEqualTo("uuid-do-sqlite");
    }

    @Test
    @DisplayName("documentos da mesma classe e mesmo id são iguais")
    void igualdade() {
        DocumentoExemplo a = new DocumentoExemplo("A", 1);
        a.setId("x");
        DocumentoExemplo b = new DocumentoExemplo("B", 2);
        b.setId("x");
        DocumentoExemplo semId = new DocumentoExemplo("A", 1);

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        assertThat(semId).isNotEqualTo(new DocumentoExemplo("A", 1)).isEqualTo(semId);
        assertThat(a).hasToString("DocumentoExemplo[id=x, versao=null]");
    }
}
