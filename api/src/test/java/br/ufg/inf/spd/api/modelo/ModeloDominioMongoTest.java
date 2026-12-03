package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.api.repositorio.RepositorioEstacao;
import br.ufg.inf.spd.api.repositorio.RepositorioInvestigacao;
import br.ufg.inf.spd.api.repositorio.RepositorioObservacao;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Confere o mapeamento do domínio num MongoDB de verdade: índices criados na partida,
 * coleção polimórfica, GeoJSON e ids das partes embutidas.
 *
 * <p>Ignorado quando o Docker não está disponível.</p>
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Modelo de domínio + MongoDB real (Testcontainers)")
class ModeloDominioMongoTest {

    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12.250Z");
    private static final List<String> COLECOES =
            List.of("pesquisadores", "estacoes", "eventos", "observacoes", "investigacoes");

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    @Autowired
    private MongoTemplate mongo;

    @Autowired
    private RepositorioPesquisador pesquisadores;

    @Autowired
    private RepositorioEstacao estacoes;

    @Autowired
    private RepositorioObservacao observacoes;

    @Autowired
    private RepositorioInvestigacao investigacoes;

    @BeforeEach
    void limpar() {
        // remove os documentos e mantém os índices (dropCollection apagaria os índices)
        COLECOES.forEach(colecao -> mongo.remove(new Query(), colecao));
    }

    private List<Document> indices(String colecao) {
        return mongo.getCollection(colecao).listIndexes().into(new ArrayList<>());
    }

    private static String chave(Document indice) {
        return indice.get("key", Document.class).toJson();
    }

    private Document bruto(String colecao, String id) {
        return mongo.getCollection(colecao).find(new Document("_id", id)).first();
    }

    private boolean unico(String colecao, String chave) {
        return indices(colecao).stream()
                .filter(indice -> chave(indice).equals(chave))
                .anyMatch(indice -> Boolean.TRUE.equals(indice.getBoolean("unique")));
    }

    @Test
    @DisplayName("a partida cria os índices declarados, sem duplicar os da coleção polimórfica")
    void indices() {
        assertThat(unico("pesquisadores", "{\"email\": 1}")).isTrue();
        assertThat(indices("pesquisadores")).extracting(ModeloDominioMongoTest::chave)
                .contains("{\"instituicao\": 1}");

        assertThat(unico("estacoes", "{\"codigo\": 1}")).isTrue();
        assertThat(indices("estacoes")).extracting(ModeloDominioMongoTest::chave)
                .contains("{\"localizacao\": \"2dsphere\"}");

        assertThat(unico("eventos", "{\"codigo\": 1}")).isTrue();
        assertThat(indices("eventos")).extracting(ModeloDominioMongoTest::chave)
                .contains("{\"status\": 1, \"inicio\": -1}");

        assertThat(indices("observacoes")).extracting(ModeloDominioMongoTest::chave)
                .containsOnlyOnce(
                        "{\"localizacao\": \"2dsphere\", \"ocorridaEm\": 1}",
                        "{\"eventoId\": 1}",
                        "{\"estacaoId\": 1}");

        assertThat(indices("investigacoes")).extracting(ModeloDominioMongoTest::chave)
                .contains("{\"eventoId\": 1}", "{\"participantes.pesquisadorId\": 1}");
    }

    @Test
    @DisplayName("e-mail repetido (com outra caixa) gera DuplicateKeyException")
    void emailUnico() {
        pesquisadores.save(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));

        Pesquisador repetido = new Pesquisador("Ana B.", "  ANA@UFG.BR ", "UnB", AreaDePesquisa.ATMOSFERA);

