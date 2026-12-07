package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.redis.RedisConfig;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.integrador.destino.DestinoMongo;
import br.ufg.inf.spd.integrador.destino.DestinoSqlite;
import br.ufg.inf.spd.integrador.destino.FabricaMongo;
import br.ufg.inf.spd.integrador.destino.LeitorMongo;
import br.ufg.inf.spd.integrador.destino.LeitorSqlite;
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
import java.time.Duration;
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
 *       (ver {@link RedisConfig});</li>
 *   <li>reconciliação ({@link Reconciliador}): roda na partida, depois de assinar o canal, e a
 *       cada {@code -Dspd.reconciliacao.minutos} ou variável {@code SPD_RECONCILIACAO_MINUTOS}
 *       minutos; o padrão é {@value #RECONCILIACAO_MINUTOS_PADRAO}, e 0 roda só na partida.</li>
 * </ul>
 */
public final class Main {

    private static final Logger LOG = LoggerFactory.getLogger(Main.class);

    /** Banco do desktop quando {@code spd.db} não é informado. */
    public static final String BANCO_DESKTOP_PADRAO = "desktop/spd-desktop.db";

    /** MongoDB quando {@code MONGODB_URI} não é informada (igual ao padrão da API). */
    public static final String MONGODB_PADRAO = "mongodb://localhost:27017/spd";

    /** Intervalo da reconciliação, em minutos, quando nada é informado. */
    public static final long RECONCILIACAO_MINUTOS_PADRAO = 5;

    /** Espera máxima de um comando no Redis (tombstones e fila), a mesma do MongoDB. */
    static final Duration TIMEOUT_REDIS = Duration.ofSeconds(5);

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
        // com o Redis fora do ar, o comando falha em 5 s (e não nos 60 s do Lettuce) e a operação
        // vai para o reprocessamento; a reconciliação para e fica para a próxima rodada
        conexao.setTimeout(TIMEOUT_REDIS);

        MongoTemplate template = FabricaMongo.criar(mongo, nomeBanco);
        Integrador integrador = montar(banco, template, conexao);
        Reconciliador reconciliador = reconciliador(banco, template, conexao);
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
        // só depois de assinar o canal: o que for gravado daqui em diante chega pelas mensagens
        Duration intervalo = intervaloDaReconciliacao();
        integrador.agendar("Reconciliação", reconciliador::reconciliar, intervalo);
        LOG.info("Reconciliação dos dois bancos: na partida{}",
                intervalo.isZero() ? " (só nela)" : " e a cada " + intervalo.toMinutes() + " min");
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

    /**
     * Monta o reconciliador, com destinos e tombstones próprios sobre as mesmas conexões. Roda
     * na thread do integrador, então não grava ao mesmo tempo que as mensagens.
     *
     * @param banco   SQLite do desktop, com o esquema criado
     * @param mongo   template montado por {@link FabricaMongo}
     * @param conexao conexão comum com o Redis (não a de Pub/Sub)
     * @return o reconciliador
     */
    public static Reconciliador reconciliador(BancoDeDados banco, MongoTemplate mongo,
                                              StatefulRedisConnection<String, String> conexao) {
        Transformadores transformadores = new Transformadores();
        TombstonesRedis tombstones = new TombstonesRedis(conexao);
        AplicadorDeOperacoes aplicador = new AplicadorDeOperacoes(List.of(
                new DestinoSqlite(banco, transformadores),
                new DestinoMongo(mongo, transformadores)),
                tombstones);
        return new Reconciliador(List.of(new LeitorSqlite(banco), new LeitorMongo(mongo)), aplicador, tombstones);
    }

    /**
     * Intervalo da reconciliação configurado para este processo.
     *
     * @return o intervalo; zero quando ela roda só na partida
     */
    static Duration intervaloDaReconciliacao() {
        return intervaloDaReconciliacao(valor(System.getProperty("spd.reconciliacao.minutos"),
                System.getenv("SPD_RECONCILIACAO_MINUTOS")));
    }

    /**
     * Lê o intervalo da reconciliação em minutos.
     *
     * @param minutos valor informado, ou {@code null}
     * @return o intervalo; o padrão se o valor faltar ou não for um inteiro maior ou igual a 0
     */
    static Duration intervaloDaReconciliacao(String minutos) {
        if (minutos == null || minutos.isBlank()) {
            return Duration.ofMinutes(RECONCILIACAO_MINUTOS_PADRAO);
        }
        try {
            long valor = Long.parseLong(minutos.trim());
            if (valor >= 0) {
                return Duration.ofMinutes(valor);
            }
        } catch (NumberFormatException e) {
            // cai no aviso abaixo
        }
        LOG.warn("Intervalo da reconciliação inválido: '{}'. Usando {} min", minutos, RECONCILIACAO_MINUTOS_PADRAO);
        return Duration.ofMinutes(RECONCILIACAO_MINUTOS_PADRAO);
    }

    private static String valor(String informado, String padrao) {
        return informado == null || informado.isBlank() ? padrao : informado;
    }
}
