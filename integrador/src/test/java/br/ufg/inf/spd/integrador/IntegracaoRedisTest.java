package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.comum.redis.RedisConfig;
import br.ufg.inf.spd.comum.redis.RedisPublisher;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Ponta a ponta com um Redis de verdade, em contêiner Docker (Testcontainers):
 * {@link RedisPublisher} publica, {@link RedisListenerServer} recebe.
 *
 * <p>Ignorado automaticamente quando o Docker não está disponível.</p>
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Publisher -> Redis -> Listener (Testcontainers)")
class IntegracaoRedisTest {

    private static final Duration ESPERA = Duration.ofSeconds(5);

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
            .withExposedPorts(6379);

    private final BlockingQueue<CrudOperation> recebidas = new LinkedBlockingQueue<>();
    private RedisListenerServer servidor;
    private RedisPublisher publisher;

    private static String uri() {
        return "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
    }

    @BeforeEach
    void iniciar() {
        servidor = new RedisListenerServer(uri(), RedisConfig.CRUD_CHANNEL, recebidas::add);
        servidor.start();
        publisher = new RedisPublisher(uri());
    }

    @AfterEach
    void encerrar() {
        publisher.close();
        servidor.close();
    }

    @Test
    @DisplayName("a operação publicada chega intacta ao processador")
    void operacaoChega() throws InterruptedException {
        CrudOperation enviada = CrudOperation.create("Pesquisador", Source.BD1, "id-1", "{\"nome\":\"Ana\"}");

        long assinantes = publisher.publishOperation(enviada);
        CrudOperation recebida = recebidas.poll(ESPERA.toMillis(), TimeUnit.MILLISECONDS);

        assertThat(assinantes).isEqualTo(1);
        assertThat(recebida).isEqualTo(enviada);
        assertThat(servidor.isRunning()).isTrue();
    }

    @Test
    @DisplayName("várias operações chegam na ordem de publicação")
    void ordemPreservada() throws InterruptedException {
        for (int i = 0; i < 20; i++) {
            publisher.publishOperation(CrudOperation.delete("Pesquisador", Source.BD2, "id-" + i));
        }

        for (int i = 0; i < 20; i++) {
            CrudOperation recebida = recebidas.poll(ESPERA.toMillis(), TimeUnit.MILLISECONDS);
            assertThat(recebida).isNotNull();
            assertThat(recebida.entityId()).isEqualTo("id-" + i);
        }
    }

    @Test
    @DisplayName("texto inválido publicado no canal é descartado e a assinatura continua")
    void textoInvalido() throws InterruptedException {
        RedisClient cliente = RedisClient.create(uri());
        try (StatefulRedisConnection<String, String> conexao = cliente.connect()) {
            conexao.sync().publish(RedisConfig.CRUD_CHANNEL, "lixo");
        } finally {
            cliente.shutdown();
        }
        CrudOperation valida = CrudOperation.delete("Pesquisador", Source.BD1, "depois-do-lixo");
        publisher.publishOperation(valida);

        assertThat(recebidas.poll(ESPERA.toMillis(), TimeUnit.MILLISECONDS)).isEqualTo(valida);
        assertThat(servidor.getRejeitadas()).isEqualTo(1);
    }

    @Test
    @DisplayName("sem integrador no ar, publicar devolve 0 assinantes")
    void semAssinantes() {
        servidor.close();

        assertThat(publisher.publishOperation(CrudOperation.delete("Pesquisador", Source.BD1, "x"))).isZero();
        assertThat(servidor.isRunning()).isFalse();
    }

    @Test
    @DisplayName("start duas vezes é recusado")
    void startDuplo() {
        assertThatThrownBy(servidor::start).isInstanceOf(IllegalStateException.class);
    }
}
