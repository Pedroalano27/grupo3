package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Processador que só registra cada operação no log, indicando para qual banco ela seria
 * replicada, sem gravar nada. Equivale ao listener do tutorial, que imprime a mensagem, e serve
 * para observar o canal. O processador que aplica as operações é o {@link Integrador}.
 */
public class ProcessadorDeLog implements ProcessadorDeOperacao {

    private static final Logger LOG = LoggerFactory.getLogger(ProcessadorDeLog.class);

    /** Cria o processador. */
    public ProcessadorDeLog() {
    }

    @Override
    public void processar(CrudOperation operacao) {
        LOG.info("{} -> seria aplicada em {} ({})",
                operacao.resumo(), operacao.source().oposta(), operacao.source().oposta().descricao());
    }
}
