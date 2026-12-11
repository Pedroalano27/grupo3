package br.ufg.inf.spd.comum.redis;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Publica as operações numa thread própria, na ordem em que foram pedidas, sem nunca lançar
 * exceção para quem publica.
 *
 * <p>Quem grava (a tela do desktop, uma requisição da API) não espera o Redis: a gravação no
 * banco já terminou e a publicação segue em segundo plano. O {@link Publisher} só é criado no
 * primeiro envio. Se o Redis estiver fora do ar, a operação é perdida e registrada no log; na
 * próxima publicação o publicador tenta conectar de novo. A perda está documentada: a
 * reconciliação entre os bancos é o caminho para recuperá-la.</p>
 */
public class PublicacaoEmSegundoPlano implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(PublicacaoEmSegundoPlano.class);

    /** Tempo máximo para conectar e para cada comando do publicador padrão. */
    public static final Duration TIMEOUT_PADRAO = Duration.ofSeconds(2);

    private final Supplier<Publisher> fabrica;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(tarefa -> {
        Thread thread = new Thread(tarefa, "publicacao-redis");
        thread.setDaemon(true);
        return thread;
    });
    private Publisher publisher;
    private boolean falhando;

    /**
     * Cria a publicação.
     *
     * @param fabrica cria o publicador no primeiro envio (e de novo depois de uma falha)
     */
    public PublicacaoEmSegundoPlano(Supplier<Publisher> fabrica) {
        this.fabrica = Objects.requireNonNull(fabrica, "fabrica");
    }

    /**
     * Publicação no Redis de {@link RedisConfig#uri()}, canal {@code crud-channel}, com
     * {@link #TIMEOUT_PADRAO}.
     *
     * @return a publicação
     */
    public static PublicacaoEmSegundoPlano noRedis() {
        String uri = RedisConfig.uri();
        return new PublicacaoEmSegundoPlano(() -> new RedisPublisher(uri, RedisConfig.CRUD_CHANNEL, TIMEOUT_PADRAO));
    }

    /**
     * Enfileira a operação para publicação.
     *
     * @param operacao operação já gravada no banco de origem
     */
    public void publicar(CrudOperation operacao) {
        Objects.requireNonNull(operacao, "operacao");
        try {
            executor.execute(() -> enviar(operacao));
        } catch (RejectedExecutionException e) {
            LOG.warn("{} não publicada: a publicação já foi encerrada", operacao.resumo());
        }
    }

    private void enviar(CrudOperation operacao) {
        try {
            if (publisher == null) {
                publisher = fabrica.get();
            }
            publisher.publishOperation(operacao);
            if (falhando) {
                LOG.info("Redis de volta: publicações retomadas");
                falhando = false;
            }
        } catch (RuntimeException e) {
            falhando = true;
            LOG.warn("{} não publicada (Redis indisponível: {}). O outro banco não receberá esta alteração.",
                    operacao.resumo(), e.getMessage());
            fecharPublisher();
        }
    }

    private void fecharPublisher() {
        if (publisher != null) {
            try {
                publisher.close();
            } catch (RuntimeException e) {
                LOG.debug("Falha ao fechar o publicador: {}", e.getMessage());
            }
            publisher = null;
        }
    }

    /** Espera as publicações pendentes (até 5 s) e fecha a conexão. */
    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                LOG.warn("Publicações pendentes descartadas no encerramento");
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        fecharPublisher();
    }
}
