package br.ufg.inf.spd.comum.redis;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.TimeoutOptions;
import io.lettuce.core.api.StatefulRedisConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Objects;

/**
 * Publica {@link CrudOperation} em um canal do Redis com o comando {@code PUBLISH}, usando o
 * cliente Lettuce, como no tutorial do integrador.
 *
 * <p>Mantém uma conexão aberta até {@link #close()}. A conexão do Lettuce é segura para uso
 * por várias threads.</p>
 *
 * <pre>{@code
 * try (Publisher publisher = new RedisPublisher()) {
 *     publisher.publishOperation(CrudOperation.delete("Pesquisador", Source.BD1, id));
 * }
 * }</pre>
 */
public class RedisPublisher implements Publisher {

    private static final Logger LOG = LoggerFactory.getLogger(RedisPublisher.class);

    private final RedisClient client;
    private final StatefulRedisConnection<String, String> connection;
    private final String channel;

    /** Conecta no endereço de {@link RedisConfig#uri()} e publica em {@code crud-channel}. */
    public RedisPublisher() {
        this(RedisConfig.uri(), RedisConfig.CRUD_CHANNEL);
    }

    /**
     * Conecta no endereço informado e publica em {@code crud-channel}.
     *
     * @param redisUri endereço no formato {@code redis://host:porta}
     */
    public RedisPublisher(String redisUri) {
        this(redisUri, RedisConfig.CRUD_CHANNEL);
    }

    /**
     * Conecta no endereço informado e publica no canal informado.
     *
     * @param redisUri endereço no formato {@code redis://host:porta}
     * @param channel  canal de Pub/Sub
     * @throws io.lettuce.core.RedisConnectionException se o Redis não estiver acessível
     */
    public RedisPublisher(String redisUri, String channel) {
        this(redisUri, channel, null);
    }

    /**
     * Conecta com um tempo máximo para conectar e para cada comando. Com o Redis fora do ar, os
     * comandos são recusados na hora, em vez de esperarem numa fila até a reconexão: quem
     * publica fica sabendo da falha em vez de travar.
     *
     * @param redisUri endereço do Redis
     * @param channel  canal onde publicar
     * @param timeout  tempo máximo para conectar e para cada comando; {@code null} usa os
     *                 padrões do Lettuce
     * @throws io.lettuce.core.RedisConnectionException se não conseguir conectar
     */
    public RedisPublisher(String redisUri, String channel, Duration timeout) {
        this.channel = Objects.requireNonNull(channel, "channel");
        this.client = RedisClient.create(Objects.requireNonNull(redisUri, "redisUri"));
        if (timeout != null) {
            client.setOptions(ClientOptions.builder()
                    .disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
                    .socketOptions(SocketOptions.builder().connectTimeout(timeout).build())
                    .timeoutOptions(TimeoutOptions.enabled(timeout))
                    .build());
        }
        try {
            this.connection = client.connect();
        } catch (RuntimeException e) {
            client.shutdown();
            throw e;
        }
        LOG.info("Publicador conectado em {} (canal {})", redisUri, channel);
    }

    @Override
    public long publishOperation(CrudOperation operation) {
        String json = CrudOperationCodec.toJson(operation);
        Long receptores = connection.sync().publish(channel, json);
        LOG.debug("Publicado {} para {} assinante(s)", operation.resumo(), receptores);
        return receptores == null ? 0L : receptores;
    }

    /**
     * Canal em que esta instância publica.
     *
     * @return nome do canal
     */
    public String channel() {
        return channel;
    }

    @Override
    public void close() {
        connection.close();
        client.shutdown();
    }
}
