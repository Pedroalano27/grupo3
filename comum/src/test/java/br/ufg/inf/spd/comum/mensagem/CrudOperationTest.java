package br.ufg.inf.spd.comum.mensagem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CrudOperation")
class CrudOperationTest {

    private static final String ID = "3f2a8c1e-0000-4000-8000-000000000001";

    @Test
    @DisplayName("create preenche a operação e o instante atual")
    void createPreencheCampos() {
        Instant antes = Instant.now();

        CrudOperation op = CrudOperation.create("Pesquisador", Source.BD1, ID, "{\"nome\":\"Ana\"}");

        assertThat(op.entity()).isEqualTo("Pesquisador");
        assertThat(op.operation()).isEqualTo(OperationType.CREATE);
        assertThat(op.source()).isEqualTo(Source.BD1);
        assertThat(op.entityId()).isEqualTo(ID);
        assertThat(op.data()).isEqualTo("{\"nome\":\"Ana\"}");
        assertThat(op.timestamp()).isBetween(antes, Instant.now());
    }

    @Test
    @DisplayName("update usa a operação UPDATE")
    void updateUsaOperacaoUpdate() {
        CrudOperation op = CrudOperation.update("Pesquisador", Source.BD2, ID, "{}");

        assertThat(op.operation()).isEqualTo(OperationType.UPDATE);
        assertThat(op.source()).isEqualTo(Source.BD2);
    }

    @Test
    @DisplayName("delete não exige data")
    void deleteNaoExigeData() {
        CrudOperation op = CrudOperation.delete("Pesquisador", Source.BD1, ID);

        assertThat(op.operation()).isEqualTo(OperationType.DELETE);
        assertThat(op.data()).isNull();
    }

    @ParameterizedTest(name = "entity = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("rejeita entity ausente ou em branco")
    void rejeitaEntityInvalida(String entity) {
        assertThatThrownBy(() -> CrudOperation.create(entity, Source.BD1, ID, "{}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("entity");
    }

    @Test
    @DisplayName("rejeita entityId ausente")
    void rejeitaEntityIdAusente() {
        assertThatThrownBy(() -> CrudOperation.delete("Pesquisador", Source.BD1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("entityId");
    }

    @Test
    @DisplayName("rejeita operation e source ausentes")
    void rejeitaEnumsAusentes() {
        Instant agora = Instant.now();

        assertThatThrownBy(() -> new CrudOperation("Pesquisador", null, Source.BD1, ID, "{}", agora))
                .hasMessageContaining("operation");
        assertThatThrownBy(() -> new CrudOperation("Pesquisador", OperationType.CREATE, null, ID, "{}", agora))
                .hasMessageContaining("source");
    }

    @Test
    @DisplayName("CREATE e UPDATE exigem data")
    void createEUpdateExigemData() {
        assertThatThrownBy(() -> CrudOperation.create("Pesquisador", Source.BD1, ID, null))
                .hasMessageContaining("data");
        assertThatThrownBy(() -> CrudOperation.update("Pesquisador", Source.BD1, ID, " "))
                .hasMessageContaining("data");
    }

    @Test
    @DisplayName("rejeita timestamp ausente")
    void rejeitaTimestampAusente() {
        assertThatThrownBy(() -> new CrudOperation("Pesquisador", OperationType.DELETE, Source.BD1, ID, null, null))
                .hasMessageContaining("timestamp");
    }

    @Test
    @DisplayName("duas operações com os mesmos campos são iguais")
    void igualdadePorValor() {
        Instant instante = Instant.parse("2026-11-25T12:00:00Z");
        CrudOperation a = new CrudOperation("Pesquisador", OperationType.DELETE, Source.BD1, ID, null, instante);
        CrudOperation b = new CrudOperation("Pesquisador", OperationType.DELETE, Source.BD1, ID, null, instante);

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
    }

    @Test
    @DisplayName("resumo traz operação, entidade, id e origem")
    void resumo() {
        CrudOperation op = CrudOperation.delete("Pesquisador", Source.BD2, ID);

        assertThat(op.resumo()).isEqualTo("DELETE Pesquisador " + ID + " (BD2)");
    }

    @Test
    @DisplayName("Source.oposta aponta para o outro banco")
    void sourceOposta() {
        assertThat(Source.BD1.oposta()).isEqualTo(Source.BD2);
        assertThat(Source.BD2.oposta()).isEqualTo(Source.BD1);
        assertThat(Source.BD1.descricao()).contains("SQLite");
        assertThat(Source.BD2.descricao()).contains("MongoDB");
    }
}
