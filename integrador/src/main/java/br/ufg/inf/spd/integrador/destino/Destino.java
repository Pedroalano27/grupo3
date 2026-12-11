package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.Source;

/**
 * Banco onde o integrador aplica as operações que vieram do outro lado. As duas operações são
 * condicionais pela {@link ChaveDeVersao}, então reaplicar a mesma mensagem não muda nada.
 */
public interface Destino {

    /**
     * Banco representado.
     *
     * @return {@code BD1} (SQLite) ou {@code BD2} (MongoDB)
     */
    Source banco();

    /**
     * Grava o estado da entidade se ele for mais novo que o gravado.
     *
     * @param dados payload da origem
     * @return {@code true} se gravou; {@code false} se o destino já tinha uma chave maior
     *         (no MongoDB, também igual)
     */
    boolean gravar(DadosDeRaiz dados);

    /**
     * Remove a entidade se a chave gravada for igual ou mais antiga que a da remoção.
     *
     * @param raiz  raiz da entidade
     * @param chave chave da origem no momento da remoção
     * @return {@code true} se removeu; {@code false} se não existia ou tinha chave maior
     */
    boolean remover(Raiz raiz, ChaveDeVersao chave);
}
