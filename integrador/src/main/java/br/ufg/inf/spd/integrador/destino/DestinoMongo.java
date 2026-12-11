package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.modelo.Evento;
import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.integrador.transformacao.Transformadores;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.Date;
import java.util.Objects;

/**
 * MongoDB da API (BD2) como destino. A Investigação é um documento só, com as partes
 * embutidas, então gravar a raiz já grava o agregado inteiro.
 */
public class DestinoMongo implements Destino {

    private final MongoTemplate mongo;
    private final GravadorMongo gravador;
    private final Transformadores transformadores;

    /**
     * Cria o destino.
     *
     * @param mongo           template montado por {@link FabricaMongo}
     * @param transformadores transformadores das raízes
     */
    public DestinoMongo(MongoTemplate mongo, Transformadores transformadores) {
        this.mongo = Objects.requireNonNull(mongo, "mongo");
        this.transformadores = Objects.requireNonNull(transformadores, "transformadores");
        this.gravador = new GravadorMongo(mongo);
    }

    @Override
    public Source banco() {
        return Source.BD2;
    }

    @Override
    public boolean gravar(DadosDeRaiz dados) {
        return gravador.gravarSeMaisNovo(transformadores.paraApi(dados));
    }

    @Override
    public boolean remover(Raiz raiz, ChaveDeVersao chave) {
        // o mapeamento da consulta converte "id" em "_id" do mesmo jeito que na gravação
        Criteria igualOuMaisAntigo = new Criteria().orOperator(
                Criteria.where("versao").lt(chave.versao()),
                Criteria.where("versao").is(chave.versao()).and("atualizadoEm").lte(Date.from(chave.atualizadoEm())));
        Query consulta = new Query(Criteria.where("id").is(chave.id()).andOperator(igualOuMaisAntigo));
        return mongo.remove(consulta, classe(raiz)).getDeletedCount() > 0;
    }

    /**
     * Classe do documento de cada raiz.
     *
     * @param raiz raiz
     * @return o documento da API
     */
    public static Class<? extends DocumentoBase> classe(Raiz raiz) {
        return switch (raiz) {
            case PESQUISADOR -> Pesquisador.class;
            case ESTACAO -> Estacao.class;
            case EVENTO -> Evento.class;
            case OBSERVACAO -> Observacao.class;
            case INVESTIGACAO -> Investigacao.class;
        };
    }
}
