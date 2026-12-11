package br.ufg.inf.spd.api;

import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.modelo.Evento;
import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Laudo;
import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.ObservacaoVisual;
import br.ufg.inf.spd.api.modelo.Participante;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.servico.RecursoEmUsoException;
import br.ufg.inf.spd.api.servico.ServicoEstacao;
import br.ufg.inf.spd.api.servico.ServicoEvento;
import br.ufg.inf.spd.api.servico.ServicoInvestigacao;
import br.ufg.inf.spd.api.servico.ServicoObservacao;
import br.ufg.inf.spd.api.servico.ServicoPesquisador;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Consultas próprias e regras de integridade das cinco raízes com um MongoDB de verdade
 * (Testcontainers), incluindo o caminho HTTP completo. Ignorado sem Docker.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Consultas e integridade do domínio + MongoDB real (Testcontainers)")
class ConsultasDominioMongoTest {

    /** Centro das buscas: Goiânia. */
    private static final double LAT = -16.68;
    private static final double LON = -49.25;
    /** Graus de latitude por km numa esfera de 6371 km. */
    private static final double GRAU_POR_KM = 1 / 111.195;
    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12Z");
    private static final List<String> COLECOES =
            List.of("pesquisadores", "estacoes", "eventos", "observacoes", "investigacoes");

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private ServicoPesquisador pesquisadores;
    @Autowired
    private ServicoEstacao estacoes;
    @Autowired
    private ServicoEvento eventos;
    @Autowired
    private ServicoObservacao observacoes;
    @Autowired
    private ServicoInvestigacao investigacoes;

    @BeforeEach
    void limpar() {
        // remove os documentos e mantém os índices (dropCollection apagaria o 2dsphere)
        COLECOES.forEach(colecao -> mongo.getCollection(colecao).deleteMany(new org.bson.Document()));
    }

    private Estacao estacaoAoNorte(String codigo, double km) {
        return estacoes.criar(new Estacao(codigo, "Estação " + codigo, LAT + km * GRAU_POR_KM, LON,
                TipoEstacao.CAMERA_ALL_SKY));
    }

    private Evento evento(String codigo, StatusEvento status, Instant inicio) {
        Evento evento = new Evento(codigo, ClassificacaoEvento.BOLIDO, inicio);
        evento.setStatus(status);
        return eventos.criar(evento);
    }

    private Pesquisador pesquisador(String nome, String instituicao) {
        return pesquisadores.criar(new Pesquisador(nome, nome.toLowerCase() + "@exemplo.org", instituicao,
                AreaDePesquisa.METEOROS));
    }

    @Test
    @DisplayName("pesquisadores por instituição, em ordem de nome")
    void pesquisadoresPorInstituicao() {
        pesquisador("Rui", "UFG");
        pesquisador("Ana", "UFG");
        pesquisador("Bia", "UnB");

        assertThat(pesquisadores.listarPorInstituicao("UFG")).extracting(Pesquisador::getNome)
                .containsExactly("Ana", "Rui");
    }

    @Test
    @DisplayName("estações num raio de 10 km: a de 9 km entra, a de 11 km fica fora; ordem por distância")
    void estacoesProximas() {
        estacaoAoNorte("GO-09", 9);
        estacaoAoNorte("GO-11", 11);
        estacaoAoNorte("GO-02", 2);

        assertThat(estacoes.listarProximas(LAT, LON, 10)).extracting(Estacao::getCodigo)
                .containsExactly("GO-02", "GO-09");
    }

    @Test
    @DisplayName("observações num raio e numa janela de tempo")
    void observacoesProximas() {
        ObservacaoVisual dentro = new ObservacaoVisual(MOMENTO, LAT + 5 * GRAU_POR_KM, LON, "a");
        ObservacaoVisual longe = new ObservacaoVisual(MOMENTO, LAT + 30 * GRAU_POR_KM, LON, "b");
        ObservacaoVisual cedo = new ObservacaoVisual(MOMENTO.minusSeconds(3600), LAT, LON, "c");
        ObservacaoVisual antes = new ObservacaoVisual(MOMENTO.minusSeconds(60), LAT, LON, "d");
        List.of(dentro, longe, cedo, antes).forEach(observacoes::criar);

        List<Observacao> achadas = observacoes.listarProximas(LAT, LON, 20,
                MOMENTO.minusSeconds(600), MOMENTO.plusSeconds(600));

        assertThat(achadas).extracting(o -> ((ObservacaoVisual) o).getObservador()).containsExactly("d", "a");
        assertThat(observacoes.listarProximas(LAT, LON, 20, null, null)).hasSize(3);
    }

    @Test
    @DisplayName("eventos por situação e período, do início mais recente para o mais antigo")
    void eventosPorStatusEPeriodo() {
        evento("AT-2026-0001", StatusEvento.ABERTO, Instant.parse("2026-10-15T00:00:00Z"));
        evento("AT-2026-0002", StatusEvento.ABERTO, Instant.parse("2026-11-10T00:00:00Z"));
        evento("AT-2026-0003", StatusEvento.CONFIRMADO, Instant.parse("2026-11-20T00:00:00Z"));
        evento("AT-2026-0004", StatusEvento.ABERTO, Instant.parse("2026-11-25T00:00:00Z"));
        Instant de = Instant.parse("2026-11-01T00:00:00Z");
        Instant ate = Instant.parse("2026-11-30T00:00:00Z");

        assertThat(eventos.listarPor(StatusEvento.ABERTO, de, ate)).extracting(Evento::getCodigo)
                .containsExactly("AT-2026-0004", "AT-2026-0002");
        assertThat(eventos.listarPor(null, de, null)).hasSize(3);
        assertThat(eventos.listarPor(StatusEvento.CONFIRMADO, null, null)).hasSize(1);
    }

