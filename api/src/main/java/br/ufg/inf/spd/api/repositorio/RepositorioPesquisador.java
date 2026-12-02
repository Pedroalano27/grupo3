package br.ufg.inf.spd.api.repositorio;

import br.ufg.inf.spd.api.modelo.Pesquisador;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Repositório de {@link Pesquisador}. Consultas próprias da fatia (por exemplo, por
 * instituição) entram aqui.
 */
public interface RepositorioPesquisador extends MongoRepository<Pesquisador, String> {
}
