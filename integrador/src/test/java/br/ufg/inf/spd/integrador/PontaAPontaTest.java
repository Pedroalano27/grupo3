package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.api.ApiApplication;
import br.ufg.inf.spd.api.integracao.DadosDaApi;
import br.ufg.inf.spd.api.integracao.PublicadorApi;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.comum.redis.PublicacaoEmSegundoPlano;
import br.ufg.inf.spd.comum.redis.RedisConfig;
import br.ufg.inf.spd.comum.redis.RedisPublisher;
import br.ufg.inf.spd.desktop.integracao.DadosDoDesktop;
import br.ufg.inf.spd.desktop.integracao.PublicadorDesktop;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.servico.ServicoPesquisador;
import br.ufg.inf.spd.integrador.destino.FabricaMongo;
import com.mongodb.client.MongoClient;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * O integrador inteiro, como o {@link Main} o monta: Redis, MongoDB com o mapeamento da API e um
 * arquivo SQLite com o esquema do desktop. Ignorado sem Docker.
 *
 * <p>Os três lados ficam como em produção, cada um com a sua conexão: o "desktop" é um
 * {@link BancoDeDados} próprio no mesmo arquivo, com o {@link PublicadorDesktop}; a "API" é o
 * contexto Spring com o {@link PublicadorApi}; o integrador tem o seu {@link BancoDeDados} e o
 * seu {@code MongoTemplate}. Os dois publicadores mandam para o Redis do contêiner. Os casos de
 * erro publicam mensagens montadas à mão, para controlar a ordem de chegada.</p>
 */
