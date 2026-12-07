package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import br.ufg.inf.spd.comum.mensagem.InvalidMessageException;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** O laço do integrador com uma fila em memória e um relógio que o teste avança. */
@DisplayName("Integrador: thread única, reprocessamento e crud-dlq")
class IntegradorTest {

    /** Relógio que só anda quando o teste manda. */
    static final class Relogio extends Clock {
        Instant agora = Instant.parse("2026-12-04T20:00:00Z");

        void avancar(Duration tempo) {
            agora = agora.plus(tempo);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    private final Relogio relogio = new Relogio();
    private final ReprocessamentoEmMemoria fila = new ReprocessamentoEmMemoria();
    /** Falhas que o aplicador falso lança, uma por chamada; vazio = sucesso. */
    private final Deque<RuntimeException> falhas = new ArrayDeque<>();
    private Integrador integrador = new Integrador(op -> {
        RuntimeException falha = falhas.poll();
        if (falha != null) {
            throw falha;
        }
    }, fila, relogio);

    private final CrudOperation operacao = Raiz.operacao(OperationType.CREATE, Source.BD2, Exemplos.camera());
    private final String mensagem = CrudOperationCodec.toJson(operacao);

    @AfterEach
    void fechar() {
        integrador.close();
    }

    private static RuntimeException sqlite(SQLiteErrorCode codigo, String texto) {
        return new PersistenciaException("falha ao gravar", new SQLiteException(texto, codigo));
    }

    @Test
    @DisplayName("chave estrangeira: reagenda em 1 s e aplica quando a referência chega")
    void referenciaQueChegaDepois() {
        falhas.add(sqlite(SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY, "FOREIGN KEY constraint failed"));

        integrador.tentar(mensagem, operacao, 0, false);
        assertThat(fila.tentativas(mensagem)).isEqualTo(1);
        assertThat(fila.fila.get(mensagem).quando()).isEqualTo(relogio.agora.plusSeconds(1));

        integrador.reprocessarVencidas();
        assertThat(fila.fila).as("ainda não venceu").containsKey(mensagem);

        relogio.avancar(Duration.ofSeconds(1));
        integrador.reprocessarVencidas();
        assertThat(fila.fila).isEmpty();
        assertThat(fila.dlq).isEmpty();
        assertThat(integrador.getAplicadas()).isEqualTo(1);
    }

    @Test
    @DisplayName("falha temporária que não se resolve vai para a crud-dlq na 8ª tentativa")
    void temporariaEsgota() {
        for (int i = 0; i < Integrador.MAX_TENTATIVAS; i++) {
            falhas.add(sqlite(SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY, "FOREIGN KEY constraint failed"));
        }

        integrador.tentar(mensagem, operacao, 0, false);
        for (int i = 1; i < Integrador.MAX_TENTATIVAS; i++) {
            relogio.avancar(Integrador.ESPERA_MAXIMA);
            integrador.reprocessarVencidas();
        }

        assertThat(fila.fila).isEmpty();
        assertThat(fila.dlq).singleElement().asString().contains("| 8 |").contains("FOREIGN KEY");
    }

    @Test
    @DisplayName("valor único repetido e mensagem inválida vão direto para a crud-dlq")
    void definitivas() {
        falhas.add(sqlite(SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE, "UNIQUE constraint failed: pesquisador.email"));
        falhas.add(new InvalidMessageException("entityId diferente do id do data"));

        integrador.tentar(mensagem, operacao, 0, false);
        integrador.tentar(mensagem + " ", operacao, 0, false);

        assertThat(fila.fila).isEmpty();
        assertThat(fila.dlq).hasSize(2);
        assertThat(fila.dlq.get(0)).contains("| 1 |").contains("UNIQUE");
    }

    @Test
    @DisplayName("banco ocupado ou fora do ar: tenta sem limite, com espera de no máximo 60 s")
    void indisponivel() {
        for (int i = 0; i < 20; i++) {
            falhas.add(sqlite(SQLiteErrorCode.SQLITE_BUSY, "database is locked"));
        }

        integrador.tentar(mensagem, operacao, 0, false);
        for (int i = 1; i < 20; i++) {
            relogio.avancar(Integrador.ESPERA_MAXIMA);
            integrador.reprocessarVencidas();
        }

        assertThat(fila.dlq).isEmpty();
        assertThat(fila.tentativas(mensagem)).isEqualTo(20);
        assertThat(fila.fila.get(mensagem).quando()).isEqualTo(relogio.agora.plus(Integrador.ESPERA_MAXIMA));
    }

    @Test
    @DisplayName("espera crescente: 1, 2, 4, 8, 16, 32 e depois 60 s")
    void espera() {
        assertThat(Integrador.espera(1)).isEqualTo(Duration.ofSeconds(1));
        assertThat(Integrador.espera(4)).isEqualTo(Duration.ofSeconds(8));
        assertThat(Integrador.espera(6)).isEqualTo(Duration.ofSeconds(32));
        assertThat(Integrador.espera(7)).isEqualTo(Duration.ofSeconds(60));
        assertThat(Integrador.espera(30)).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    @DisplayName("o que chega do Pub/Sub é aplicado na thread do integrador, não na de quem entregou")
    void threadDoIntegrador() throws InterruptedException {
        AtomicReference<String> thread = new AtomicReference<>();
        CountDownLatch aplicou = new CountDownLatch(1);
        integrador.close();
        integrador = new Integrador(op -> {
            thread.set(Thread.currentThread().getName());
            aplicou.countDown();
        }, fila, relogio);

        integrador.processar(operacao);

        assertThat(aplicou.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(thread.get()).isEqualTo("integrador");
    }

    @Test
    @DisplayName("fila de reprocessamento fora do ar: a varredura não falha e volta a aplicar quando ela volta")
    void filaForaDoAr() {
        AtomicReference<Boolean> foraDoAr = new AtomicReference<>(true);
        ReprocessamentoEmMemoria instavel = new ReprocessamentoEmMemoria() {
            @Override
            public List<String> vencidas(Instant agora, int limite) {
                if (foraDoAr.get()) {
                    throw new io.lettuce.core.RedisCommandTimeoutException("Command timed out after 5 second(s)");
                }
                return super.vencidas(agora, limite);
            }
        };
        integrador.close();
        integrador = new Integrador(op -> { }, instavel, relogio);
        instavel.agendar(mensagem, 1, relogio.agora, "FOREIGN KEY constraint failed");

        integrador.reprocessarVencidas();
        integrador.reprocessarVencidas();
        assertThat(instavel.fila).containsKey(mensagem);

        foraDoAr.set(false);
        integrador.reprocessarVencidas();
        assertThat(instavel.fila).isEmpty();
        assertThat(integrador.getAplicadas()).isEqualTo(1);
    }

    @Test
    @DisplayName("tarefa agendada roda na thread do integrador, e uma exceção não cancela as seguintes")
    void tarefaPeriodica() throws InterruptedException {
        List<String> threads = new CopyOnWriteArrayList<>();
        AtomicInteger execucoes = new AtomicInteger();
        CountDownLatch tresVezes = new CountDownLatch(3);

        integrador.agendar("Teste", () -> {
            threads.add(Thread.currentThread().getName());
            tresVezes.countDown();
            if (execucoes.incrementAndGet() == 1) {
                throw new IllegalStateException("falha na primeira execução");
            }
        }, Duration.ofMillis(10));

        assertThat(tresVezes.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(threads).containsOnly("integrador");
    }

    @Test
    @DisplayName("intervalo zero roda a tarefa uma vez só; intervalo negativo é recusado")
    void tarefaUnica() {
        AtomicInteger execucoes = new AtomicInteger();

        integrador.agendar("Teste", execucoes::incrementAndGet, Duration.ZERO);
        integrador.close();

        assertThat(execucoes).hasValue(1);
        assertThatThrownBy(() -> integrador.agendar("Teste", execucoes::incrementAndGet, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
