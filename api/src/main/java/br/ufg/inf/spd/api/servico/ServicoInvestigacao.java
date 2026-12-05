package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Laudo;
import br.ufg.inf.spd.api.modelo.Participante;
import br.ufg.inf.spd.api.repositorio.RepositorioEvento;
import br.ufg.inf.spd.api.repositorio.RepositorioInvestigacao;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Regras do agregado Investigação, com os participantes e o laudo embutidos.
 *
 * <ul>
 *   <li>o {@code eventoId} e cada {@code pesquisadorId} precisam existir (422);</li>
 *   <li>o {@code PUT} da investigação preserva o laudo, que só muda pelo subrecurso;</li>
 *   <li>o {@code PUT} mantém o {@code id} de quem já participava, para que a etapa 2 não
 *       troque o UUID da linha de {@code participacao} no SQLite;</li>
 *   <li>o laudo é gravado e removido pela raiz: lê a investigação, troca o {@code laudo} e
 *       chama {@code save()}, que passa pela versão e pela auditoria do documento;</li>
 *   <li>consulta própria: investigações de que um pesquisador participa.</li>
 * </ul>
 */
@Service
public class ServicoInvestigacao extends ServicoCrud<Investigacao> {

    private final RepositorioInvestigacao investigacoes;
    private final RepositorioEvento eventos;
    private final RepositorioPesquisador pesquisadores;

    /**
     * Cria o serviço.
     *
     * @param investigacoes repositório das investigações
     * @param eventos       repositório dos eventos, para validar {@code eventoId}
     * @param pesquisadores repositório dos pesquisadores, para validar os participantes
     */
    public ServicoInvestigacao(RepositorioInvestigacao investigacoes, RepositorioEvento eventos,
                               RepositorioPesquisador pesquisadores) {
        super(investigacoes, "Investigacao");
        this.investigacoes = investigacoes;
        this.eventos = Objects.requireNonNull(eventos, "eventos");
        this.pesquisadores = Objects.requireNonNull(pesquisadores, "pesquisadores");
    }

    /**
     * Investigações de que o pesquisador participa, das mais recentes para as mais antigas.
     *
     * @param pesquisadorId UUID do pesquisador
     * @return lista, possivelmente vazia
     */
    public List<Investigacao> listarPorPesquisador(String pesquisadorId) {
        return investigacoes.findByParticipantesPesquisadorIdOrderByAbertaEmDesc(
                Objects.requireNonNull(pesquisadorId, "pesquisadorId"));
    }

    /**
     * Laudo da investigação.
     *
     * @param id UUID da investigação
     * @return o laudo
     * @throws RecursoNaoEncontradoException se a investigação não existir ou não tiver laudo
     */
    public Laudo buscarLaudo(String id) {
        Laudo laudo = buscar(id).getLaudo();
        if (laudo == null) {
            throw new RecursoNaoEncontradoException("Laudo", id);
        }
        return laudo;
    }

    /**
     * Emite ou substitui o laudo. Um laudo que já existia mantém o seu {@code id}; sem
     * {@code emitidoEm}, vale o do laudo anterior ou, no primeiro laudo, o instante atual.
     *
     * @param id    UUID da investigação
     * @param laudo novo laudo
     * @return o laudo gravado, com {@code id}
     * @throws RecursoNaoEncontradoException se a investigação não existir
     */
    public Laudo gravarLaudo(String id, Laudo laudo) {
        Objects.requireNonNull(laudo, "laudo");
        Investigacao investigacao = buscar(id);
        Laudo anterior = investigacao.getLaudo();
        laudo.setId(anterior == null ? null : anterior.getId());
        if (laudo.getEmitidoEm() == null) {
            laudo.setEmitidoEm(anterior != null && anterior.getEmitidoEm() != null
                    ? anterior.getEmitidoEm()
                    : Instant.now().truncatedTo(ChronoUnit.MILLIS));
        }
        investigacao.setLaudo(laudo);
        return investigacoes.save(investigacao).getLaudo();
    }

    /**
     * Remove o laudo, mantendo a investigação.
     *
     * @param id UUID da investigação
     * @throws RecursoNaoEncontradoException se a investigação não existir ou não tiver laudo
     */
    public void removerLaudo(String id) {
        Investigacao investigacao = buscar(id);
        if (investigacao.getLaudo() == null) {
            throw new RecursoNaoEncontradoException("Laudo", id);
        }
        investigacao.setLaudo(null);
        investigacoes.save(investigacao);
    }

    @Override
    protected void validarReferencias(Investigacao investigacao) {
        String eventoId = investigacao.getEventoId();
        if (eventoId == null || !eventos.existsById(eventoId)) {
            throw new ReferenciaInexistenteException("eventoId", eventoId);
        }
        List<Participante> participantes = investigacao.getParticipantes();
        for (int i = 0; i < participantes.size(); i++) {
            String pesquisadorId = participantes.get(i).getPesquisadorId();
            if (pesquisadorId == null || !pesquisadores.existsById(pesquisadorId)) {
                throw new ReferenciaInexistenteException("participantes[" + i + "].pesquisadorId", pesquisadorId);
            }
        }
    }

    @Override
    protected void prepararAtualizacao(Investigacao atual, Investigacao novo) {
        novo.setLaudo(atual.getLaudo());
        Map<String, String> idPorPesquisador = new HashMap<>();
        for (Participante participante : atual.getParticipantes()) {
            idPorPesquisador.put(participante.getPesquisadorId(), participante.getId());
        }
        for (Participante participante : novo.getParticipantes()) {
            participante.setId(idPorPesquisador.get(participante.getPesquisadorId()));
        }
    }
}
