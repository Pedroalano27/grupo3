package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.api.ApiApplication;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.ObservacaoVisual;
import br.ufg.inf.spd.api.repositorio.RepositorioEstacao;
import br.ufg.inf.spd.api.repositorio.RepositorioEvento;
import br.ufg.inf.spd.api.repositorio.RepositorioObservacao;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.servico.ServicoEstacao;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao;
import br.ufg.inf.spd.desktop.servico.ServicoObservacao;
import br.ufg.inf.spd.desktop.servico.ServicoPesquisador;
import br.ufg.inf.spd.desktop.servico.Validacao;
import br.ufg.inf.spd.integrador.AplicadorDeOperacoes.Resultado;
import br.ufg.inf.spd.integrador.Reconciliador.Item;
import br.ufg.inf.spd.integrador.Reconciliador.Relatorio;
import br.ufg.inf.spd.integrador.destino.DestinoMongo;
import br.ufg.inf.spd.integrador.destino.DestinoSqlite;
import br.ufg.inf.spd.integrador.destino.FabricaMongo;
import br.ufg.inf.spd.integrador.destino.LeitorMongo;
import br.ufg.inf.spd.integrador.destino.LeitorSqlite;
import br.ufg.inf.spd.integrador.transformacao.Transformadores;
import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Reconciliação com os bancos de verdade: um arquivo SQLite com o esquema do desktop e o
 * MongoDB da API em contêiner. As gravações dos dois lados são feitas sem publicar nada, como
 * com o Redis ou o integrador fora do ar. Ignorado sem Docker.
 */
