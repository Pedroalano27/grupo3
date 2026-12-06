package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.api.ApiApplication;
import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Laudo;
import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.Participante;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.repositorio.RepositorioInvestigacao;
import br.ufg.inf.spd.api.repositorio.RepositorioObservacao;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoClient;
import org.bson.Document;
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

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Teste decisivo da gravação no MongoDB: o integrador, com o mapeamento montado à mão por
 * {@link FabricaMongo}, tem de gravar exatamente o que a API gravaria, e a API tem de ler e
 * continuar alterando o que o integrador gravou.
 *
 * <p>Sobe o contexto Spring da API de verdade, com um MongoDB em contêiner. Cada caso grava pela
 * API, guarda o BSON, apaga o documento e grava o mesmo objeto pelo integrador: os dois BSON
 * precisam ser iguais. Ignorado quando o Docker não está disponível.</p>
 */
@SpringBootTest(classes = ApiApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Gravação no MongoDB com o mapeamento da API (teste decisivo)")
class GravadorMongoTest {

    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12.250Z");
    private static final Instant CRIADO = Instant.parse("2026-12-01T10:00:00.123Z");

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    @Autowired
    private MongoTemplate mongoDaApi;

    @Autowired
    private MongoClient cliente;

    @Autowired
    private RepositorioObservacao observacoes;

    @Autowired
    private RepositorioInvestigacao investigacoes;

    @Autowired
    private RepositorioPesquisador pesquisadores;

    private MongoTemplate mongoDoIntegrador;
    private GravadorMongo gravador;

    @BeforeEach
    void preparar() {
        // remove os documentos e mantém os índices criados pela API na partida
        mongoDaApi.remove(new Query(), "observacoes");
        mongoDaApi.remove(new Query(), "investigacoes");
        mongoDaApi.remove(new Query(), "pesquisadores");
        mongoDoIntegrador = FabricaMongo.criar(cliente, mongoDaApi.getDb().getName());
        gravador = new GravadorMongo(mongoDoIntegrador);
    }

    private Document bruto(String colecao, String id) {
        return mongoDaApi.getCollection(colecao).find(new Document("_id", id)).first();
    }

    private void apagar(String colecao, String id) {
        mongoDaApi.getCollection(colecao).deleteOne(new Document("_id", id));
    }

    private static ObservacaoCamera camera() {
        ObservacaoCamera camera = new ObservacaoCamera(MOMENTO, -15.8, -47.9, "estacao-1",
                "https://videos.exemplo.org/bolido.mp4");
        camera.setEventoId("evento-1");
        camera.setDescricao("Rastro verde de norte para sul");
        camera.setQuadros(240);
        camera.setFps(29.97);
        return camera;
    }

    private static Investigacao investigacao() {
        Investigacao investigacao = new Investigacao("Bólido de 30/11", "evento-1", MOMENTO);
        Participante vindoDoSqlite = new Participante("pesquisador-2", PapelNaInvestigacao.ANALISTA);
        vindoDoSqlite.setId("uuid-da-linha-no-sqlite");
        investigacao.setParticipantes(List.of(
                new Participante("pesquisador-1", PapelNaInvestigacao.LIDER), vindoDoSqlite));
        investigacao.setLaudo(new Laudo("Bólido esporádico.", ClassificacaoEvento.BOLIDO, 0.8, MOMENTO));
        return investigacao;
    }

    @Test
    @DisplayName("observação de câmera: o BSON do integrador é igual ao da API, e os dois leem a subclasse")
    void observacaoCameraIgualAApi() {
        String id = observacoes.save(camera()).getId();
        Document daApi = bruto("observacoes", id);
        Observacao lida = observacoes.findById(id).orElseThrow();
        apagar("observacoes", id);

        assertThat(gravador.converter(lida)).isEqualTo(daApi);
        assertThat(gravador.gravarSeMaisNovo(lida)).isTrue();

        assertThat(bruto("observacoes", id)).isEqualTo(daApi);
        assertThat(observacoes.findById(id).orElseThrow())
                .isInstanceOf(ObservacaoCamera.class)
                .usingRecursiveComparison().isEqualTo(lida);
        assertThat(mongoDoIntegrador.findById(id, Observacao.class)).isInstanceOf(ObservacaoCamera.class);
    }

    @Test
    @DisplayName("investigação com laudo e participantes: BSON igual, versão exata, e a API segue dela")
    void investigacaoComVersaoExata() {
        String id = investigacoes.save(investigacao()).getId();
        Document daApi = bruto("investigacoes", id);
        Investigacao lida = investigacoes.findById(id).orElseThrow();
        apagar("investigacoes", id);

        assertThat(gravador.gravarSeMaisNovo(lida)).isTrue();
        assertThat(bruto("investigacoes", id)).isEqualTo(daApi);

        // a versão e as datas da origem são gravadas como vieram, sem incremento nem auditoria
        lida.setVersao(5L);
        lida.setAtualizadoEm(lida.getAtualizadoEm().plusSeconds(60));
        assertThat(gravador.gravarSeMaisNovo(lida)).isTrue();
        Document comVersao = bruto("investigacoes", id);
        assertThat(comVersao.getLong("versao")).isEqualTo(5L);
        assertThat(comVersao.getDate("criadoEm")).isEqualTo(Date.from(lida.getCriadoEm()));
        assertThat(comVersao.getDate("atualizadoEm")).isEqualTo(Date.from(lida.getAtualizadoEm()));

        // a API lê a versão 5, com laudo e participantes, e a próxima gravação dela vai para 6
        Investigacao pelaApi = investigacoes.findById(id).orElseThrow();
        assertThat(pelaApi).usingRecursiveComparison().isEqualTo(lida);
        pelaApi.setTitulo("Bólido de 30/11 (revisado)");
        assertThat(investigacoes.save(pelaApi).getVersao()).isEqualTo(6L);
        assertThat(bruto("investigacoes", id).getLong("versao")).isEqualTo(6L);
        assertThat(bruto("investigacoes", id).getDate("criadoEm")).isEqualTo(Date.from(lida.getCriadoEm()));
    }

    @Test
    @DisplayName("investigação montada do zero, como o transformador fará: os ids das partes vêm da origem")
    void investigacaoMontadaDoZero() {
        // sem passar pela API: o GeradorDeId dela não roda no template do integrador
        Investigacao origem = investigacao();
        String id = UUID.randomUUID().toString();
        origem.setId(id);
        origem.setVersao(2L);
        origem.setCriadoEm(CRIADO);
        origem.setAtualizadoEm(CRIADO.plusSeconds(30));
        origem.getParticipantes().get(0).setId("uuid-da-participacao-1");
        origem.getLaudo().setId("uuid-do-laudo");

        assertThat(gravador.gravarSeMaisNovo(origem)).isTrue();

        Investigacao pelaApi = investigacoes.findById(id).orElseThrow();
        assertThat(pelaApi).usingRecursiveComparison().isEqualTo(origem);
        assertThat(pelaApi.getLaudo().getId()).isEqualTo("uuid-do-laudo");
        assertThat(pelaApi.getParticipantes()).extracting(Participante::getId)
                .containsExactly("uuid-da-participacao-1", "uuid-da-linha-no-sqlite");
        Document bruto = bruto("investigacoes", id);
        assertThat(bruto.get("laudo", Document.class).getString("_id")).isEqualTo("uuid-do-laudo");
        assertThat(bruto.getLong("versao")).isEqualTo(2L);
    }

    @Test
    @DisplayName("e-mail repetido em outro documento não é descarte: o erro sobe para ir à fila de falhas")
    void unicoDeOutroDocumento() {
        pesquisadores.save(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        Pesquisador outro = new Pesquisador("Ana B.", "ana@ufg.br", "UnB", AreaDePesquisa.ATMOSFERA);
        outro.setId(UUID.randomUUID().toString());
        outro.setVersao(0L);
        outro.setCriadoEm(CRIADO);
        outro.setAtualizadoEm(CRIADO);

        MongoWriteException erro = catchThrowableOfType(MongoWriteException.class,
                () -> gravador.gravarSeMaisNovo(outro));

        assertThat(erro).isNotNull();
        assertThat(erro.getError().getCategory()).isEqualTo(ErrorCategory.DUPLICATE_KEY);
        assertThat(erro.getError().getMessage()).contains("email").doesNotContain("index: _id_ ");
        assertThat(bruto("pesquisadores", outro.getId())).isNull();
    }

    @Test
    @DisplayName("só grava chave mais nova: a versão vem antes da data, e no empate fica o que o MongoDB tem")
    void regraDaVersao() {
        ObservacaoCamera origem = camera();
        String id = UUID.randomUUID().toString();
        origem.setId(id);
        origem.setVersao(3L);
        origem.setCriadoEm(CRIADO);
        origem.setAtualizadoEm(CRIADO.plusSeconds(10));
        assertThat(gravador.gravarSeMaisNovo(origem)).as("documento novo").isTrue();

        origem.setDescricao("empate total");
        assertThat(gravador.gravarSeMaisNovo(origem)).as("empate total").isFalse();

        origem.setVersao(2L);
        origem.setAtualizadoEm(CRIADO.plusSeconds(99));
        origem.setDescricao("versão menor, data maior");
        assertThat(gravador.gravarSeMaisNovo(origem)).as("versão menor").isFalse();

        origem.setVersao(3L);
        origem.setAtualizadoEm(CRIADO.plusSeconds(5));
        origem.setDescricao("mesma versão, data menor");
        assertThat(gravador.gravarSeMaisNovo(origem)).as("mesma versão, data menor").isFalse();
        assertThat(bruto("observacoes", id).getString("descricao")).isEqualTo("Rastro verde de norte para sul");

        origem.setAtualizadoEm(CRIADO.plusSeconds(20));
        origem.setDescricao("mesma versão, data maior");
        assertThat(gravador.gravarSeMaisNovo(origem)).as("mesma versão, data maior").isTrue();

        origem.setVersao(4L);
        origem.setAtualizadoEm(CRIADO.plusSeconds(1));
        origem.setDescricao("versão maior, data menor");
        assertThat(gravador.gravarSeMaisNovo(origem)).as("versão maior").isTrue();

        Document gravado = bruto("observacoes", id);
        assertThat(gravado.getLong("versao")).isEqualTo(4L);
        assertThat(gravado.getString("descricao")).isEqualTo("versão maior, data menor");
        assertThat(gravado.getDate("criadoEm")).isEqualTo(Date.from(CRIADO));
    }
}