    @Test
    @DisplayName("investigações por pesquisador, pelo campo embutido")
    void investigacoesPorPesquisador() {
        Evento evento = evento("AT-2026-0001", StatusEvento.ABERTO, MOMENTO);
        Pesquisador ana = pesquisador("Ana", "UFG");
        Pesquisador rui = pesquisador("Rui", "UFG");
        Investigacao primeira = new Investigacao("Primeira", evento.getId(), MOMENTO);
        primeira.setParticipantes(List.of(new Participante(ana.getId(), PapelNaInvestigacao.LIDER)));
        Investigacao segunda = new Investigacao("Segunda", evento.getId(), MOMENTO.plusSeconds(60));
        segunda.setParticipantes(List.of(new Participante(rui.getId(), PapelNaInvestigacao.LIDER),
                new Participante(ana.getId(), PapelNaInvestigacao.ANALISTA)));
        investigacoes.criar(primeira);
        investigacoes.criar(segunda);

        assertThat(investigacoes.listarPorPesquisador(ana.getId())).extracting(Investigacao::getTitulo)
                .containsExactly("Segunda", "Primeira");
        assertThat(investigacoes.listarPorPesquisador(rui.getId())).hasSize(1);
    }

    @Test
    @DisplayName("laudo pela raiz: a versão sobe, o PUT da investigação preserva o laudo, o DELETE o tira")
    void laudoPelaRaiz() {
        Evento evento = evento("AT-2026-0001", StatusEvento.ABERTO, MOMENTO);
        Pesquisador ana = pesquisador("Ana", "UFG");
        Investigacao investigacao = new Investigacao("Bólido", evento.getId(), MOMENTO);
        investigacao.setParticipantes(List.of(new Participante(ana.getId(), PapelNaInvestigacao.LIDER)));
        String id = investigacoes.criar(investigacao).getId();

        Laudo emitido = investigacoes.gravarLaudo(id, new Laudo("Bólido", ClassificacaoEvento.BOLIDO, 0.8, null));
        assertThat(emitido.getId()).isNotBlank();
        assertThat(investigacoes.buscar(id).getVersao()).isEqualTo(1L);

        Investigacao corpo = new Investigacao("Bólido (revisto)", evento.getId(), MOMENTO);
        corpo.setParticipantes(List.of(new Participante(ana.getId(), PapelNaInvestigacao.LIDER)));
        investigacoes.atualizar(id, corpo);
        Investigacao relida = investigacoes.buscar(id);
        assertThat(relida.getLaudo()).extracting(Laudo::getId).isEqualTo(emitido.getId());
        assertThat(relida.getVersao()).isEqualTo(2L);

        investigacoes.removerLaudo(id);
        assertThat(investigacoes.buscar(id).getLaudo()).isNull();
    }

    @Test
    @DisplayName("remoções recusadas enquanto houver referência")
    void integridadeNaRemocao() {
        Estacao estacao = estacaoAoNorte("GO-01", 0);
        Evento evento = evento("AT-2026-0001", StatusEvento.ABERTO, MOMENTO);
        ObservacaoCamera camera = new ObservacaoCamera(MOMENTO, LAT, LON, estacao.getId(), "https://exemplo.org/v.mp4");
        camera.setEventoId(evento.getId());
        observacoes.criar(camera);

        assertThatThrownBy(() -> estacoes.remover(estacao.getId())).isInstanceOf(RecursoEmUsoException.class);
        assertThatThrownBy(() -> eventos.remover(evento.getId())).isInstanceOf(RecursoEmUsoException.class);
    }

    @Test
    @DisplayName("fluxo HTTP: estação, observação de câmera, busca por raio, 422 e 409")
    void fluxoHttp() throws Exception {
        String estacao = mvc.perform(post("/api/estacoes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"codigo":"go-01","nome":"Goiânia","latitude":-16.68,"longitude":-49.25,
                         "tipo":"CAMERA_ALL_SKY"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value("GO-01"))
                .andReturn().getResponse().getHeader("Location");
        String estacaoId = estacao.substring(estacao.lastIndexOf('/') + 1);

        mvc.perform(post("/api/observacoes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"tipo":"CAMERA","ocorridaEm":"2026-11-30T23:41:12Z","latitude":-16.70,
                         "longitude":-49.26,"estacaoId":"%s","urlVideo":"https://exemplo.org/v.mp4"}"""
                        .formatted(estacaoId)))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/observacoes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"tipo":"CAMERA","ocorridaEm":"2026-11-30T23:41:12Z","latitude":-16.70,
                         "longitude":-49.26,"estacaoId":"nao-existe","urlVideo":"https://exemplo.org/v.mp4"}"""))
                .andExpect(status().is(422));

        mvc.perform(get("/api/observacoes/proximas").param("lat", "-16.68").param("lon", "-49.25")
                        .param("raioKm", "5").param("de", "2026-11-30T23:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("CAMERA"))
                .andExpect(jsonPath("$[0].estacaoId").value(estacaoId));

        mvc.perform(delete("/api/estacoes/" + estacaoId)).andExpect(status().isConflict());

        mvc.perform(put("/api/estacoes/" + estacaoId).contentType(MediaType.APPLICATION_JSON).content("""
                        {"codigo":"GO-01","nome":"Goiânia (UFG)","latitude":-16.68,"longitude":-49.25,
                         "tipo":"CAMERA_ALL_SKY","versao":0}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versao").value(1));
    }
}
