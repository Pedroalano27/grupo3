package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.modelo.Evento;
import br.ufg.inf.spd.api.repositorio.RepositorioEvento;
import br.ufg.inf.spd.api.repositorio.RepositorioInvestigacao;
import br.ufg.inf.spd.api.repositorio.RepositorioObservacao;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Regras do recurso Evento.
 *
 * <ul>
 *   <li>código único (409) e fim não anterior ao início (400, Bean Validation no modelo);</li>
 *   <li>não remove evento com observações ou investigações (409), como o
 *       {@code ON DELETE RESTRICT} do SQLite;</li>
 *   <li>consulta própria: por situação e período de início, pelo índice
 *       {@code (status, inicio)}.</li>
 * </ul>
 */
@Service
public class ServicoEvento extends ServicoCrud<Evento> {

    private final RepositorioObservacao observacoes;
    private final RepositorioInvestigacao investigacoes;
    private final MongoOperations mongo;

    /**
     * Cria o serviço.
     *
     * @param eventos       repositório dos eventos
     * @param observacoes   repositório das observações, para a verificação de remoção
     * @param investigacoes repositório das investigações, para a verificação de remoção
     * @param mongo         operações do MongoDB, para a consulta com filtros opcionais
     */
    public ServicoEvento(RepositorioEvento eventos, RepositorioObservacao observacoes,
                         RepositorioInvestigacao investigacoes, MongoOperations mongo) {
        super(eventos, "Evento");
        this.observacoes = Objects.requireNonNull(observacoes, "observacoes");
        this.investigacoes = Objects.requireNonNull(investigacoes, "investigacoes");
        this.mongo = Objects.requireNonNull(mongo, "mongo");
    }

    /**
     * Eventos filtrados por situação e pelo instante de início, do mais recente para o mais
     * antigo. Cada filtro é opcional.
     *
     * @param status situação, ou {@code null} para todas
     * @param de     início mínimo (inclusive), ou {@code null}
     * @param ate    início máximo (inclusive), ou {@code null}
     * @return lista, possivelmente vazia
     */
    public List<Evento> listarPor(StatusEvento status, Instant de, Instant ate) {
        List<Criteria> filtros = new ArrayList<>();
        if (status != null) {
            filtros.add(Criteria.where("status").is(status));
        }
        if (de != null || ate != null) {
            Criteria inicio = Criteria.where("inicio");
            if (de != null) {
                inicio = inicio.gte(de);
            }
            if (ate != null) {
                inicio = inicio.lte(ate);
            }
            filtros.add(inicio);
        }
        Query consulta = filtros.isEmpty() ? new Query() : Query.query(new Criteria().andOperator(filtros));
        consulta.with(Sort.by(Sort.Direction.DESC, "inicio"));
        return mongo.find(consulta, Evento.class);
    }

    @Override
    protected void verificarRemocao(String id) {
        if (observacoes.existsByEventoId(id)) {
            throw new RecursoEmUsoException(nomeRecurso(), id, "tem observações associadas");
        }
        if (investigacoes.existsByEventoId(id)) {
            throw new RecursoEmUsoException(nomeRecurso(), id, "tem investigações");
        }
    }
}
