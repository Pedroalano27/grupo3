package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.api.ApiApplication;
import br.ufg.inf.spd.api.integracao.DadosDaApi;
import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.repositorio.RepositorioInvestigacao;
import br.ufg.inf.spd.api.repositorio.RepositorioObservacao;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.integrador.Exemplos;
import br.ufg.inf.spd.integrador.transformacao.Transformadores;
import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O integrador grava e remove no MongoDB a partir do payload, e a API lê e continua alterando o
 * que ele gravou. Sobe o contexto da API com um MongoDB em contêiner; ignorado sem Docker.
 */
@SpringBootTest(classes = ApiApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("DestinoMongo: payload → documento da API, versão e remoção")
class DestinoMongoTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    @Autowired
    private MongoTemplate mongoDaApi;

    @Autowired
    private MongoClient cliente;

    @Autowired
    private RepositorioInvestigacao investigacoes;

    @Autowired
    private RepositorioObservacao observacoes;

    private DestinoMongo destino;

    @BeforeEach
    void preparar() {
        mongoDaApi.remove(new Query(), "investigacoes");
        mongoDaApi.remove(new Query(), "observacoes");
        destino = new DestinoMongo(FabricaMongo.criar(cliente, mongoDaApi.getDb().getName()), new Transformadores());
    }

    @Test
    @DisplayName("a investigação chega com equipe e laudo embutidos, e a API continua a numeração da versão")
    void investigacaoLidaPelaApi() {
        assertThat(destino.gravar(Exemplos.investigacao(5, Exemplos.ALTERADO))).isTrue();

        Investigacao lida = investigacoes.findById(Exemplos.INVESTIGACAO).orElseThrow();
        assertThat(DadosDaApi.de(lida)).isEqualTo(Exemplos.investigacao(5, Exemplos.ALTERADO));

        lida.setTitulo("Bólido de 30/11 (revisto)");
        assertThat(investigacoes.save(lida).getVersao()).isEqualTo(6);
    }

    @Test
    @DisplayName("a observação de câmera volta como ObservacaoCamera, com o ponto GeoJSON")
    void observacaoPolimorfica() {
        destino.gravar(Exemplos.camera());

        Observacao lida = observacoes.findById(Exemplos.CAMERA).orElseThrow();
        assertThat(lida).isInstanceOf(ObservacaoCamera.class);
        assertThat(lida.getLocalizacao().getX()).isEqualTo(-49.25);
    }

    @Test
    @DisplayName("chave igual não regrava; remoção com chave antiga não remove, com a atual remove")
    void versaoERemocao() {
        destino.gravar(Exemplos.investigacao(5, Exemplos.ALTERADO));
        assertThat(destino.gravar(Exemplos.investigacao(5, Exemplos.ALTERADO))).isFalse();

        assertThat(destino.remover(Raiz.INVESTIGACAO, Exemplos.investigacao(4, Exemplos.ALTERADO).chave())).isFalse();
        assertThat(investigacoes.existsById(Exemplos.INVESTIGACAO)).isTrue();

        assertThat(destino.remover(Raiz.INVESTIGACAO, Exemplos.investigacao(5, Exemplos.ALTERADO).chave())).isTrue();
        assertThat(investigacoes.existsById(Exemplos.INVESTIGACAO)).isFalse();
    }
}
