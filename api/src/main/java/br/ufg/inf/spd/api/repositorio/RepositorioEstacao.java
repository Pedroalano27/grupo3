package br.ufg.inf.spd.api.repositorio;

import br.ufg.inf.spd.api.modelo.Estacao;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Repositório de {@link Estacao}. Consultas próprias da fatia (por exemplo, estações
 * próximas de um ponto) entram aqui.
 */
public interface RepositorioEstacao extends MongoRepository<Estacao, String> {
}
