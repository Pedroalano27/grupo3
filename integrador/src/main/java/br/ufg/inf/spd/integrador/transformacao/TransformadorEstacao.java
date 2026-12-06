package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.EstacaoDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.desktop.modelo.Estacao;

/** Estação: no MongoDB, latitude e longitude também viram o ponto GeoJSON {@code localizacao}. */
public class TransformadorEstacao implements Transformador<EstacaoDados> {

    @Override
    public Raiz raiz() {
        return Raiz.ESTACAO;
    }

    @Override
    public EntidadesDesktop paraDesktop(EstacaoDados d) {
        Estacao e = new Estacao(d.codigo(), d.nome(), d.latitude(), d.longitude(), d.tipo());
        e.setId(d.id());
        e.setAltitudeM(d.altitudeM());
        e.setAtiva(d.ativa());
        return EntidadesDesktop.so(e);
    }

    @Override
    public DocumentoBase paraApi(EstacaoDados d) {
        // o construtor e os setters de latitude e longitude recalculam a localizacao
        br.ufg.inf.spd.api.modelo.Estacao e = new br.ufg.inf.spd.api.modelo.Estacao(
                d.codigo(), d.nome(), d.latitude(), d.longitude(), d.tipo());
        e.setAltitudeM(d.altitudeM());
        e.setAtiva(d.ativa());
        return Transformador.comChave(d, e);
    }
}
