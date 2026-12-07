package br.ufg.inf.spd.desktop.integracao;

import br.ufg.inf.spd.comum.dados.EstacaoDados;
import br.ufg.inf.spd.comum.dados.EventoDados;
import br.ufg.inf.spd.comum.dados.InvestigacaoDados;
import br.ufg.inf.spd.comum.dados.LaudoDados;
import br.ufg.inf.spd.comum.dados.ObservacaoDados;
import br.ufg.inf.spd.comum.dados.ParticipanteDados;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Laudo;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Participacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Converte as entidades do desktop no payload plano da mensagem: objetos referenciados viram
 * ids, e a Investigação leva a equipe e o laudo lidos do banco.
 */
public final class DadosDoDesktop {

    private DadosDoDesktop() {
    }

    /**
     * Payload de um pesquisador.
     *
     * @param p pesquisador gravado
     * @return o payload
     */
    public static PesquisadorDados de(Pesquisador p) {
        return new PesquisadorDados(p.getId(), p.getVersao(), p.getCriadoEm(), p.getAtualizadoEm(),
                p.getNome(), p.getEmail(), p.getInstituicao(), p.getArea());
    }

    /**
     * Payload de uma estação.
     *
     * @param e estação gravada
     * @return o payload
     */
    public static EstacaoDados de(Estacao e) {
        return new EstacaoDados(e.getId(), e.getVersao(), e.getCriadoEm(), e.getAtualizadoEm(),
                e.getCodigo(), e.getNome(), e.getLatitude(), e.getLongitude(), e.getAltitudeM(), e.getTipo(),
                e.isAtiva());
    }

    /**
     * Payload de um evento.
     *
     * @param e evento gravado
     * @return o payload
     */
    public static EventoDados de(Evento e) {
        return new EventoDados(e.getId(), e.getVersao(), e.getCriadoEm(), e.getAtualizadoEm(),
                e.getCodigo(), e.getClassificacao(), e.getStatus(), e.getInicio(), e.getFim(),
                e.getLatitudeEstimada(), e.getLongitudeEstimada(), e.getMagnitudePico());
    }

    /**
     * Payload de uma observação, com os campos do outro tipo nulos.
     *
     * @param o observação gravada
     * @return o payload
     */
    public static ObservacaoDados de(Observacao o) {
        return new ObservacaoDados(o.getId(), o.getVersao(), o.getCriadoEm(), o.getAtualizadoEm(),
                o.getTipo(), o.getOcorridaEm(), o.getLatitude(), o.getLongitude(), o.getDescricao(),
                id(o.getEvento()),
                o.getObservador(), o.getMagnitudeEstimada(), o.getCor(), o.getDuracaoSegundos(),
                id(o.getEstacao()), o.getUrlVideo(), o.getQuadros(), o.getFps());
    }

    /**
     * Payload do agregado Investigação, com a equipe (em ordem de id) e o laudo lidos do banco.
     * É o mesmo payload que o desktop publica e que o integrador lê ao reconciliar.
     *
     * @param banco banco do desktop
     * @param i     investigação gravada
     * @return o payload, com a versão e as datas da raiz
     * @throws PersistenciaException se a leitura da equipe ou do laudo falhar
     */
    public static InvestigacaoDados de(BancoDeDados banco, Investigacao i) {
        Objects.requireNonNull(banco, "banco");
        List<Participacao> equipe = consultar(banco, Participacao.class, Participacao.COLUNA_INVESTIGACAO, i.getId());
        equipe.sort(Comparator.comparing(Participacao::getId));
        Laudo laudo = consultar(banco, Laudo.class, Laudo.COLUNA_INVESTIGACAO, i.getId()).stream()
                .findFirst().orElse(null);
        return de(i, equipe, laudo);
    }

    /**
     * Payload do agregado Investigação.
     *
     * @param i     investigação gravada
     * @param equipe participações da investigação
     * @param laudo  laudo, ou {@code null}
     * @return o payload, com a versão e as datas da raiz
     */
    public static InvestigacaoDados de(Investigacao i, List<Participacao> equipe, Laudo laudo) {
        Objects.requireNonNull(equipe, "equipe");
        List<ParticipanteDados> participantes = equipe.stream()
                .map(p -> new ParticipanteDados(p.getId(), id(p.getPesquisador()), p.getPapel()))
                .toList();
        LaudoDados laudoDados = laudo == null ? null : new LaudoDados(laudo.getId(), laudo.getConclusao(),
                laudo.getClassificacaoFinal(), laudo.getConfianca(), laudo.getEmitidoEm());
        return new InvestigacaoDados(i.getId(), i.getVersao(), i.getCriadoEm(), i.getAtualizadoEm(),
                i.getTitulo(), id(i.getEvento()), i.getStatus(), i.getAbertaEm(), participantes, laudoDados);
    }

    private static <E extends EntidadeBase> List<E> consultar(BancoDeDados banco, Class<E> classe, String coluna,
                                                              String valor) {
        try {
            return new ArrayList<>(banco.repositorio(classe).dao().queryForEq(coluna, valor));
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao ler " + classe.getSimpleName() + " da investigação " + valor, e);
        }
    }

    private static String id(EntidadeBase referencia) {
        return referencia == null ? null : referencia.getId();
    }
}
