package br.ufg.inf.spd.comum.mensagem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CrudOperationCodec")
class CrudOperationCodecTest {

    private static final String ID = "3f2a8c1e-0000-4000-8000-000000000001";
    private static final Instant INSTANTE = Instant.parse("2026-11-25T23:10:00.123Z");

    @Test
    @DisplayName("ida e volta preserva todos os campos")
    void idaEVolta() {
        CrudOperation original = new CrudOperation(
                "Pesquisador", OperationType.UPDATE, Source.BD1, ID, "{\"nome\":\"Ana\"}", INSTANTE);

        CrudOperation lida = CrudOperationCodec.fromJson(CrudOperationCodec.toJson(original));

        assertThat(lida).isEqualTo(original);
    }

    @Test
    @DisplayName("gera os campos do tutorial com enums por nome e data ISO-8601")
    void formatoDoJson() {
        CrudOperation op = new CrudOperation("Pesquisador", OperationType.CREATE, Source.BD2, ID, "{}", INSTANTE);

        String json = CrudOperationCodec.toJson(op);

        assertThat(json)
                .contains("\"entity\":\"Pesquisador\"")
                .contains("\"operation\":\"CREATE\"")
                .contains("\"source\":\"BD2\"")
                .contains("\"entityId\":\"" + ID + "\"")
                .contains("\"data\":\"{}\"")
                .contains("\"timestamp\":\"2026-11-25T23:10:00.123Z\"");
    }

    @Test
    @DisplayName("DELETE sem data é aceito")
    void deleteSemData() {
        String json = """
                {"entity":"Pesquisador","operation":"DELETE","source":"BD1",
                 "entityId":"%s","timestamp":"2026-11-25T23:10:00Z"}
                """.formatted(ID);

        CrudOperation op = CrudOperationCodec.fromJson(json);

        assertThat(op.operation()).isEqualTo(OperationType.DELETE);
        assertThat(op.data()).isNull();
    }

    @Test
    @DisplayName("campos extras são ignorados")
    void camposExtrasIgnorados() {
        String json = """
                {"id":1,"entity":"Pesquisador","operation":"DELETE","source":"BD1",
                 "entityId":"%s","timestamp":"2026-11-25T23:10:00Z","versao":3}
                """.formatted(ID);

        assertThat(CrudOperationCodec.fromJson(json).entityId()).isEqualTo(ID);
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @ValueSource(strings = {
            "",
            "   ",
            "null",
            "isto não é json",
            "[1, 2, 3]",
            "{\"entity\":\"Pesquisador\"}",
            "{\"entity\":\"Pesquisador\",\"operation\":\"READ\",\"source\":\"BD1\",\"entityId\":\"x\",\"timestamp\":\"2026-11-25T23:10:00Z\"}",
            "{\"entity\":\"Pesquisador\",\"operation\":\"DELETE\",\"source\":\"BD9\",\"entityId\":\"x\",\"timestamp\":\"2026-11-25T23:10:00Z\"}",
            "{\"entity\":\"Pesquisador\",\"operation\":\"DELETE\",\"source\":\"BD1\",\"entityId\":\"x\",\"timestamp\":\"ontem\"}",
            "{\"entity\":\"Pesquisador\",\"operation\":\"CREATE\",\"source\":\"BD1\",\"entityId\":\"x\",\"timestamp\":\"2026-11-25T23:10:00Z\"}"
    })
    @DisplayName("rejeita mensagens inválidas com InvalidMessageException")
    void rejeitaMensagensInvalidas(String json) {
        assertThatThrownBy(() -> CrudOperationCodec.fromJson(json))
                .isInstanceOf(InvalidMessageException.class);
    }

    @Test
    @DisplayName("rejeita texto nulo")
    void rejeitaNulo() {
        assertThatThrownBy(() -> CrudOperationCodec.fromJson(null))
                .isInstanceOf(InvalidMessageException.class);
    }

    @Test
    @DisplayName("data de entidade com Instant faz ida e volta")
    void dataComInstant() {
        Exemplo exemplo = new Exemplo("GO-01", -16.68, INSTANTE);

        String data = CrudOperationCodec.dataToJson(exemplo);
        Exemplo lido = CrudOperationCodec.dataFromJson(data, Exemplo.class);

        assertThat(data).contains("\"criadoEm\":\"2026-11-25T23:10:00.123Z\"");
        assertThat(lido).isEqualTo(exemplo);
    }

    @Test
    @DisplayName("data inválido gera InvalidMessageException")
    void dataInvalido() {
        assertThatThrownBy(() -> CrudOperationCodec.dataFromJson("{\"latitude\":\"sul\"}", Exemplo.class))
                .isInstanceOf(InvalidMessageException.class)
                .hasMessageContaining("Exemplo");
    }

    /** Entidade mínima para testar o campo data. */
    record Exemplo(String codigo, double latitude, Instant criadoEm) {
    }
}
