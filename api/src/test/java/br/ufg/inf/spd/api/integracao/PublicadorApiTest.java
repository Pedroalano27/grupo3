package br.ufg.inf.spd.api.integracao;

import br.ufg.inf.spd.api.exemplo.DocumentoExemplo;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.mapping.event.AfterSaveEvent;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@DisplayName("PublicadorApi (sem Spring)")
class PublicadorApiTest {

    private static final Instant MOMENTO = Instant.parse("2026-12-04T12:00:00.123Z");

    private static Pesquisador ana(long versao) {
        Pesquisador ana = new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS);
        ana.setId("pesq-ana");
        ana.setVersao(versao);
        ana.setCriadoEm(MOMENTO);
        ana.setAtualizadoEm(MOMENTO);
        return ana;
    }

    private static AfterSaveEvent<DocumentoBase> salvo(DocumentoBase documento) {
        return new AfterSaveEvent<>(documento, new Document(), "colecao");
    }

    @Test
    @DisplayName("versão 0 vira CREATE e as demais UPDATE")
    void createOuUpdate() {
        List<CrudOperation> enviadas = new ArrayList<>();
        PublicadorApi publicador = new PublicadorApi(enviadas::add);

        publicador.onAfterSave(salvo(ana(0)));
        publicador.onAfterSave(salvo(ana(3)));

        assertThat(enviadas).extracting(CrudOperation::operation)
                .containsExactly(OperationType.CREATE, OperationType.UPDATE);
    }

    @Test
    @DisplayName("documento que não é raiz é ignorado; falha no envio não chega a quem gravou")
    void ignoraEToleraFalhas() {
        List<CrudOperation> enviadas = new ArrayList<>();
        new PublicadorApi(enviadas::add).onAfterSave(salvo(new DocumentoExemplo("Mesa", 2)));
        assertThat(enviadas).isEmpty();

        PublicadorApi quebrado = new PublicadorApi(op -> {
            throw new IllegalStateException("Redis fora do ar");
        });
        assertThatCode(() -> quebrado.onAfterSave(salvo(ana(0)))).doesNotThrowAnyException();
        Pesquisador semDatas = new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS);
        semDatas.setId("pesq-ana");
        assertThatCode(() -> new PublicadorApi(enviadas::add).removido(semDatas))
                .as("payload inválido também só vai para o log").doesNotThrowAnyException();
    }
}
