package br.ufg.inf.spd.desktop.persistencia;

import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.jdbc.JdbcConnectionSource;
import com.j256.ormlite.misc.TransactionManager;
import com.j256.ormlite.support.ConnectionSource;
import com.j256.ormlite.support.DatabaseConnection;
import com.j256.ormlite.table.TableUtils;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Conexão com o SQLite e fábrica de {@link Repositorio}.
 *
 * <p>Decisões tomadas aqui para todas as entidades:</p>
 * <ul>
 *   <li>a URL sempre leva {@code foreign_keys=true}. O SQLite vem com a verificação de chaves
 *       estrangeiras <em>desligada</em> por padrão; sem isso, relações 1:N e N:M aceitariam
 *       ids que não existem;</li>
 *   <li>usa {@link JdbcConnectionSource}, com uma única conexão, que é o recomendado pelo
 *       ORMLite para SQLite (o SQLite só tem um escritor por vez);</li>
 *   <li>a tabela de cada entidade é criada na primeira vez que o repositório é pedido.</li>
 * </ul>
 *
 * <pre>{@code
 * try (BancoDeDados banco = BancoDeDados.emArquivo(Path.of("spd-desktop.db"))) {
 *     Repositorio<Estacao> estacoes = banco.repositorio(Estacao.class);
 *     estacoes.inserir(new Estacao("GO-01", "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY));
 * }
 * }</pre>
 */
public class BancoDeDados implements AutoCloseable {

    /** URL de um banco em memória, apagado ao fechar (útil em testes). */
    public static final String URL_MEMORIA = "jdbc:sqlite::memory:";

    private final String url;
    private final Clock relogio;
    private final ConnectionSource connectionSource;
    private final Map<Class<?>, Repositorio<?>> repositorios = new ConcurrentHashMap<>();

    /**
     * Abre o banco na URL JDBC informada.
     *
     * @param url URL JDBC do SQLite, por exemplo {@code jdbc:sqlite:spd-desktop.db}
     * @throws PersistenciaException se não for possível abrir o banco
     */
    public BancoDeDados(String url) {
        this(url, Clock.systemUTC());
    }

    /**
     * Abre o banco com um relógio específico (usado nos testes para controlar as datas).
     *
     * @param url     URL JDBC do SQLite
     * @param relogio relógio das datas de criação e alteração
     * @throws PersistenciaException se não for possível abrir o banco
     */
    public BancoDeDados(String url, Clock relogio) {
        this.url = comChavesEstrangeiras(Objects.requireNonNull(url, "url"));
        this.relogio = Objects.requireNonNull(relogio, "relogio");
        try {
            this.connectionSource = new JdbcConnectionSource(this.url);
        } catch (SQLException | IllegalArgumentException e) {
            // IllegalArgumentException: o ORMLite não reconhece o tipo de banco da URL
            throw new PersistenciaException("não foi possível abrir " + this.url + ": " + e.getMessage(), e);
        }
    }

    /**
     * Abre (ou cria) um banco em arquivo.
     *
     * @param arquivo caminho do arquivo {@code .db}
     * @return o banco aberto
     */
    public static BancoDeDados emArquivo(Path arquivo) {
        return new BancoDeDados("jdbc:sqlite:" + arquivo.toAbsolutePath());
    }

    /**
     * Abre um banco vazio em memória.
     *
     * @return o banco aberto
     */
    public static BancoDeDados emMemoria() {
        return new BancoDeDados(URL_MEMORIA);
    }

    /**
     * Acrescenta {@code foreign_keys=true} à URL, se ela ainda não tratar disso.
     *
     * @param url URL JDBC original
     * @return URL com o parâmetro
     */
    static String comChavesEstrangeiras(String url) {
        if (url.contains("foreign_keys")) {
            return url;
        }
        return url + (url.contains("?") ? "&" : "?") + "foreign_keys=true";
    }

    /**
     * Repositório da entidade, criando a tabela se ela ainda não existir. Chamadas
     * repetidas devolvem a mesma instância.
     *
     * @param classe classe da entidade (anotada com {@code @DatabaseTable})
     * @param <T>    tipo da entidade
     * @return o repositório
     */
    @SuppressWarnings("unchecked")
    public <T extends EntidadeBase> Repositorio<T> repositorio(Class<T> classe) {
        Objects.requireNonNull(classe, "classe");
        Repositorio<?> existente = repositorios.get(classe);
        if (existente != null) {
            return (Repositorio<T>) existente;
        }
        synchronized (repositorios) {
            return (Repositorio<T>) repositorios.computeIfAbsent(classe, c -> criarRepositorio(classe));
        }
    }

    private <T extends EntidadeBase> Repositorio<T> criarRepositorio(Class<T> classe) {
        try {
            TableUtils.createTableIfNotExists(connectionSource, classe);
            Dao<T, String> dao = DaoManager.createDao(connectionSource, classe);
            return new Repositorio<>(dao, classe, relogio);
        } catch (SQLException e) {
            throw new PersistenciaException("não foi possível preparar a tabela de "
                    + classe.getSimpleName(), e);
        }
    }

    /**
     * Executa um bloco em uma transação: tudo é gravado ou nada é. Útil para gravar uma
     * entidade e suas relações N:M juntas.
     *
     * <p>Se o bloco lançar uma exceção não verificada, a transação é desfeita e a mesma
     * exceção é relançada.</p>
     *
     * @param trabalho bloco a executar
     * @param <R>      tipo do resultado
     * @return o resultado do bloco
     * @throws PersistenciaException se o banco falhar ou o bloco lançar exceção verificada
     */
    public <R> R emTransacao(Callable<R> trabalho) {
        try {
            return TransactionManager.callInTransaction(connectionSource, trabalho);
        } catch (SQLException e) {
            if (e.getCause() instanceof RuntimeException original) {
                throw original;
            }
            throw new PersistenciaException("transação desfeita: " + e.getMessage(), e);
        }
    }

    /**
     * Informações do banco para a tela de diagnóstico.
     *
     * @return URL, versão do SQLite, estado das chaves estrangeiras e número de tabelas
     */
    public Diagnostico diagnostico() {
        try {
            DatabaseConnection conexao = connectionSource.getReadOnlyConnection(null);
            try {
                boolean chaves = conexao.queryForLong("PRAGMA foreign_keys") == 1L;
                long tabelas = conexao.queryForLong(
                        "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'");
                String versao = conexao.getUnderlyingConnection().getMetaData().getDatabaseProductVersion();
                return new Diagnostico(url, versao, chaves, tabelas);
            } finally {
                connectionSource.releaseConnection(conexao);
            }
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao ler o diagnóstico do banco", e);
        }
    }

    /**
     * URL JDBC efetivamente usada (já com {@code foreign_keys=true}).
     *
     * @return a URL
     */
    public String url() {
        return url;
    }

    /**
     * Fonte de conexões do ORMLite, para usos que o {@link Repositorio} não cobre.
     *
     * @return a fonte de conexões
     */
    public ConnectionSource connectionSource() {
        return connectionSource;
    }

    /** Fecha a conexão. Bancos em memória são apagados. */
    @Override
    public void close() {
        try {
            connectionSource.close();
        } catch (Exception e) {
            throw new PersistenciaException("falha ao fechar " + url, e);
        }
    }

    /**
     * Resumo do estado do banco.
     *
     * @param url                 URL JDBC
     * @param versaoSqlite        versão do SQLite embutido no driver
     * @param chavesEstrangeiras  se a verificação de chaves estrangeiras está ligada
     * @param tabelas             número de tabelas do usuário
     */
    public record Diagnostico(String url, String versaoSqlite, boolean chavesEstrangeiras, long tabelas) {
    }
}
