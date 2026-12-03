package br.ufg.inf.spd.api.repositorio;

import br.ufg.inf.spd.api.modelo.Observacao;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

/**
 * Repositório de {@link Observacao}, para os dois tipos (a coleção é polimórfica).
 *
 * <p>Os métodos {@code exists...} servem às verificações de integridade das outras fatias:
 * um evento ou uma estação com observações não pode ser removido.</p>
 */
public interface RepositorioObservacao extends MongoRepository<Observacao, String> {

    /**
     * Indica se alguma observação pertence ao evento.
     *
     * @param eventoId UUID do evento
     * @return verdadeiro se houver ao menos uma
     */
    boolean existsByEventoId(String eventoId);

    /**
     * Indica se alguma observação de câmera foi gravada pela estação.
     *
     * <p>Usa {@code @Query} porque {@code estacaoId} só existe na subclasse
     * {@link br.ufg.inf.spd.api.modelo.ObservacaoCamera}: uma consulta derivada do nome do
     * método procuraria o campo em {@code Observacao} e falharia ao iniciar a aplicação.</p>
     *
     * @param estacaoId UUID da estação
     * @return verdadeiro se houver ao menos uma
     */
    @Query(value = "{ 'estacaoId': ?0 }", exists = true)
    boolean existsByEstacaoId(String estacaoId);
}
