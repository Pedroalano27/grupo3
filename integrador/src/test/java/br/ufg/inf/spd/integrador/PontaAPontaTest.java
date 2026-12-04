package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.api.ApiApplication;
import br.ufg.inf.spd.api.integracao.DadosDaApi;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.comum.redis.RedisConfig;
import br.ufg.inf.spd.comum.redis.RedisPublisher;
import br.ufg.inf.spd.desktop.integracao.DadosDoDesktop;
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
 * arquivo SQLite com o esquema do desktop. As mensagens são publicadas no canal como o desktop e
 * a API publicam. Ignorado sem Docker.
 */
@SpringBootTest(classes = ApiApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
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

    @Autowired
    private MongoTemplate mongoDaApi;

    @Autowired
    private MongoClient cliente;

    @Autowired
    private RepositorioPesquisador pesquisadoresDaApi;

    @TempDir
    Path pasta;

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

    @BeforeEach
    void montar() {
        for (String colecao : new String[]{"pesquisadores", "estacoes", "eventos", "observacoes", "investigacoes"}) {
            mongoDaApi.remove(new Query(), colecao);
        }
        banco = BancoDeDados.emArquivo(pasta.resolve("spd-desktop.db"));
        EsquemaDominio.inicializar(banco);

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
        servidor.close();
        integrador.close();
        ouvinte.close();
        conexao.close();
        redis.shutdown();
        banco.close();
    }

    @Test
    @DisplayName("gravação no desktop chega à API com a mesma versão e as mesmas datas, sem eco no canal")
    void desktopParaApi() {
        Pesquisador gravada = new ServicoPesquisador(banco)
                .salvar(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        PesquisadorDados dados = DadosDoDesktop.de(gravada);

        publicador.publishOperation(Raiz.operacao(OperationType.CREATE, Source.BD1, dados));

        await().atMost(ESPERA).until(() -> pesquisadoresDaApi.existsById(gravada.getId()));
        assertThat(DadosDaApi.de(pesquisadoresDaApi.findById(gravada.getId()).orElseThrow())).isEqualTo(dados);
        await().during(Duration.ofSeconds(1)).atMost(ESPERA).until(() -> noCanal.get() == 1);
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