@SpringBootTest(classes = {ApiApplication.class, PontaAPontaTest.PublicacaoNoConteiner.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Integrador de ponta a ponta (Redis + MongoDB + SQLite)")
class PontaAPontaTest {

    private static final Duration ESPERA = Duration.ofSeconds(15);

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
            .withExposedPorts(6379);

    /** A publicação da API, apontada para o Redis do contêiner (a padrão fica desligada nos testes). */
    @Configuration(proxyBeanMethods = false)
    static class PublicacaoNoConteiner {
        @Bean(destroyMethod = "close")
        PublicacaoEmSegundoPlano publicacaoDaApi() {
            return publicacaoNoConteiner();
        }

        @Bean
        PublicadorApi publicadorApi(PublicacaoEmSegundoPlano publicacaoDaApi) {
            return new PublicadorApi(publicacaoDaApi::publicar);
        }
    }

    @Autowired
    private MongoTemplate mongoDaApi;

    @Autowired
    private br.ufg.inf.spd.api.servico.ServicoPesquisador pesquisadoresPelaApi;

    @Autowired
    private MongoClient cliente;

    @Autowired
    private RepositorioPesquisador pesquisadoresDaApi;

    @TempDir
    Path pasta;

    private BancoDeDados desktop;
    private PublicacaoEmSegundoPlano publicacaoDoDesktop;
    private BancoDeDados banco;
    private RedisClient redis;
    private StatefulRedisConnection<String, String> conexao;
    private StatefulRedisPubSubConnection<String, String> ouvinte;
    private final AtomicInteger noCanal = new AtomicInteger();
    private Integrador integrador;
    private RedisListenerServer servidor;
    private RedisPublisher publicador;

    private static String uri() {
        return "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
    }

    private static PublicacaoEmSegundoPlano publicacaoNoConteiner() {
        return new PublicacaoEmSegundoPlano(
                () -> new RedisPublisher(uri(), RedisConfig.CRUD_CHANNEL, PublicacaoEmSegundoPlano.TIMEOUT_PADRAO));
    }

    @BeforeEach
    void montar() {
        for (String colecao : new String[]{"pesquisadores", "estacoes", "eventos", "observacoes", "investigacoes"}) {
            mongoDaApi.remove(new Query(), colecao);
        }
        Path arquivo = pasta.resolve("spd-desktop.db");
        desktop = BancoDeDados.emArquivo(arquivo);
        EsquemaDominio.inicializar(desktop);
        publicacaoDoDesktop = publicacaoNoConteiner();
        new PublicadorDesktop(desktop, publicacaoDoDesktop::publicar).registrar();
        banco = BancoDeDados.emArquivo(arquivo);

        redis = RedisClient.create(uri());
        conexao = redis.connect();
        conexao.sync().flushall();
        // um assinante a mais, só para contar o que passa pelo canal (eco)
        ouvinte = redis.connectPubSub();
        ouvinte.addListener(new RedisPubSubAdapter<>() {
            @Override
            public void message(String canal, String mensagem) {
                noCanal.incrementAndGet();
            }
        });
        ouvinte.sync().subscribe(RedisConfig.CRUD_CHANNEL);

        integrador = Main.montar(banco, FabricaMongo.criar(cliente, mongoDaApi.getDb().getName()), conexao);
        integrador.iniciar();
        servidor = new RedisListenerServer(uri(), RedisConfig.CRUD_CHANNEL, integrador);
        servidor.start();
        publicador = new RedisPublisher(uri());
    }

    @AfterEach
    void desmontar() {
        publicador.close();
        publicacaoDoDesktop.close();
        servidor.close();
        integrador.close();
        ouvinte.close();
        conexao.close();
        redis.shutdown();
        banco.close();
        desktop.close();
    }

    @Test
    @DisplayName("gravação na tela do desktop chega à API com a mesma versão e as mesmas datas, sem eco no canal")
    void desktopParaApi() {
        Pesquisador gravada = new ServicoPesquisador(desktop)
                .salvar(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        PesquisadorDados dados = DadosDoDesktop.de(gravada);

        await().atMost(ESPERA).until(() -> pesquisadoresDaApi.existsById(gravada.getId()));
        assertThat(DadosDaApi.de(pesquisadoresDaApi.findById(gravada.getId()).orElseThrow())).isEqualTo(dados);
        // a gravação do integrador no MongoDB não passa pelo PublicadorApi: só a mensagem do desktop
        await().during(Duration.ofSeconds(1)).atMost(ESPERA).until(() -> noCanal.get() == 1);
    }

    @Test
    @DisplayName("criar, alterar e remover pela API chega ao SQLite do desktop, sem eco no canal")
    void apiParaDesktop() {
        br.ufg.inf.spd.api.modelo.Pesquisador criada = pesquisadoresPelaApi.criar(
                new br.ufg.inf.spd.api.modelo.Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        String id = criada.getId();
        await().atMost(ESPERA).until(() -> desktop.repositorio(Pesquisador.class).existe(id));

        criada.setInstituicao("UFG - IF");
        br.ufg.inf.spd.api.modelo.Pesquisador alterada = pesquisadoresPelaApi.atualizar(id, criada);
        await().atMost(ESPERA).until(() -> desktop.repositorio(Pesquisador.class).obter(id).getVersao() == 1);
        assertThat(DadosDoDesktop.de(desktop.repositorio(Pesquisador.class).obter(id)))
                .isEqualTo(DadosDaApi.de(alterada));

        pesquisadoresPelaApi.remover(id);
        await().atMost(ESPERA).until(() -> !desktop.repositorio(Pesquisador.class).existe(id));
        // as gravações do integrador no SQLite não passam pelo PublicadorDesktop: só as 3 da API
        await().during(Duration.ofSeconds(1)).atMost(ESPERA).until(() -> noCanal.get() == 3);
    }

    @Test
    @DisplayName("observação que chega antes da estação: vai para o crud-retry e é aplicada quando a estação chega")
    void referenciaAtrasada() {
        publicador.publishOperation(Raiz.operacao(OperationType.CREATE, Source.BD2, Exemplos.evento()));
        publicador.publishOperation(Raiz.operacao(OperationType.CREATE, Source.BD2, Exemplos.camera()));

        await().atMost(ESPERA).until(() -> conexao.sync().zcard(ReprocessamentoRedis.FILA) == 1);
        assertThat(conexao.sync().hvals(ReprocessamentoRedis.ERROS)).singleElement().asString().contains("FOREIGN KEY");

        publicador.publishOperation(Raiz.operacao(OperationType.CREATE, Source.BD2, Exemplos.estacao()));

        await().atMost(ESPERA).until(() -> banco.repositorio(Observacao.class).existe(Exemplos.CAMERA));
        await().atMost(ESPERA).until(() -> conexao.sync().zcard(ReprocessamentoRedis.FILA) == 0);
        assertThat(conexao.sync().llen(ReprocessamentoRedis.DLQ)).isZero();
    }

    @Test
    @DisplayName("e-mail que já existe no destino com outro id vai direto para a crud-dlq")
    void valorUnicoRepetido() {
        publicador.publishOperation(Raiz.operacao(OperationType.CREATE, Source.BD2, Exemplos.ana(0, Exemplos.CRIADO)));
        PesquisadorDados outra = new PesquisadorDados("pesq-outra", 0, Exemplos.CRIADO, Exemplos.CRIADO, "Outra Ana",
                "ana@ufg.br", "UnB", AreaDePesquisa.ATMOSFERA);
        publicador.publishOperation(Raiz.operacao(OperationType.CREATE, Source.BD2, outra));

        await().atMost(ESPERA).until(() -> conexao.sync().llen(ReprocessamentoRedis.DLQ) == 1);
        assertThat(conexao.sync().lindex(ReprocessamentoRedis.DLQ, 0)).contains("pesq-outra").contains("UNIQUE");
        assertThat(banco.repositorio(Pesquisador.class).existe("pesq-outra")).isFalse();
    }

    @Test
    @DisplayName("remoção apaga no destino e deixa um tombstone de 24 h que barra a gravação atrasada")
    void remocaoComTombstone() {
        publicador.publishOperation(Raiz.operacao(OperationType.CREATE, Source.BD2, Exemplos.ana(0, Exemplos.CRIADO)));
        await().atMost(ESPERA).until(() -> banco.repositorio(Pesquisador.class).existe(Exemplos.ANA));

        publicador.publishOperation(Raiz.operacao(OperationType.DELETE, Source.BD2, Exemplos.ana(1, Exemplos.ALTERADO)));
        await().atMost(ESPERA).until(() -> !banco.repositorio(Pesquisador.class).existe(Exemplos.ANA));
        String tombstone = TombstonesRedis.chave(Raiz.PESQUISADOR, Exemplos.ANA);
        assertThat(conexao.sync().ttl(tombstone)).isBetween(86_000L, 86_400L);

        publicador.publishOperation(Raiz.operacao(OperationType.UPDATE, Source.BD2, Exemplos.ana(1, Exemplos.CRIADO)));
        await().during(Duration.ofSeconds(1)).atMost(ESPERA)
                .until(() -> !banco.repositorio(Pesquisador.class).existe(Exemplos.ANA));
    }
}
