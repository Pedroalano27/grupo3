package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.repositorio.RepositorioEstacao;
import br.ufg.inf.spd.api.repositorio.RepositorioObservacao;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Regras do recurso Estação.
 *
 * <ul>
 *   <li>código único: garantido pelo índice único do MongoDB (409 na API);</li>
 *   <li>não remove estação com observações de câmera (409), como o {@code ON DELETE RESTRICT}
 *       de {@code observacao.estacao_id} no SQLite;</li>
 *   <li>consulta própria: estações num raio, pelo índice {@code 2dsphere}.</li>
 * </ul>
 */
@Service
public class ServicoEstacao extends ServicoCrud<Estacao> {

    private final RepositorioObservacao observacoes;
    private final MongoOperations mongo;

    /**
     * Cria o serviço.
     *
     * @param estacoes    repositório das estações
     * @param observacoes repositório das observações, para a verificação de remoção
     * @param mongo       operações do MongoDB, para a consulta geográfica
     */
    public ServicoEstacao(RepositorioEstacao estacoes, RepositorioObservacao observacoes, MongoOperations mongo) {
        super(estacoes, "Estacao");
        this.observacoes = Objects.requireNonNull(observacoes, "observacoes");
        this.mongo = Objects.requireNonNull(mongo, "mongo");
    }

    /**
     * Estações a até {@code raioKm} do ponto, da mais próxima para a mais distante.
     *
     * @param latitude  latitude do centro, em graus
     * @param longitude longitude do centro, em graus
     * @param raioKm    raio em quilômetros
     * @return lista, possivelmente vazia
     */
    public List<Estacao> listarProximas(double latitude, double longitude, double raioKm) {
        Query consulta = Query.query(ConsultaGeo.dentroDoRaio(Estacao.CAMPO_LOCALIZACAO, latitude, longitude, raioKm));
        List<Estacao> encontradas = mongo.find(consulta, Estacao.class);
        encontradas.sort(Comparator.comparingDouble(
                e -> ConsultaGeo.distanciaKm(latitude, longitude, e.getLatitude(), e.getLongitude())));
        return encontradas;
    }

    @Override
    protected void verificarRemocao(String id) {
        if (observacoes.existsByEstacaoId(id)) {
            throw new RecursoEmUsoException(nomeRecurso(), id, "tem observações de câmera");
        }
    }
}
