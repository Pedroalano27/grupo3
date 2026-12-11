package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.repositorio.RepositorioInvestigacao;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * Regras do recurso Pesquisador.
 *
 * <ul>
 *   <li>e-mail único: garantido pelo índice único do MongoDB, que gera 409 na API;</li>
 *   <li>não remove quem participa de alguma investigação (409), como o
 *       {@code ON DELETE RESTRICT} de {@code participacao.pesquisador_id} no SQLite;</li>
 *   <li>consulta própria: pesquisadores de uma instituição.</li>
 * </ul>
 */
@Service
public class ServicoPesquisador extends ServicoCrud<Pesquisador> {

    private final RepositorioPesquisador pesquisadores;
    private final RepositorioInvestigacao investigacoes;

    /**
     * Cria o serviço.
     *
     * @param pesquisadores repositório dos pesquisadores
     * @param investigacoes repositório das investigações, para a verificação de remoção
     */
    public ServicoPesquisador(RepositorioPesquisador pesquisadores, RepositorioInvestigacao investigacoes) {
        super(pesquisadores, "Pesquisador");
        this.pesquisadores = pesquisadores;
        this.investigacoes = Objects.requireNonNull(investigacoes, "investigacoes");
    }

    /**
     * Pesquisadores de uma instituição, em ordem de nome.
     *
     * @param instituicao nome exato da instituição
     * @return lista, possivelmente vazia
     */
    public List<Pesquisador> listarPorInstituicao(String instituicao) {
        return pesquisadores.findByInstituicaoOrderByNome(Objects.requireNonNull(instituicao, "instituicao"));
    }

    @Override
    protected void verificarRemocao(String id) {
        if (investigacoes.existsByParticipantesPesquisadorId(id)) {
            throw new RecursoEmUsoException(nomeRecurso(), id, "participa de uma investigação");
        }
    }
}
