package br.ufg.inf.spd.api.integracao;

import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.modelo.Evento;
import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Laudo;
import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.ObservacaoVisual;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.EstacaoDados;
import br.ufg.inf.spd.comum.dados.EventoDados;
import br.ufg.inf.spd.comum.dados.InvestigacaoDados;
import br.ufg.inf.spd.comum.dados.LaudoDados;
import br.ufg.inf.spd.comum.dados.ObservacaoDados;
import br.ufg.inf.spd.comum.dados.ParticipanteDados;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;

import java.util.List;
import java.util.Objects;

/**
 * Converte os documentos da API no payload plano da mensagem. Os instantes saem truncados em
 * milissegundos (o construtor do payload trunca), a precisão que o MongoDB guarda: o objeto em
 * memória logo depois do {@code save} pode ter microssegundos.
 */
public final class DadosDaApi {

    private DadosDaApi() {
    }

    /**
     * Payload de qualquer raiz da API.
     *
     * @param documento documento gravado
     * @return o payload correspondente
     * @throws IllegalArgumentException se o documento não for de uma raiz conhecida
     */
    public static DadosDeRaiz de(DocumentoBase documento) {
        Objects.requireNonNull(documento, "documento");
        if (documento instanceof Pesquisador p) {
            return de(p);
        }
        if (documento instanceof Estacao e) {
            return de(e);
        }
        if (documento instanceof Evento e) {
            return de(e);
        }
        if (documento instanceof Observacao o) {
            return de(o);
        }
        if (documento instanceof Investigacao i) {
            return de(i);
        }
        throw new IllegalArgumentException("documento sem payload: " + documento.getClass().getName());
    }

    /**
     * Payload de um pesquisador.
     *
     * @param p documento gravado
     * @return o payload
     */
    public static PesquisadorDados de(Pesquisador p) {
        return new PesquisadorDados(p.getId(), versao(p), p.getCriadoEm(), p.getAtualizadoEm(),
                p.getNome(), p.getEmail(), p.getInstituicao(), p.getArea());
    }

    /**
     * Payload de uma estação; o ponto GeoJSON não viaja, só latitude e longitude.
     *
     * @param e documento gravado
     * @return o payload
     */
    public static EstacaoDados de(Estacao e) {
        return new EstacaoDados(e.getId(), versao(e), e.getCriadoEm(), e.getAtualizadoEm(),
                e.getCodigo(), e.getNome(), e.getLatitude(), e.getLongitude(), e.getAltitudeM(), e.getTipo(),
                e.isAtiva());
    }

    /**
     * Payload de um evento.
     *
     * @param e documento gravado
     * @return o payload
     */
    public static EventoDados de(Evento e) {
        return new EventoDados(e.getId(), versao(e), e.getCriadoEm(), e.getAtualizadoEm(),
                e.getCodigo(), e.getClassificacao(), e.getStatus(), e.getInicio(), e.getFim(),
                e.getLatitudeEstimada(), e.getLongitudeEstimada(), e.getMagnitudePico());
    }

    /**
     * Payload de uma observação: a subclasse preenche os campos do seu tipo.
     *
     * @param o documento gravado
     * @return o payload
     */
    public static ObservacaoDados de(Observacao o) {
        ObservacaoVisual visual = o instanceof ObservacaoVisual v ? v : null;
        ObservacaoCamera camera = o instanceof ObservacaoCamera c ? c : null;
        return new ObservacaoDados(o.getId(), versao(o), o.getCriadoEm(), o.getAtualizadoEm(),
                o.getTipo(), o.getOcorridaEm(), o.getLatitude(), o.getLongitude(), o.getDescricao(),
                o.getEventoId(),
                visual == null ? null : visual.getObservador(),
                visual == null ? null : visual.getMagnitudeEstimada(),
                visual == null ? null : visual.getCor(),
                visual == null ? null : visual.getDuracaoSegundos(),
                camera == null ? null : camera.getEstacaoId(),
                camera == null ? null : camera.getUrlVideo(),
                camera == null ? null : camera.getQuadros(),
                camera == null ? null : camera.getFps());
    }

    /**
     * Payload do agregado Investigação, com os participantes e o laudo embutidos.
     *
     * @param i documento gravado
     * @return o payload
     */
    public static InvestigacaoDados de(Investigacao i) {
        List<ParticipanteDados> participantes = i.getParticipantes().stream()
                .map(p -> new ParticipanteDados(p.getId(), p.getPesquisadorId(), p.getPapel()))
                .toList();
        Laudo laudo = i.getLaudo();
        LaudoDados laudoDados = laudo == null ? null : new LaudoDados(laudo.getId(), laudo.getConclusao(),
                laudo.getClassificacaoFinal(), laudo.getConfianca(), laudo.getEmitidoEm());
        return new InvestigacaoDados(i.getId(), versao(i), i.getCriadoEm(), i.getAtualizadoEm(),
                i.getTitulo(), i.getEventoId(), i.getStatus(), i.getAbertaEm(), participantes, laudoDados);
    }

    private static long versao(DocumentoBase documento) {
        return documento.getVersao() == null ? 0L : documento.getVersao();
    }
}
