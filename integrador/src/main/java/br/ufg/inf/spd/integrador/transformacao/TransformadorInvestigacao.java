package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.api.modelo.Participante;
import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.InvestigacaoDados;
import br.ufg.inf.spd.comum.dados.LaudoDados;
import br.ufg.inf.spd.comum.dados.ParticipanteDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Laudo;
import br.ufg.inf.spd.desktop.modelo.Participacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;

import java.util.ArrayList;
import java.util.List;

/**
 * Investigação: o agregado com N:M e 1:1. No MongoDB os participantes e o laudo ficam
 * embutidos no documento; no SQLite viram linhas das tabelas {@code participacao} e
 * {@code laudo}, com os ids que vieram da origem.
 */
public class TransformadorInvestigacao implements Transformador<InvestigacaoDados> {

    @Override
    public Raiz raiz() {
        return Raiz.INVESTIGACAO;
    }

    @Override
    public EntidadesDesktop paraDesktop(InvestigacaoDados d) {
        Investigacao investigacao = new Investigacao(d.titulo(), Referencias.porId(d.eventoId(), Evento::new),
                d.abertaEm());
        investigacao.setId(d.id());
        investigacao.setStatus(d.status());

        List<EntidadeBase> partes = new ArrayList<>();
        for (ParticipanteDados p : d.participantes()) {
            Participacao participacao = new Participacao(investigacao,
                    Referencias.porId(p.pesquisadorId(), Pesquisador::new), p.papel());
            participacao.setId(p.id());
            partes.add(participacao);
        }
        LaudoDados l = d.laudo();
        if (l != null) {
            Laudo laudo = new Laudo(investigacao, l.conclusao(), l.classificacaoFinal(), l.confianca(), l.emitidoEm());
            laudo.setId(l.id());
            partes.add(laudo);
        }
        return new EntidadesDesktop(investigacao, partes);
    }

    @Override
    public DocumentoBase paraApi(InvestigacaoDados d) {
        br.ufg.inf.spd.api.modelo.Investigacao investigacao = new br.ufg.inf.spd.api.modelo.Investigacao(
                d.titulo(), d.eventoId(), d.abertaEm());
        investigacao.setStatus(d.status());
        List<Participante> participantes = new ArrayList<>();
        for (ParticipanteDados p : d.participantes()) {
            Participante participante = new Participante(p.pesquisadorId(), p.papel());
            participante.setId(p.id());
            participantes.add(participante);
        }
        investigacao.setParticipantes(participantes);
        LaudoDados l = d.laudo();
        if (l != null) {
            br.ufg.inf.spd.api.modelo.Laudo laudo = new br.ufg.inf.spd.api.modelo.Laudo(
                    l.conclusao(), l.classificacaoFinal(), l.confianca(), l.emitidoEm());
            laudo.setId(l.id());
            investigacao.setLaudo(laudo);
        }
        return Transformador.comChave(d, investigacao);
    }
}
