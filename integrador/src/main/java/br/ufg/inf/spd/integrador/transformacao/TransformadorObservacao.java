package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.ObservacaoVisual;
import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.ObservacaoDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.dominio.TipoObservacao;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Observacao;

import java.util.Objects;

/**
 * Observação: no SQLite é uma linha da tabela única com o discriminador {@code tipo}; no
 * MongoDB é a subclasse do tipo ({@code ObservacaoVisual} ou {@code ObservacaoCamera}), que só
 * leva os campos dele.
 */
public class TransformadorObservacao implements Transformador<ObservacaoDados> {

    @Override
    public Raiz raiz() {
        return Raiz.OBSERVACAO;
    }

    @Override
    public EntidadesDesktop paraDesktop(ObservacaoDados d) {
        Observacao o = Observacao.doTipo(exigirTipo(d));
        o.setId(d.id());
        o.setOcorridaEm(d.ocorridaEm());
        o.setLatitude(d.latitude());
        o.setLongitude(d.longitude());
        o.setDescricao(d.descricao());
        o.setEvento(Referencias.porId(d.eventoId(), Evento::new));
        o.setObservador(d.observador());
        o.setMagnitudeEstimada(d.magnitudeEstimada());
        o.setCor(d.cor());
        o.setDuracaoSegundos(d.duracaoSegundos());
        o.setEstacao(Referencias.porId(d.estacaoId(), Estacao::new));
        o.setUrlVideo(d.urlVideo());
        o.setQuadros(d.quadros());
        o.setFps(d.fps());
        return EntidadesDesktop.so(o);
    }

    @Override
    public DocumentoBase paraApi(ObservacaoDados d) {
        br.ufg.inf.spd.api.modelo.Observacao o;
        if (exigirTipo(d) == TipoObservacao.VISUAL) {
            ObservacaoVisual visual = new ObservacaoVisual();
            visual.setObservador(d.observador());
            visual.setMagnitudeEstimada(d.magnitudeEstimada());
            visual.setCor(d.cor());
            visual.setDuracaoSegundos(d.duracaoSegundos());
            o = visual;
        } else {
            ObservacaoCamera camera = new ObservacaoCamera();
            camera.setEstacaoId(d.estacaoId());
            camera.setUrlVideo(d.urlVideo());
            camera.setQuadros(d.quadros());
            camera.setFps(d.fps());
            o = camera;
        }
        o.setOcorridaEm(d.ocorridaEm());
        o.setLatitude(d.latitude());
        o.setLongitude(d.longitude());
        o.setDescricao(d.descricao());
        o.setEventoId(d.eventoId());
        return Transformador.comChave(d, o);
    }

    private static TipoObservacao exigirTipo(ObservacaoDados d) {
        return Objects.requireNonNull(d.tipo(), "tipo da observação");
    }
}
