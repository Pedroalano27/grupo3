package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.EventoDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.desktop.modelo.Evento;

/** Evento: os campos são os mesmos nos dois modelos. */
public class TransformadorEvento implements Transformador<EventoDados> {

    @Override
    public Raiz raiz() {
        return Raiz.EVENTO;
    }

    @Override
    public EntidadesDesktop paraDesktop(EventoDados d) {
        Evento e = new Evento(d.codigo(), d.classificacao(), d.inicio());
        e.setId(d.id());
        e.setStatus(d.status());
        e.setFim(d.fim());
        e.setLatitudeEstimada(d.latitudeEstimada());
        e.setLongitudeEstimada(d.longitudeEstimada());
        e.setMagnitudePico(d.magnitudePico());
        return EntidadesDesktop.so(e);
    }

    @Override
    public DocumentoBase paraApi(EventoDados d) {
        br.ufg.inf.spd.api.modelo.Evento e = new br.ufg.inf.spd.api.modelo.Evento(
                d.codigo(), d.classificacao(), d.inicio());
        e.setStatus(d.status());
        e.setFim(d.fim());
        e.setLatitudeEstimada(d.latitudeEstimada());
        e.setLongitudeEstimada(d.longitudeEstimada());
        e.setMagnitudePico(d.magnitudePico());
        return Transformador.comChave(d, e);
    }
}
