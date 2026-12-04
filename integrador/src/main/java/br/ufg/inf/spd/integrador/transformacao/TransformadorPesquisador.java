package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;

/** Pesquisador: os campos são os mesmos nos dois modelos. */
public class TransformadorPesquisador implements Transformador<PesquisadorDados> {

    @Override
    public Raiz raiz() {
        return Raiz.PESQUISADOR;
    }

    @Override
    public EntidadesDesktop paraDesktop(PesquisadorDados d) {
        Pesquisador p = new Pesquisador(d.nome(), d.email(), d.instituicao(), d.area());
        p.setId(d.id());
        return EntidadesDesktop.so(p);
    }

    @Override
    public DocumentoBase paraApi(PesquisadorDados d) {
        return Transformador.comChave(d, new br.ufg.inf.spd.api.modelo.Pesquisador(
                d.nome(), d.email(), d.instituicao(), d.area()));
    }
}
