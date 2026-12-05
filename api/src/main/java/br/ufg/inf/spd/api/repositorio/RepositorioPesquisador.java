package br.ufg.inf.spd.api.repositorio;

import br.ufg.inf.spd.api.modelo.Pesquisador;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Repositório de {@link Pesquisador}.
 */
public interface RepositorioPesquisador extends MongoRepository<Pesquisador, String> {

    /**
     * Pesquisadores de uma instituição, pelo índice em {@code instituicao}.
     *
     * @param instituicao nome exato da instituição
     * @return lista, possivelmente vazia
     */
    List<Pesquisador> findByInstituicaoOrderByNome(String instituicao);
}
