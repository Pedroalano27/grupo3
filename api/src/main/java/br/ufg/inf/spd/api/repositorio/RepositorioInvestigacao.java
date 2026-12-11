package br.ufg.inf.spd.api.repositorio;

import br.ufg.inf.spd.api.modelo.Investigacao;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Repositório de {@link Investigacao}.
 *
 * <p>Os métodos {@code exists...} servem às verificações de integridade das outras fatias:
 * um evento investigado ou um pesquisador participante não pode ser removido.</p>
 */
public interface RepositorioInvestigacao extends MongoRepository<Investigacao, String> {

    /**
     * Indica se alguma investigação estuda o evento.
     *
     * @param eventoId UUID do evento
     * @return verdadeiro se houver ao menos uma
     */
    boolean existsByEventoId(String eventoId);

    /**
     * Indica se o pesquisador participa de alguma investigação. A consulta entra na lista
     * embutida: {@code participantes.pesquisadorId}.
     *
     * @param pesquisadorId UUID do pesquisador
     * @return verdadeiro se houver ao menos uma
     */
    boolean existsByParticipantesPesquisadorId(String pesquisadorId);

    /**
     * Investigações de que o pesquisador participa, pelo índice em
     * {@code participantes.pesquisadorId}.
     *
     * @param pesquisadorId UUID do pesquisador
     * @return lista, possivelmente vazia, das mais recentes para as mais antigas
     */
    List<Investigacao> findByParticipantesPesquisadorIdOrderByAbertaEmDesc(String pesquisadorId);
}
