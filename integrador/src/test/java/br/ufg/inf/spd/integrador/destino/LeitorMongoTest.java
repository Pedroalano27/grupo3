package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

/** Chave lida do documento cru, sem o mapeamento da API. */
@DisplayName("LeitorMongo: chave de versão do documento cru")
class LeitorMongoTest {

    private static final Instant ALTERADO = Instant.parse("2026-12-02T11:30:00.456Z");

    @Test
    @DisplayName("versão como Integer ou Long e data como Date")
    void tiposDoBson() {
        assertThat(LeitorMongo.chave(new Document("_id", "pesq-ana").append("versao", 3)
                .append("atualizadoEm", Date.from(ALTERADO))))
                .isEqualTo(new ChaveDeVersao("pesq-ana", 3, ALTERADO));
        assertThat(LeitorMongo.chave(new Document("_id", "pesq-ana").append("versao", 3L)
                .append("atualizadoEm", Date.from(ALTERADO))))
                .isEqualTo(new ChaveDeVersao("pesq-ana", 3, ALTERADO));
    }

    @Test
    @DisplayName("sem versão vale 0, sem data vale o início da época, e ObjectId vira texto")
    void camposFaltando() {
        ObjectId id = new ObjectId();
        assertThat(LeitorMongo.chave(new Document("_id", id)))
                .isEqualTo(new ChaveDeVersao(id.toHexString(), 0, Instant.EPOCH));
    }
}