@SpringBootTest(classes = ApiApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Reconciliação com SQLite e MongoDB")
class ReconciliacaoTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    @Autowired
    private MongoTemplate mongoDaApi;

    @Autowired
    private MongoClient cliente;

    @Autowired
    private RepositorioPesquisador pesquisadoresDaApi;

    @Autowired
    private RepositorioEstacao estacoesDaApi;

    @Autowired
    private RepositorioEvento eventosDaApi;

    @Autowired
    private RepositorioObservacao observacoesDaApi;

    @TempDir
    Path pasta;

    /** O "desktop": grava pelos serviços, sem publicador. */
    private BancoDeDados desktop;
    /** A conexão do integrador com o mesmo arquivo. */
    private BancoDeDados banco;
    private LeitorSqlite leitorSqlite;
    private LeitorMongo leitorMongo;
    private TombstonesEmMemoria tombstones;
    private Reconciliador reconciliador;

    @BeforeEach
    void montar() {
        for (String colecao : new String[]{"pesquisadores", "estacoes", "eventos", "observacoes", "investigacoes"}) {
            mongoDaApi.remove(new Query(), colecao);
        }
        Path arquivo = pasta.resolve("spd-desktop.db");
        desktop = BancoDeDados.emArquivo(arquivo);
        EsquemaDominio.inicializar(desktop);
        banco = BancoDeDados.emArquivo(arquivo);

        MongoTemplate mongo = FabricaMongo.criar(cliente, mongoDaApi.getDb().getName());
        Transformadores transformadores = new Transformadores();
        tombstones = new TombstonesEmMemoria();
        AplicadorDeOperacoes aplicador = new AplicadorDeOperacoes(List.of(
                new DestinoSqlite(banco, transformadores), new DestinoMongo(mongo, transformadores)), tombstones);
        leitorSqlite = new LeitorSqlite(banco);
        leitorMongo = new LeitorMongo(mongo);
        reconciliador = new Reconciliador(List.of(leitorSqlite, leitorMongo), aplicador, tombstones);
    }

    @AfterEach
    void fechar() {
        banco.close();
        desktop.close();
    }

    /** Mesmas chaves e mesmos payloads nas cinco raízes. */
    private void bancosIguais() {
        for (Raiz raiz : Raiz.values()) {
            Map<String, ChaveDeVersao> noSqlite = leitorSqlite.chaves(raiz);
            assertThat(noSqlite).as(raiz.entidade()).isEqualTo(leitorMongo.chaves(raiz));
            for (String id : noSqlite.keySet()) {
                assertThat(leitorSqlite.ler(raiz, id)).as(raiz.entidade() + " " + id).isEqualTo(leitorMongo.ler(raiz, id));
            }
        }
    }

    @Test
    @DisplayName("o que foi gravado sem o integrador chega ao outro banco, e as alterações também")
    void gravacoesPerdidas() {
        // desktop: pesquisadora, estação, evento, observação de câmera e investigação com equipe e laudo
        Pesquisador lia = new ServicoPesquisador(desktop).salvar(
                new Pesquisador("Lia", "lia@ufg.br", "UFG - IF", AreaDePesquisa.ATMOSFERA));
        Estacao go = new ServicoEstacao(desktop).salvar(
                new Estacao("GO-01", "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY));
        Evento meteoro = new ServicoEvento(desktop).salvar(
                new Evento("AT-2026-0001", ClassificacaoEvento.METEORO, Instant.parse("2026-12-03T01:10:00Z")));
        Observacao cameraGo = Observacao.camera(Instant.parse("2026-12-03T01:10:05Z"), -16.68, -49.25, go,
                "https://videos.exemplo.org/go-01.mp4");
        cameraGo.setEvento(meteoro);
        cameraGo = new ServicoObservacao(desktop).salvar(cameraGo);
        new ServicoInvestigacao(desktop).salvar(
                new Investigacao("Meteoro de 03/12", meteoro, Instant.parse("2026-12-03T12:00:00Z")),
                List.of(new ServicoInvestigacao.Membro(lia.getId(), PapelNaInvestigacao.LIDER)),
                new ServicoInvestigacao.DadosLaudo("Meteoro esporádico", ClassificacaoEvento.METEORO, 0.75,
                        Instant.parse("2026-12-04T10:00:00Z")),
                new Validacao());

        // API: pesquisadora, estação, evento e duas observações (câmera e visual) do mesmo evento
        var ana = pesquisadoresDaApi.save(new br.ufg.inf.spd.api.modelo.Pesquisador(
                "Ana", "ana@ufg.br", "UFG - IF", AreaDePesquisa.METEOROS));
        var df = estacoesDaApi.save(new br.ufg.inf.spd.api.modelo.Estacao(
                "DF-01", "Brasília", -15.79, -47.88, TipoEstacao.CAMERA_CAMPO_ESTREITO));
        var bolido = eventosDaApi.save(new br.ufg.inf.spd.api.modelo.Evento(
                "AT-2026-0002", ClassificacaoEvento.BOLIDO, Instant.parse("2026-11-30T23:41:00Z")));
        ObservacaoCamera cameraDf = new ObservacaoCamera(Instant.parse("2026-11-30T23:41:12Z"), -15.79, -47.88,
                df.getId(), "https://videos.exemplo.org/df-01.mp4");
        cameraDf.setEventoId(bolido.getId());
        cameraDf.setQuadros(240);
        observacoesDaApi.save(cameraDf);
        ObservacaoVisual visual = new ObservacaoVisual(Instant.parse("2026-11-30T23:41:10Z"), -15.80, -47.90,
                "vigia_do_ceu");
        visual.setEventoId(bolido.getId());
        visual.setMagnitudeEstimada(-6.0);
        observacoesDaApi.save(visual);

        Relatorio primeira = reconciliador.reconciliar();

        assertThat(primeira.completa()).isTrue();
        assertThat(primeira.falhas()).isZero();
        assertThat(primeira.para(Source.BD2)).isEqualTo(5);
        assertThat(primeira.para(Source.BD1)).isEqualTo(5);
        assertThat(primeira.aplicadas()).isEqualTo(10);
        bancosIguais();
        assertThat(observacoesDaApi.findById(cameraGo.getId())).get().isInstanceOf(ObservacaoCamera.class);

        Relatorio segunda = reconciliador.reconciliar();
        assertThat(segunda.itens()).isEmpty();
        assertThat(segunda.iguais()).isEqualTo(10);

        // alterações dos dois lados, ainda sem mensagens
        var liaNaApi = pesquisadoresDaApi.findById(lia.getId()).orElseThrow();
        liaNaApi.setInstituicao("UFG - Instituto de Física");
        pesquisadoresDaApi.save(liaNaApi);
        Pesquisador anaNoDesktop = desktop.repositorio(Pesquisador.class).buscarPorId(ana.getId()).orElseThrow();
        anaNoDesktop.setInstituicao("UFG - Escola de Engenharia");
        new ServicoPesquisador(desktop).salvar(anaNoDesktop);

        Relatorio terceira = reconciliador.reconciliar();

        assertThat(terceira.itens()).extracting(Item::id, Item::tipo, Item::destino, Item::resultado)
                .containsExactlyInAnyOrder(
                        tuple(lia.getId(), OperationType.UPDATE, Source.BD1, Resultado.APLICADA),
                        tuple(ana.getId(), OperationType.UPDATE, Source.BD2, Resultado.APLICADA));
        bancosIguais();
        assertThat(desktop.repositorio(Pesquisador.class).buscarPorId(lia.getId()).orElseThrow().getInstituicao())
                .isEqualTo("UFG - Instituto de Física");
    }

    @Test
    @DisplayName("remoções com tombstone saem do SQLite das filhas para as mães (sem esbarrar no RESTRICT)")
    void remocoesNaOrdemInversa() {
        var df = estacoesDaApi.save(new br.ufg.inf.spd.api.modelo.Estacao(
                "DF-01", "Brasília", -15.79, -47.88, TipoEstacao.CAMERA_CAMPO_ESTREITO));
        var bolido = eventosDaApi.save(new br.ufg.inf.spd.api.modelo.Evento(
                "AT-2026-0002", ClassificacaoEvento.BOLIDO, Instant.parse("2026-11-30T23:41:00Z")));
        ObservacaoCamera camera = new ObservacaoCamera(Instant.parse("2026-11-30T23:41:12Z"), -15.79, -47.88,
                df.getId(), "https://videos.exemplo.org/df-01.mp4");
        camera.setEventoId(bolido.getId());
        camera = observacoesDaApi.save(camera);
        assertThat(reconciliador.reconciliar().aplicadas()).isEqualTo(3);

        // removidas na API; a remoção chegou ao integrador (tombstone), mas não ao SQLite
        tombstones.registrar(Raiz.OBSERVACAO, leitorMongo.chaves(Raiz.OBSERVACAO).get(camera.getId()));
        tombstones.registrar(Raiz.EVENTO, leitorMongo.chaves(Raiz.EVENTO).get(bolido.getId()));
        tombstones.registrar(Raiz.ESTACAO, leitorMongo.chaves(Raiz.ESTACAO).get(df.getId()));
        observacoesDaApi.deleteById(camera.getId());
        eventosDaApi.deleteById(bolido.getId());
        estacoesDaApi.deleteById(df.getId());

        Relatorio relatorio = reconciliador.reconciliar();

        assertThat(relatorio.falhas()).isZero();
        assertThat(relatorio.itens()).extracting(Item::id, Item::tipo, Item::destino, Item::resultado)
                .containsExactly(
                        tuple(camera.getId(), OperationType.DELETE, Source.BD1, Resultado.REMOVIDA),
                        tuple(bolido.getId(), OperationType.DELETE, Source.BD1, Resultado.REMOVIDA),
                        tuple(df.getId(), OperationType.DELETE, Source.BD1, Resultado.REMOVIDA));
        bancosIguais();
        assertThat(leitorSqlite.chaves(Raiz.ESTACAO)).isEmpty();
    }

    @Test
    @DisplayName("e-mail repetido nos dois lados: falha nos dois sentidos, fica no log e o resto converge")
    void colisaoDeEmail() {
        Pesquisador doDesktop = new ServicoPesquisador(desktop).salvar(
                new Pesquisador("Lia", "lia@ufg.br", "UFG - IF", AreaDePesquisa.ATMOSFERA));
        new ServicoEstacao(desktop).salvar(new Estacao("GO-01", "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY));
        var daApi = pesquisadoresDaApi.save(new br.ufg.inf.spd.api.modelo.Pesquisador(
                "Lia Souza", "lia@ufg.br", "UFG", AreaDePesquisa.ATMOSFERA));

        Relatorio relatorio = reconciliador.reconciliar();

        assertThat(relatorio.completa()).isTrue();
        assertThat(relatorio.aplicadas()).as("a estação").isEqualTo(1);
        assertThat(relatorio.itens()).filteredOn(i -> i.falha() != null)
                .extracting(Item::id, Item::destino)
                .containsExactlyInAnyOrder(tuple(doDesktop.getId(), Source.BD2), tuple(daApi.getId(), Source.BD1));
        assertThat(leitorSqlite.chaves(Raiz.ESTACAO)).isEqualTo(leitorMongo.chaves(Raiz.ESTACAO));

        assertThat(reconciliador.reconciliar().falhas()).as("tentadas de novo na rodada seguinte").isEqualTo(2);
    }
}
