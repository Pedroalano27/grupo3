package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;

/**
 * O que o integrador faz com cada operação recebida do Redis.
 *
 * <p>Nesta etapa só existe o {@link ProcessadorDeLog}. Na etapa 2 entram os processadores que
 * transformam a operação e a aplicam no banco de destino ({@code operation.source().oposta()}):
 * um que grava no MongoDB quando a origem é o SQLite ({@code BD1}) e outro no sentido inverso.</p>
 */
@FunctionalInterface
public interface ProcessadorDeOperacao {

    /**
     * Trata uma operação já validada.
     *
     * @param operacao operação recebida
     */
    void processar(CrudOperation operacao);
}
