package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.Date;
import java.util.Objects;

/**
 * Grava documentos da API no MongoDB (BD2) com a versão e as datas da origem.
 *
 * <p>Não passa pelo {@code save} do Spring Data, que conferiria e incrementaria a versão e
 * preencheria as datas pela auditoria. O documento é convertido pelo mesmo mapeamento da API e
 * gravado com um único {@code replaceOne} condicional, com {@code upsert}:</p>
 * <ul>
 *   <li>o filtro só encontra o documento se a chave ({@code versao}, {@code atualizadoEm}) gravada
 *       for estritamente menor que a da operação;</li>
 *   <li>se o documento não existe, o {@code upsert} o cria;</li>
 *   <li>se existe com chave igual ou maior, o filtro não o encontra, o {@code upsert} tenta
 *       inserir o mesmo {@code _id} e o MongoDB recusa com chave duplicada no índice
 *       {@code _id_}: a operação é descartada.</li>
 * </ul>
 * <p>Chave duplicada em outro índice único (o e-mail do pesquisador, o código da estação) não é
 * descarte: sai como {@link MongoWriteException}, porque tentar de novo não resolve.</p>
 * <p>Ler, comparar e gravar acontecem numa única operação no servidor, então uma gravação da API
 * entre a leitura e a escrita não é sobrescrita.</p>
 */
public class GravadorMongo {

    private static final String CAMPO_ID = "_id";
    private static final String CAMPO_VERSAO = "versao";
    private static final String CAMPO_ATUALIZADO_EM = "atualizadoEm";

    private final MongoTemplate mongo;

    /**
     * Cria o gravador.
     *
     * @param mongo template montado por {@link FabricaMongo}
     */
    public GravadorMongo(MongoTemplate mongo) {
        this.mongo = Objects.requireNonNull(mongo, "mongo");
    }

    /**
     * Converte o documento para BSON exatamente como a API o gravaria, com {@code _class}.
     *
     * @param documento documento da API, com id, versão e datas preenchidos
     * @return o BSON correspondente
     */
    public Document converter(DocumentoBase documento) {
        Document bson = new Document();
        mongo.getConverter().write(documento, bson);
        return bson;
    }

    /**
     * Grava o documento se a chave dele for mais nova que a do documento gravado.
     *
     * @param documento documento com id, versão e datas copiados da origem
     * @return {@code true} se gravou; {@code false} se o destino já tinha chave igual ou maior
     * @throws MongoWriteException se outro índice único recusar o documento, entre outros erros
     */
    public boolean gravarSeMaisNovo(DocumentoBase documento) {
        exigirChave(documento);
        Document bson = converter(documento);
        String colecao = mongo.getCollectionName(documento.getClass());
        Date atualizadoEm = Date.from(documento.getAtualizadoEm());
        Bson maisAntigo = Filters.or(
                Filters.lt(CAMPO_VERSAO, documento.getVersao()),
                Filters.and(Filters.eq(CAMPO_VERSAO, documento.getVersao()),
                        Filters.lt(CAMPO_ATUALIZADO_EM, atualizadoEm)));
        // o _id do BSON já convertido: um texto com cara de ObjectId seria gravado como ObjectId
        Bson filtro = Filters.and(Filters.eq(CAMPO_ID, bson.get(CAMPO_ID)), maisAntigo);
        try {
            mongo.getCollection(colecao).replaceOne(filtro, bson, new ReplaceOptions().upsert(true));
            return true;
        } catch (MongoWriteException e) {
            if (colisaoNoId(e)) {
                return false;
            }
            throw e;
        }
    }

    /**
     * Diz se a chave duplicada é a do próprio {@code _id}, que significa "o destino já tem chave
     * igual ou maior". Duplicidade em outro índice único (e-mail, código) é erro de dado e sobe
     * para quem chamou.
     */
    private static boolean colisaoNoId(MongoWriteException e) {
        String mensagem = e.getError().getMessage();
        return e.getError().getCategory() == ErrorCategory.DUPLICATE_KEY
                && mensagem != null && mensagem.contains("index: _id_ ");
    }

    private static void exigirChave(DocumentoBase documento) {
        Objects.requireNonNull(documento, "documento");
        Objects.requireNonNull(documento.getId(), "id");
        Objects.requireNonNull(documento.getVersao(), "versao");
        Objects.requireNonNull(documento.getCriadoEm(), "criadoEm");
        Objects.requireNonNull(documento.getAtualizadoEm(), "atualizadoEm");
    }
}
