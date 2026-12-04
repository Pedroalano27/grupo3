package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;

/**
 * O que o integrador faz com cada operação recebida do Redis.
 *
 * <p>O processador do sistema é o {@link Integrador}, que transforma a operação e a aplica no
 * banco de destino ({@code operation.source().oposta()}): no MongoDB quando a origem é o SQLite
 * ({@code BD1}) e no SQLite no sentido inverso. O {@link ProcessadorDeLog} só registra no log.</p>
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
