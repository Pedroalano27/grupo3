package br.ufg.inf.spd.comum.redis;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;

/**
 * Publica operações de CRUD para o integrador.
 *
 * <p>A aplicação desktop e a API dependem desta interface, não do Redis diretamente. Nos
 * testes, uma implementação em memória substitui o {@link RedisPublisher}.</p>
 */
public interface Publisher extends AutoCloseable {

    /**
     * Publica uma operação.
     *
     * @param operation operação a publicar
     * @return quantos assinantes receberam a mensagem (0 se o integrador não estiver no ar)
     */
    long publishOperation(CrudOperation operation);

    /** Libera a conexão. Não lança exceção verificada. */
    @Override
    void close();
}
