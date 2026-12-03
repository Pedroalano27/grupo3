package br.ufg.inf.spd.api.repositorio;

import br.ufg.inf.spd.api.modelo.Evento;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Repositório de {@link Evento}. Consultas próprias da fatia (por exemplo, por situação e
 * período) entram aqui.
 */
public interface RepositorioEvento extends MongoRepository<Evento, String> {
}
