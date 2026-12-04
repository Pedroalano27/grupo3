package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import io.lettuce.core.ScoredValue;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Reprocessamento no Redis:
 * <ul>
 *   <li>{@code crud-retry}: ZSET com a mensagem como membro e o instante da próxima tentativa
 *       (milissegundos) como score;</li>
 *   <li>{@code crud-retry:tentativas} e {@code crud-retry:erro}: hashes com as tentativas e o
 *       último erro de cada mensagem;</li>
 *   <li>{@code crud-dlq}: lista com as mensagens descartadas, em JSON com o erro, as tentativas
 *       e o instante.</li>
 * </ul>
 * <p>Fica no Redis, e não na memória, para sobreviver a um reinício do integrador.</p>
 */
public class ReprocessamentoRedis implements Reprocessamento {

    /** ZSET das mensagens agendadas. */
    public static final String FILA = "crud-retry";
    /** Hash das tentativas. */
    public static final String TENTATIVAS = "crud-retry:tentativas";
    /** Hash do último erro. */
    public static final String ERROS = "crud-retry:erro";
    /** Lista das mensagens descartadas. */
    public static final String DLQ = "crud-dlq";

    private final StatefulRedisConnection<String, String> conexao;

    /**
     * Cria o reprocessamento.
     *
     * @param conexao conexão comum (não a de Pub/Sub) com o Redis
     */
    public ReprocessamentoRedis(StatefulRedisConnection<String, String> conexao) {
        this.conexao = Objects.requireNonNull(conexao, "conexao");
    }

    @Override
    public void agendar(String mensagem, int tentativas, Instant quando, String erro) {
        RedisCommands<String, String> redis = conexao.sync();
        redis.hset(TENTATIVAS, mensagem, String.valueOf(tentativas));
        redis.hset(ERROS, mensagem, erro);
        redis.zadd(FILA, quando.toEpochMilli(), mensagem);
    }

    @Override
    public List<String> vencidas(Instant agora, int limite) {
        // o ZSET fica em ordem de score: as primeiras posições são as mais antigas
        return conexao.sync().zrangeWithScores(FILA, 0, limite - 1L).stream()
                .filter(item -> item.getScore() <= agora.toEpochMilli())
                .map(ScoredValue::getValue)
                .toList();
    }

    @Override
    public int tentativas(String mensagem) {
        String valor = conexao.sync().hget(TENTATIVAS, mensagem);
        return valor == null ? 0 : Integer.parseInt(valor);
    }

    @Override
    public void concluir(String mensagem) {
        RedisCommands<String, String> redis = conexao.sync();
        redis.zrem(FILA, mensagem);
        redis.hdel(TENTATIVAS, mensagem);
        redis.hdel(ERROS, mensagem);
    }

    @Override
    public void descartar(String mensagem, int tentativas, String erro) {
        conexao.sync().rpush(DLQ, CrudOperationCodec.dataToJson(
                new Descartada(mensagem, erro, tentativas, Instant.now())));
        concluir(mensagem);
    }

    /**
     * Item da {@code crud-dlq}.
     *
     * @param mensagem   JSON da operação
     * @param erro       último erro
     * @param tentativas tentativas feitas
     * @param em         instante do descarte
     */
    public record Descartada(String mensagem, String erro, int tentativas, Instant em) {
    }
}
