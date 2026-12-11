package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.repositorio.RepositorioEstacao;
import br.ufg.inf.spd.api.repositorio.RepositorioEvento;
import br.ufg.inf.spd.api.repositorio.RepositorioObservacao;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Regras do recurso Observação, para os dois tipos (visual e de câmera).
 *
 * <ul>
 *   <li>o {@code eventoId}, quando vier, precisa existir (422);</li>
 *   <li>a observação de câmera precisa de uma estação que exista (422);</li>
 *   <li>consulta própria: relatos num raio e numa janela de tempo, candidatos ao mesmo
 *       evento, pelo índice composto {@code (localizacao 2dsphere, ocorridaEm)}.</li>
 * </ul>
 */
@Service
public class ServicoObservacao extends ServicoCrud<Observacao> {

    private final RepositorioEvento eventos;
    private final RepositorioEstacao estacoes;
    private final MongoOperations mongo;

    /**
     * Cria o serviço.
     *
     * @param observacoes repositório das observações
     * @param eventos     repositório dos eventos, para validar {@code eventoId}
     * @param estacoes    repositório das estações, para validar {@code estacaoId}
     * @param mongo       operações do MongoDB, para a consulta geográfica
     */
    public ServicoObservacao(RepositorioObservacao observacoes, RepositorioEvento eventos,
                             RepositorioEstacao estacoes, MongoOperations mongo) {
        super(observacoes, "Observacao");
        this.eventos = Objects.requireNonNull(eventos, "eventos");
        this.estacoes = Objects.requireNonNull(estacoes, "estacoes");
        this.mongo = Objects.requireNonNull(mongo, "mongo");
    }

    /**
     * Observações a até {@code raioKm} do ponto e, se informado, dentro do período, em ordem
     * cronológica.
     *
     * @param latitude  latitude do centro, em graus
     * @param longitude longitude do centro, em graus
     * @param raioKm    raio em quilômetros
     * @param de        instante mínimo (inclusive), ou {@code null}
     * @param ate       instante máximo (inclusive), ou {@code null}
     * @return lista, possivelmente vazia
     */
    public List<Observacao> listarProximas(double latitude, double longitude, double raioKm, Instant de, Instant ate) {
        Criteria criterio = ConsultaGeo.dentroDoRaio(Observacao.CAMPO_LOCALIZACAO, latitude, longitude, raioKm);
        if (de != null || ate != null) {
            criterio = criterio.and(Observacao.CAMPO_OCORRIDA_EM);
            if (de != null) {
                criterio = criterio.gte(de);
            }
            if (ate != null) {
                criterio = criterio.lte(ate);
            }
        }
        Query consulta = Query.query(criterio).with(Sort.by(Sort.Direction.ASC, Observacao.CAMPO_OCORRIDA_EM));
        return mongo.find(consulta, Observacao.class);
    }

    @Override
    protected void validarReferencias(Observacao observacao) {
        String eventoId = observacao.getEventoId();
        if (eventoId != null && !eventos.existsById(eventoId)) {
            throw new ReferenciaInexistenteException("eventoId", eventoId);
        }
        if (observacao instanceof ObservacaoCamera camera
                && (camera.getEstacaoId() == null || !estacoes.existsById(camera.getEstacaoId()))) {
            throw new ReferenciaInexistenteException(ObservacaoCamera.CAMPO_ESTACAO_ID, camera.getEstacaoId());
        }
    }
}
