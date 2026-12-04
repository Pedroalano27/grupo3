package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Registro dos transformadores, um por raiz. */
public final class Transformadores {

    private final Map<Raiz, Transformador<?>> porRaiz = new EnumMap<>(Raiz.class);

    /** Registra os transformadores das cinco raízes. */
    public Transformadores() {
        for (Transformador<?> t : List.of(new TransformadorPesquisador(), new TransformadorEstacao(),
                new TransformadorEvento(), new TransformadorObservacao(), new TransformadorInvestigacao())) {
            porRaiz.put(t.raiz(), t);
        }
    }

    /**
     * Entidades do desktop para o payload.
     *
     * @param dados payload de qualquer raiz
     * @return a raiz e as partes
     */
    public EntidadesDesktop paraDesktop(DadosDeRaiz dados) {
        return de(dados).paraDesktop(dados);
    }

    /**
     * Documento da API para o payload.
     *
     * @param dados payload de qualquer raiz
     * @return o documento, com id, versão e datas da origem
     */
    public DocumentoBase paraApi(DadosDeRaiz dados) {
        return de(dados).paraApi(dados);
    }

    @SuppressWarnings("unchecked")
    private <D extends DadosDeRaiz> Transformador<D> de(D dados) {
        return (Transformador<D>) porRaiz.get(Raiz.dosDados(dados));
    }
}
