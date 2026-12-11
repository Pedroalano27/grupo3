package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.Raiz;

import java.util.Optional;

/**
 * Registro das remoções recentes ("tombstones"). Sem ele, uma gravação atrasada de uma entidade
 * já removida (por exemplo, um UPDATE que ficou no reprocessamento) a recriaria no destino.
 * Uma gravação só passa por cima da remoção se a chave dela for maior que a da remoção.
 */
public interface Tombstones {

    /**
     * Chave da última remoção registrada da entidade.
     *
     * @param raiz raiz
     * @param id   UUID da entidade
     * @return a chave da remoção, se ainda estiver valendo
     */
    Optional<ChaveDeVersao> buscar(Raiz raiz, String id);

    /**
     * Registra a remoção. Se já houver uma remoção com chave maior, ela fica.
     *
     * @param raiz  raiz
     * @param chave chave da origem no momento da remoção
     */
    void registrar(Raiz raiz, ChaveDeVersao chave);
}
