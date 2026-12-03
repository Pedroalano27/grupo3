package br.ufg.inf.spd.api.persistencia;

import org.springframework.data.mongodb.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Gera um UUID para documentos gravados sem {@code id}, e para as partes embutidas dos
 * documentos que implementam {@link AgregadoComPartes}.
 *
 * <p>Sem este callback, o MongoDB criaria um {@code ObjectId}, e a mesma entidade teria
 * identificadores de formatos diferentes no SQLite e no MongoDB. Como é um callback do
 * Spring Data, vale para qualquer gravação: pelo serviço, pelo repositório ou pelo
 * {@code MongoTemplate}.</p>
 */
@Component
public class GeradorDeId implements BeforeConvertCallback<DocumentoBase> {

    /** Construtor usado pelo Spring. */
    public GeradorDeId() {
    }

    /**
     * Gera um UUID novo.
     *
     * @return UUID aleatório em texto
     */
    public static String novoId() {
        return UUID.randomUUID().toString();
    }

    @Override
    public DocumentoBase onBeforeConvert(DocumentoBase documento, String colecao) {
        if (documento.getId() == null || documento.getId().isBlank()) {
            documento.setId(novoId());
        }
        if (documento instanceof AgregadoComPartes agregado) {
            agregado.completarIdsDasPartes(GeradorDeId::novoId);
        }
        return documento;
    }
}
