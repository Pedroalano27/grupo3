package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.StatefulRedisConnection;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Tombstones no Redis: uma chave {@code crud-tombstone:{entidade}:{id}} por remoção, com a
 * {@link ChaveDeVersao} em JSON e validade de 24 horas. Depois disso a chave some sozinha: uma
 * mensagem com mais de um dia de atraso não é esperada.
 */
public class TombstonesRedis implements Tombstones {

    /** Prefixo das chaves. */
    public static final String PREFIXO = "crud-tombstone:";

    /** Validade de cada tombstone. */
    public static final Duration VALIDADE = Duration.ofHours(24);

    private final StatefulRedisConnection<String, String> conexao;

    /**
     * Cria o registro.
     *
     * @param conexao conexão comum (não a de Pub/Sub) com o Redis
     */
    public TombstonesRedis(StatefulRedisConnection<String, String> conexao) {
        this.conexao = Objects.requireNonNull(conexao, "conexao");
    }

    @Override
    public Optional<ChaveDeVersao> buscar(Raiz raiz, String id) {
        String json = conexao.sync().get(chave(raiz, id));
        return json == null ? Optional.empty()
                : Optional.of(CrudOperationCodec.dataFromJson(json, ChaveDeVersao.class));
    }

    @Override
    public void registrar(Raiz raiz, ChaveDeVersao chave) {
        Optional<ChaveDeVersao> atual = buscar(raiz, chave.id());
        if (atual.isPresent() && atual.get().maiorQue(chave)) {
            return;
        }
        conexao.sync().set(chave(raiz, chave.id()), CrudOperationCodec.dataToJson(chave),
                SetArgs.Builder.ex(VALIDADE));
    }

    /**
     * Nome da chave no Redis.
     *
     * @param raiz raiz
     * @param id   UUID da entidade
     * @return {@code crud-tombstone:{entidade}:{id}}
     */
    public static String chave(Raiz raiz, String id) {
        return PREFIXO + raiz.entidade() + ":" + id;
    }
}
