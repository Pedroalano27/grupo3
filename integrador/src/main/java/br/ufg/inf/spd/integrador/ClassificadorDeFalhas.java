package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.InvalidMessageException;
import br.ufg.inf.spd.desktop.servico.TradutorDeErros;
import com.mongodb.ErrorCategory;
import com.mongodb.MongoSocketException;
import com.mongodb.MongoTimeoutException;
import com.mongodb.MongoWriteException;
import io.lettuce.core.RedisConnectionException;
import io.lettuce.core.RedisCommandTimeoutException;
import org.sqlite.SQLiteErrorCode;

/**
 * Decide o que fazer com uma operação que falhou, pela exceção e pelo código do SQLite.
 */
public final class ClassificadorDeFalhas {

    private ClassificadorDeFalhas() {
    }

    /** Tipos de falha. */
    public enum TipoDeFalha {
        /** Banco fora do ar ou ocupado: tenta de novo sem limite, com espera crescente até o máximo. */
        INDISPONIVEL,
        /** Pode se resolver sozinha (por exemplo, a referência ainda não chegou): tentativas limitadas. */
        TEMPORARIA,
        /** Tentar de novo não resolve (mensagem inválida, valor único repetido, CHECK): vai para a crud-dlq. */
        DEFINITIVA
    }

    /**
     * Classifica a falha.
     *
     * @param erro exceção lançada ao aplicar a operação
     * @return o tipo da falha
     */
    public static TipoDeFalha classificar(Throwable erro) {
        SQLiteErrorCode codigo = TradutorDeErros.codigoSqlite(erro);
        if (codigo != null) {
            return classificarSqlite(codigo, erro);
        }
        for (Throwable atual = erro; atual != null; atual = atual.getCause() == atual ? null : atual.getCause()) {
            if (atual instanceof InvalidMessageException
                    || atual instanceof IllegalArgumentException
                    || atual instanceof NullPointerException) {
                return TipoDeFalha.DEFINITIVA;
            }
            if (atual instanceof MongoWriteException escrita) {
                return escrita.getError().getCategory() == ErrorCategory.EXECUTION_TIMEOUT
                        ? TipoDeFalha.INDISPONIVEL : TipoDeFalha.DEFINITIVA;
            }
            if (atual instanceof MongoTimeoutException || atual instanceof MongoSocketException
                    || atual instanceof RedisConnectionException || atual instanceof RedisCommandTimeoutException) {
                return TipoDeFalha.INDISPONIVEL;
            }
        }
        return TipoDeFalha.TEMPORARIA;
    }

    private static TipoDeFalha classificarSqlite(SQLiteErrorCode codigo, Throwable erro) {
        String nome = codigo.name();
        if (nome.startsWith("SQLITE_BUSY") || nome.startsWith("SQLITE_LOCKED")) {
            return TipoDeFalha.INDISPONIVEL;
        }
        if (TradutorDeErros.chaveEstrangeira(erro)) {
            // a entidade referenciada pode ainda estar a caminho
            return TipoDeFalha.TEMPORARIA;
        }
        if (nome.startsWith("SQLITE_CONSTRAINT")) {
            return TipoDeFalha.DEFINITIVA;
        }
        return TipoDeFalha.TEMPORARIA;
    }
}
