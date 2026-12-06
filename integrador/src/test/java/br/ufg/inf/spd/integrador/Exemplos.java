package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.EstacaoDados;
import br.ufg.inf.spd.comum.dados.EventoDados;
import br.ufg.inf.spd.comum.dados.InvestigacaoDados;
import br.ufg.inf.spd.comum.dados.LaudoDados;
import br.ufg.inf.spd.comum.dados.ObservacaoDados;
import br.ufg.inf.spd.comum.dados.ParticipanteDados;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import br.ufg.inf.spd.comum.dominio.StatusInvestigacao;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.comum.dominio.TipoObservacao;

import java.time.Instant;
import java.util.List;

import static br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao.ANALISTA;
import static br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao.LIDER;

/** Payloads de exemplo, com ids fixos e referências coerentes entre si. */
public final class Exemplos {

    /** Instante da criação na origem. */
    public static final Instant CRIADO = Instant.parse("2026-12-01T10:00:00.123Z");
    /** Instante da última alteração na origem. */
    public static final Instant ALTERADO = Instant.parse("2026-12-02T11:30:00.456Z");
    /** Instante do fenômeno. */
    public static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12.250Z");

    public static final String ANA = "pesq-ana";
    public static final String RUI = "pesq-rui";
    public static final String ESTACAO = "est-go01";
    public static final String EVENTO = "evt-0001";
    public static final String CAMERA = "obs-camera";
    public static final String VISUAL = "obs-visual";
    public static final String INVESTIGACAO = "inv-0001";

    private Exemplos() {
    }

    public static PesquisadorDados ana(long versao, Instant alterado) {
        return new PesquisadorDados(ANA, versao, CRIADO, alterado, "Ana", "ana@ufg.br", "UFG",
                AreaDePesquisa.METEOROS);
    }

    public static PesquisadorDados rui() {
        return new PesquisadorDados(RUI, 0, CRIADO, CRIADO, "Rui", "rui@unb.br", "UnB", AreaDePesquisa.ATMOSFERA);
    }

    public static EstacaoDados estacao() {
        return new EstacaoDados(ESTACAO, 1, CRIADO, ALTERADO, "GO-01", "Goiânia", -16.68, -49.25, 750.0,
                TipoEstacao.CAMERA_ALL_SKY, true);
    }

    public static EventoDados evento() {
        return new EventoDados(EVENTO, 0, CRIADO, CRIADO, "AT-2026-0001", ClassificacaoEvento.BOLIDO,
                StatusEvento.CONFIRMADO, MOMENTO, MOMENTO.plusSeconds(4), -16.7, -49.3, -8.5);
    }

    public static ObservacaoDados camera() {
        return new ObservacaoDados(CAMERA, 0, CRIADO, CRIADO, TipoObservacao.CAMERA, MOMENTO, -16.68, -49.25,
                "rastro longo", EVENTO, null, null, null, null, ESTACAO, "https://videos.exemplo.org/b.mp4", 240,
                29.97);
    }

    public static ObservacaoDados visual() {
        return new ObservacaoDados(VISUAL, 2, CRIADO, ALTERADO, TipoObservacao.VISUAL, MOMENTO.plusSeconds(1),
                -16.70, -49.30, null, EVENTO, "astro_go", -6.0, "verde", 2.5, null, null, null, null);
    }

    /** Ana líder, Rui analista, com laudo. */
    public static InvestigacaoDados investigacao(long versao, Instant alterado) {
        return new InvestigacaoDados(INVESTIGACAO, versao, CRIADO, alterado, "Bólido de 30/11", EVENTO,
                StatusInvestigacao.EM_ANDAMENTO, CRIADO,
                List.of(new ParticipanteDados("part-ana", ANA, LIDER), new ParticipanteDados("part-rui", RUI, ANALISTA)),
                new LaudoDados("laudo-1", "Bólido confirmado", ClassificacaoEvento.BOLIDO, 0.9, ALTERADO));
    }

    /** Rui passa a líder, Ana a analista, e o laudo sai. */
    public static InvestigacaoDados investigacaoComTrocaDeLider(long versao, Instant alterado) {
        return new InvestigacaoDados(INVESTIGACAO, versao, CRIADO, alterado, "Bólido de 30/11", EVENTO,
                StatusInvestigacao.EM_ANDAMENTO, CRIADO,
                List.of(new ParticipanteDados("part-ana", ANA, ANALISTA), new ParticipanteDados("part-rui", RUI, LIDER)),
                null);
    }
}
