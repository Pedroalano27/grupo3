package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import br.ufg.inf.spd.comum.mensagem.InvalidMessageException;
import br.ufg.inf.spd.comum.redis.RedisConfig;
import io.lettuce.core.RedisClient;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Assina o canal {@code crud-channel} do Redis e entrega cada operação recebida a um
 * {@link ProcessadorDeOperacao}. Nome e papel seguem o tutorial do integrador.
 *
 * <p>Em relação ao tutorial, acrescenta:</p>
 * <ul>
 *   <li>validação: a mensagem é lida com {@link CrudOperationCodec}; texto inválido é
 *       registrado e descartado, sem derrubar a assinatura;</li>
 *   <li>isolamento de falhas: uma exceção no processador também não derruba a assinatura;</li>
 *   <li>contadores de mensagens processadas, rejeitadas e com falha, para monitorar e testar.</li>
 * </ul>
 *
 * <p>Atenção: no Redis Pub/Sub, mensagens publicadas enquanto o integrador está fora do ar
 * se perdem. A fila {@code crud-retry} do {@link Integrador} guarda só as operações que chegaram
 * e falharam.</p>
 */
public class RedisListenerServer implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(RedisListenerServer.class);

    private final String redisUri;
    private final String channel;
    private final ProcessadorDeOperacao processador;

    private final AtomicLong processadas = new AtomicLong();
    private final AtomicLong rejeitadas = new AtomicLong();
    private final AtomicLong falhas = new AtomicLong();

    private RedisClient client;
    private StatefulRedisPubSubConnection<String, String> connection;

    /**
     * Cria o servidor para o endereço e o canal informados. Nada é conectado até
     * {@link #start()}.
     *
     * @param redisUri    endereço no formato {@code redis://host:porta}
     * @param channel     canal a assinar
     * @param processador destino das operações recebidas
     */
    public RedisListenerServer(String redisUri, String channel, ProcessadorDeOperacao processador) {
        this.redisUri = Objects.requireNonNull(redisUri, "redisUri");
        this.channel = Objects.requireNonNull(channel, "channel");
        this.processador = Objects.requireNonNull(processador, "processador");
    }

    /**
     * Cria o servidor para {@link RedisConfig#uri()} e {@code crud-channel}.
     *
     * @param processador destino das operações recebidas
     */
    public RedisListenerServer(ProcessadorDeOperacao processador) {
        this(RedisConfig.uri(), RedisConfig.CRUD_CHANNEL, processador);
    }

    /**
     * Conecta e assina o canal. Retorna assim que a assinatura é confirmada pelo Redis; as
     * mensagens chegam em uma thread do Lettuce.
     *
     * @throws IllegalStateException                    se já estiver iniciado
     * @throws io.lettuce.core.RedisConnectionException se o Redis não estiver acessível
     */
    public synchronized void start() {
        if (connection != null) {
            throw new IllegalStateException("servidor já iniciado");
        }
        client = RedisClient.create(redisUri);
        try {
            connection = client.connectPubSub();
            connection.addListener(new RedisPubSubAdapter<>() {
                @Override
                public void message(String canal, String mensagem) {
                    tratarMensagem(mensagem);
                }
            });
            connection.sync().subscribe(channel);
        } catch (RuntimeException e) {
            close();
            throw e;
        }
        LOG.info("Integrador escutando o canal '{}' em {}", channel, redisUri);
    }

    /**
     * Lê, valida e processa uma mensagem. Nunca lança exceção: problemas são registrados e
     * contados.
     *
     * @param mensagem texto recebido do Redis
     */
    void tratarMensagem(String mensagem) {
        CrudOperation operacao;
        try {
            operacao = CrudOperationCodec.fromJson(mensagem);
        } catch (InvalidMessageException e) {
            rejeitadas.incrementAndGet();
            LOG.warn("Mensagem descartada: {} | conteúdo: {}", e.getMessage(), mensagem);
            return;
        }
        try {
            processador.processar(operacao);
            processadas.incrementAndGet();
        } catch (RuntimeException e) {
            falhas.incrementAndGet();
            LOG.error("Falha ao processar {}", operacao.resumo(), e);
        }
    }

    /**
     * Informa se a assinatura está ativa.
     *
     * @return {@code true} entre {@link #start()} e {@link #close()}
     */
    public synchronized boolean isRunning() {
        return connection != null && connection.isOpen();
    }

    /**
     * Mensagens válidas entregues ao processador sem erro.
     *
     * @return contagem desde a criação
     */
    public long getProcessadas() {
        return processadas.get();
    }

    /**
     * Mensagens descartadas por não serem uma {@link CrudOperation} válida.
     *
     * @return contagem desde a criação
     */
    public long getRejeitadas() {
        return rejeitadas.get();
    }

    /**
     * Mensagens válidas em que o processador lançou exceção.
     *
     * @return contagem desde a criação
     */
    public long getFalhas() {
        return falhas.get();
    }

    /** Cancela a assinatura e fecha a conexão. Pode ser chamado mais de uma vez. */
    @Override
    public synchronized void close() {
        if (connection != null) {
            connection.close();
            connection = null;
        }
        if (client != null) {
            client.shutdown();
            client = null;
            LOG.info("Integrador encerrado ({} processadas, {} rejeitadas, {} falhas)",
                    processadas.get(), rejeitadas.get(), falhas.get());
        }
    }
}
