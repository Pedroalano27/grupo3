package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import br.ufg.inf.spd.comum.mensagem.Source;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** Testa o tratamento das mensagens sem precisar de Redis. */
@DisplayName("RedisListenerServer (sem Redis)")
class RedisListenerServerTest {

    private final List<CrudOperation> recebidas = new ArrayList<>();
    private final RedisListenerServer servidor =
            new RedisListenerServer("redis://localhost:1", "crud-channel", recebidas::add);

    @Test
    @DisplayName("mensagem válida chega ao processador")
    void mensagemValida() {
        CrudOperation op = CrudOperation.create("Pesquisador", Source.BD1, "id-1", "{\"nome\":\"Ana\"}");

        servidor.tratarMensagem(CrudOperationCodec.toJson(op));

        assertThat(recebidas).containsExactly(op);
        assertThat(servidor.getProcessadas()).isEqualTo(1);
        assertThat(servidor.getRejeitadas()).isZero();
    }

    @Test
    @DisplayName("mensagem inválida é descartada e contada, sem exceção")
    void mensagemInvalida() {
        assertThatCode(() -> {
            servidor.tratarMensagem("não é json");
            servidor.tratarMensagem("{\"entity\":\"Pesquisador\",\"operation\":\"READ\"}");
            servidor.tratarMensagem("");
        }).doesNotThrowAnyException();

        assertThat(recebidas).isEmpty();
        assertThat(servidor.getRejeitadas()).isEqualTo(3);
    }

    @Test
    @DisplayName("falha no processador é contada e não interrompe as próximas mensagens")
    void falhaNoProcessador() {
        List<String> ok = new ArrayList<>();
        RedisListenerServer comFalha = new RedisListenerServer("redis://localhost:1", "crud-channel", op -> {
            if (op.entityId().equals("ruim")) {
                throw new IllegalStateException("MongoDB fora do ar");
            }
            ok.add(op.entityId());
        });

        comFalha.tratarMensagem(CrudOperationCodec.toJson(CrudOperation.delete("Pesquisador", Source.BD1, "ruim")));
        comFalha.tratarMensagem(CrudOperationCodec.toJson(CrudOperation.delete("Pesquisador", Source.BD1, "bom")));

        assertThat(ok).containsExactly("bom");
        assertThat(comFalha.getFalhas()).isEqualTo(1);
        assertThat(comFalha.getProcessadas()).isEqualTo(1);
    }

    @Test
    @DisplayName("antes de start não está rodando, e close sem start não falha")
    void cicloDeVida() {
        assertThat(servidor.isRunning()).isFalse();
        assertThatCode(servidor::close).doesNotThrowAnyException();
        assertThatCode(servidor::close).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("ProcessadorDeLog aceita qualquer operação válida")
    void processadorDeLog() {
        assertThatCode(() -> new ProcessadorDeLog().processar(CrudOperation.delete("Pesquisador", Source.BD2, "id")))
                .doesNotThrowAnyException();
    }
}