        assertThat(repetido.getEmail()).isEqualTo("ana@ufg.br");
        assertThatThrownBy(() -> pesquisadores.save(repetido)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    @DisplayName("a estação grava a posição em GeoJSON na ordem [longitude, latitude]")
    void geoJson() {
        Estacao estacao = estacoes.save(
                new Estacao("go-01", "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY));

        Document localizacao = bruto("estacoes", estacao.getId()).get("localizacao", Document.class);

        assertThat(estacao.getCodigo()).isEqualTo("GO-01");
        assertThat(localizacao.getString("type")).isEqualTo("Point");
        assertThat(localizacao.getList("coordinates", Double.class)).containsExactly(-49.25, -16.68);
    }

    @Test
    @DisplayName("os dois tipos de observação ficam na mesma coleção, com _class e tipo")
    void colecaoPolimorfica() {
        ObservacaoVisual visual = new ObservacaoVisual(MOMENTO, -16.7, -49.3, "astro_ana");
        visual.setCor("verde");
        ObservacaoCamera camera = new ObservacaoCamera(MOMENTO, -15.8, -47.9, "estacao-1",
                "https://videos.exemplo.org/bolido.mp4");
        observacoes.save(visual);
        observacoes.save(camera);

        Document visualBruto = bruto("observacoes", visual.getId());
        Document cameraBruto = bruto("observacoes", camera.getId());

        assertThat(visualBruto.getString("_class")).isEqualTo("VISUAL");
        assertThat(visualBruto.getString("tipo")).isEqualTo("VISUAL");
        assertThat(visualBruto).doesNotContainKey("estacaoId");
        assertThat(cameraBruto.getString("_class")).isEqualTo("CAMERA");
        assertThat(cameraBruto.getString("tipo")).isEqualTo("CAMERA");
        assertThat(cameraBruto).doesNotContainKey("observador");
        assertThat(observacoes.findAll())
                .extracting(observacao -> observacao.getClass().getSimpleName())
                .containsExactlyInAnyOrder("ObservacaoVisual", "ObservacaoCamera");
    }

    @Test
    @DisplayName("um documento gravado fora da API, só com _class, volta como a subclasse certa")
    void leituraPeloAlias() {
        String id = UUID.randomUUID().toString();
        mongo.getCollection("observacoes").insertOne(new Document("_id", id)
                .append("_class", "CAMERA")
                .append("tipo", "CAMERA")
                .append("ocorridaEm", Date.from(MOMENTO))
                .append("latitude", -15.8)
                .append("longitude", -47.9)
                .append("estacaoId", "estacao-1")
                .append("urlVideo", "https://videos.exemplo.org/bolido.mp4")
                .append("versao", 0L));

        Observacao lida = observacoes.findById(id).orElseThrow();

        assertThat(lida).isInstanceOf(ObservacaoCamera.class);
        assertThat(lida.getTipo()).isEqualTo(br.ufg.inf.spd.comum.dominio.TipoObservacao.CAMERA);
        assertThat(((ObservacaoCamera) lida).getEstacaoId()).isEqualTo("estacao-1");
        assertThat(lida.getOcorridaEm()).isEqualTo(MOMENTO);
    }

    @Test
    @DisplayName("a gravação completa os ids do laudo e dos participantes embutidos")
    void idsDasPartesEmbutidas() {
        Investigacao investigacao = new Investigacao("Bólido de 30/11", "evento-1", MOMENTO);
        Participante lider = new Participante("pesquisador-1", PapelNaInvestigacao.LIDER);
        Participante vindoDoSqlite = new Participante("pesquisador-2", PapelNaInvestigacao.ANALISTA);
        vindoDoSqlite.setId("uuid-da-linha-no-sqlite");
        investigacao.setParticipantes(List.of(lider, vindoDoSqlite));
        investigacao.setLaudo(new Laudo("Bólido esporádico.", ClassificacaoEvento.BOLIDO, 0.8, MOMENTO));

        investigacoes.save(investigacao);

        Investigacao lida = investigacoes.findById(investigacao.getId()).orElseThrow();
        assertThat(UUID.fromString(lida.getParticipantes().get(0).getId())).isNotNull();
        assertThat(lida.getParticipantes().get(1).getId()).isEqualTo("uuid-da-linha-no-sqlite");
        assertThat(UUID.fromString(lida.getLaudo().getId())).isNotNull();

        // no BSON, a propriedade "id" de um objeto embutido vira "_id", como na raiz
        Document bruto = bruto("investigacoes", investigacao.getId());
        assertThat(bruto.get("laudo", Document.class).getString("_id")).isEqualTo(lida.getLaudo().getId());
        assertThat(bruto.getList("participantes", Document.class).get(1).getString("_id"))
                .isEqualTo("uuid-da-linha-no-sqlite");
    }

    @Test
    @DisplayName("os métodos exists... encontram as referências usadas na integridade")
    void referencias() {
        ObservacaoVisual visual = new ObservacaoVisual(MOMENTO, -16.7, -49.3, "astro_ana");
        visual.setEventoId("evento-1");
        observacoes.save(visual);
        observacoes.save(new ObservacaoCamera(MOMENTO, -15.8, -47.9, "estacao-1",
                "https://videos.exemplo.org/bolido.mp4"));
        Investigacao investigacao = new Investigacao("Bólido de 30/11", "evento-1", MOMENTO);
        investigacao.setParticipantes(List.of(new Participante("pesquisador-1", PapelNaInvestigacao.LIDER)));
        investigacoes.save(investigacao);

        assertThat(observacoes.existsByEventoId("evento-1")).isTrue();
        assertThat(observacoes.existsByEventoId("evento-2")).isFalse();
        assertThat(observacoes.existsByEstacaoId("estacao-1")).isTrue();
        assertThat(observacoes.existsByEstacaoId("estacao-2")).isFalse();
        assertThat(investigacoes.existsByEventoId("evento-1")).isTrue();
        assertThat(investigacoes.existsByParticipantesPesquisadorId("pesquisador-1")).isTrue();
        assertThat(investigacoes.existsByParticipantesPesquisadorId("pesquisador-2")).isFalse();
    }
}
