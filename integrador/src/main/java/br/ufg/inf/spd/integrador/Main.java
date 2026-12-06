package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.redis.RedisConfig;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.integrador.destino.DestinoMongo;
import br.ufg.inf.spd.integrador.destino.DestinoSqlite;
import br.ufg.inf.spd.integrador.destino.FabricaMongo;
import br.ufg.inf.spd.integrador.transformacao.Transformadores;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Executa o integrador até o processo receber Ctrl+C.
 *
 * <p>Configuração:</p>
 * <ul>
 *   <li>SQLite do desktop (BD1): {@code -Dspd.db=caminho} ou a variável {@code SPD_DB}, a
 *       mesma que o desktop lê; sem elas, {@code -Dspd.db.padrao} (o {@code exec:java} passa o
 *       banco do desktop) ou {@value #BANCO_DESKTOP_PADRAO}, relativo à pasta atual. O arquivo
 *       precisa existir (o desktop o cria ao abrir), para o integrador não gravar num banco
 *       diferente do que o desktop usa. O caminho absoluto aparece no log;</li>
 *   <li>MongoDB da API (BD2): variável {@code MONGODB_URI}, a mesma da API; o padrão é
 *       {@value #MONGODB_PADRAO};</li>
 *   <li>Redis: {@code -Dredis.url}, variável {@code REDIS_URL} ou {@code redis://localhost:6379}
 *       (ver {@link RedisConfig}).</li>
 * </ul>
 */
public final class Main {

    private static final Logger LOG = LoggerFactory.getLogger(Main.class);

    /** Banco do desktop quando {@code spd.db} não é informado. */
    public static final String BANCO_DESKTOP_PADRAO = "desktop/spd-desktop.db";

    /** MongoDB quando {@code MONGODB_URI} não é informada (igual ao padrão da API). */
    public static final String MONGODB_PADRAO = "mongodb://localhost:27017/spd";

    private Main() {
    }

    /**
     * Inicia o integrador.
     *
     * @param args não usados
     * @throws InterruptedException se a thread principal for interrompida
     */
    public static void main(String[] args) throws InterruptedException {
        Path arquivo = Path.of(valor(System.getProperty("spd.db"), valor(System.getenv("SPD_DB"),
                System.getProperty("spd.db.padrao", BANCO_DESKTOP_PADRAO)))).toAbsolutePath().normalize();
        if (!Files.isRegularFile(arquivo)) {
            LOG.error("Banco do desktop não encontrado: {}. Abra o desktop uma vez para criá-lo ou informe "
                    + "-Dspd.db=caminho (ou a variável SPD_DB)", arquivo);
            System.exit(1);
            return;
        }
        BancoDeDados banco = BancoDeDados.emArquivo(arquivo);
        EsquemaDominio.inicializar(banco);
        LOG.info("BD1 (SQLite do desktop): {}", arquivo);

        ConnectionString uriMongo = new ConnectionString(valor(System.getenv("MONGODB_URI"), MONGODB_PADRAO));
        String nomeBanco = valor(uriMongo.getDatabase(), "spd");
        MongoClient mongo = MongoClients.create(MongoClientSettings.builder()
                .applyConnectionString(uriMongo)
                // com o MongoDB fora do ar, a operação falha em 5 s e vai para o reprocessamento
                .applyToClusterSettings(c -> c.serverSelectionTimeout(5, TimeUnit.SECONDS))
                .build());
        LOG.info("BD2 (MongoDB da API): {}, banco {}", uriMongo.getHosts(), nomeBanco);

        RedisClient redis = RedisClient.create(RedisConfig.uri());
        StatefulRedisConnection<String, String> conexao = redis.connect();

        Integrador integrador = montar(banco, FabricaMongo.criar(mongo, nomeBanco), conexao);
        RedisListenerServer servidor = new RedisListenerServer(integrador);

        CountDownLatch encerrar = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            servidor.close();
            integrador.close();
            conexao.close();
            redis.shutdown();
            mongo.close();
            banco.close();
            encerrar.countDown();
        }, "encerramento-integrador"));

        integrador.iniciar();
        servidor.start();
        encerrar.await();
    }

    /**
     * Monta o integrador com os dois destinos, os tombstones e o reprocessamento no Redis.
     *
     * @param banco   SQLite do desktop, com o esquema criado
     * @param mongo   template montado por {@link FabricaMongo}
     * @param conexao conexão comum com o Redis (não a de Pub/Sub)
     * @return o integrador, ainda sem a varredura iniciada
     */
    public static Integrador montar(BancoDeDados banco, MongoTemplate mongo,
                                    StatefulRedisConnection<String, String> conexao) {
        Transformadores transformadores = new Transformadores();
        AplicadorDeOperacoes aplicador = new AplicadorDeOperacoes(List.of(
                new DestinoSqlite(banco, transformadores),
                new DestinoMongo(mongo, transformadores)),
                new TombstonesRedis(conexao));
        return new Integrador(aplicador, new ReprocessamentoRedis(conexao), Clock.systemUTC());
    }

    private static String valor(String informado, String padrao) {
        return informado == null || informado.isBlank() ? padrao : informado;
    }
}
