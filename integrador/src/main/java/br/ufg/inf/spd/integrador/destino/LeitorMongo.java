package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.api.integracao.DadosDaApi;
import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.Source;
import com.mongodb.client.model.Projections;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Lê o MongoDB da API (BD2). As chaves vêm de uma consulta só com {@code _id}, {@code versao}
 * e {@code atualizadoEm}, sem montar os documentos; o payload vem do documento lido pelo
 * mapeamento da API (a Observação volta como a subclasse certa) e convertido por
 * {@link DadosDaApi}, o mesmo conversor do publicador da API.
 */
public class LeitorMongo implements LeitorDeBanco {

    private static final String CAMPO_ID = "_id";
    private static final String CAMPO_VERSAO = "versao";
    private static final String CAMPO_ATUALIZADO_EM = "atualizadoEm";

    private final MongoTemplate mongo;

    /**
     * Cria o leitor.
     *
     * @param mongo template montado por {@link FabricaMongo}
     */
    public LeitorMongo(MongoTemplate mongo) {
        this.mongo = Objects.requireNonNull(mongo, "mongo");
    }

    @Override
    public Source banco() {
        return Source.BD2;
    }

    @Override
    public Map<String, ChaveDeVersao> chaves(Raiz raiz) {
        String colecao = mongo.getCollectionName(DestinoMongo.classe(raiz));
        Map<String, ChaveDeVersao> chaves = new HashMap<>();
        for (Document documento : mongo.getCollection(colecao).find()
                .projection(Projections.include(CAMPO_VERSAO, CAMPO_ATUALIZADO_EM))) {
            ChaveDeVersao chave = chave(documento);
            chaves.put(chave.id(), chave);
        }
        return chaves;
    }

    @Override
    public Optional<DadosDeRaiz> ler(Raiz raiz, String id) {
        return Optional.ofNullable(mongo.findById(id, DestinoMongo.classe(raiz))).map(DadosDaApi::de);
    }

    /**
     * Chave de versão de um documento cru. A versão pode vir como {@code Integer} ou
     * {@code Long}; sem ela, vale 0, como em {@link DadosDaApi}. Sem {@code atualizadoEm}
     * (documento inserido fora da API), a chave fica com o início da época e perde para
     * qualquer gravação do outro lado.
     *
     * @param documento documento com {@code _id}, {@code versao} e {@code atualizadoEm}
     * @return a chave
     */
    static ChaveDeVersao chave(Document documento) {
        Object id = documento.get(CAMPO_ID);
        String texto = id instanceof ObjectId objectId ? objectId.toHexString() : String.valueOf(id);
        Number versao = documento.get(CAMPO_VERSAO, Number.class);
        Date atualizadoEm = documento.get(CAMPO_ATUALIZADO_EM, Date.class);
        return new ChaveDeVersao(texto, versao == null ? 0L : versao.longValue(),
                atualizadoEm == null ? Instant.EPOCH : atualizadoEm.toInstant());
    }
}
