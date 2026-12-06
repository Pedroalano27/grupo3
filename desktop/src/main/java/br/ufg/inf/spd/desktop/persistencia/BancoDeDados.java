package br.ufg.inf.spd.desktop.persistencia;

import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.jdbc.JdbcConnectionSource;
import com.j256.ormlite.misc.TransactionManager;
import com.j256.ormlite.support.ConnectionSource;
import com.j256.ormlite.support.DatabaseConnection;
import com.j256.ormlite.table.TableUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
 *   <li>a tabela de cada entidade é criada na primeira vez que o repositório é pedido;</li>
 *   <li>ações registradas com {@link #aposConfirmar} só rodam depois do commit da transação
 *       externa, e são descartadas se ela for desfeita.</li>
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

    private static final Logger LOG = LoggerFactory.getLogger(BancoDeDados.class);

    private final String url;
    private final Clock relogio;
    private final ConnectionSource connectionSource;
    private final Map<Class<?>, Repositorio<?>> repositorios = new ConcurrentHashMap<>();
    /** Ações à espera do commit, por thread; existe só enquanto houver transação aberta. */
    private final ThreadLocal<Map<Object, Runnable>> pendentes = new ThreadLocal<>();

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
        this.url = comOpcoes(Objects.requireNonNull(url, "url"));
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
     * Acrescenta à URL as opções que ela ainda não define:
     * <ul>
     *   <li>{@code foreign_keys=true}: o SQLite só confere chaves estrangeiras se pedido;</li>
     *   <li>{@code busy_timeout=5000}: com o banco ocupado por outro processo (o integrador grava
     *       no mesmo arquivo), espera até 5 s antes de falhar com {@code SQLITE_BUSY};</li>
     *   <li>{@code transaction_mode=IMMEDIATE}: a transação reserva a escrita já no início, e não
     *       no primeiro comando de escrita, o que evita o impasse entre dois processos que
     *       começaram lendo;</li>
     *   <li>{@code journal_mode=WAL}, só em arquivo: leitores não bloqueiam o escritor e
     *       vice-versa. Cria os arquivos {@code -wal} e {@code -shm} ao lado do banco.</li>
     * </ul>
     *
     * @param url URL JDBC original
     * @return URL com as opções
     */
    static String comOpcoes(String url) {
        StringBuilder resultado = new StringBuilder(url);
        acrescentar(resultado, "foreign_keys", "true");
        acrescentar(resultado, "busy_timeout", "5000");
        acrescentar(resultado, "transaction_mode", "IMMEDIATE");
        if (!url.contains(":memory:")) {
            acrescentar(resultado, "journal_mode", "WAL");
        }
        return resultado.toString();
    }

    private static void acrescentar(StringBuilder url, String opcao, String valor) {
        if (url.indexOf(opcao + "=") >= 0) {
            return;
        }
        url.append(url.indexOf("?") >= 0 ? '&' : '?').append(opcao).append('=').append(valor);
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
     * <p>Transações podem ser aninhadas: a interna vira um ponto de salvamento, e só a externa
     * faz o commit. As ações de {@link #aposConfirmar} rodam depois do commit da externa; se a
     * interna for desfeita, as ações registradas dentro dela são descartadas.</p>
     *
     * @param trabalho bloco a executar
     * @param <R>      tipo do resultado
     * @return o resultado do bloco
     * @throws PersistenciaException se o banco falhar ou o bloco lançar exceção verificada
     */
    public <R> R emTransacao(Callable<R> trabalho) {
        Map<Object, Runnable> acoes = pendentes.get();
        boolean externa = acoes == null;
        Map<Object, Runnable> antes;
        if (externa) {
            acoes = new LinkedHashMap<>();
            pendentes.set(acoes);
            antes = Map.of();
        } else {
            antes = new LinkedHashMap<>(acoes);
        }
        R resultado;
        try {
            resultado = executarTransacao(trabalho);
        } catch (RuntimeException e) {
            if (externa) {
                pendentes.remove();
            } else {
                acoes.clear();
                acoes.putAll(antes);
            }
            throw e;
        }
        if (externa) {
            pendentes.remove();
            List<Runnable> confirmadas = new ArrayList<>(acoes.values());
            confirmadas.forEach(BancoDeDados::rodar);
        }
        return resultado;
    }

    private <R> R executarTransacao(Callable<R> trabalho) {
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
     * Agenda uma ação para depois do commit. Fora de transação, roda na hora (a gravação já
     * foi confirmada).
     *
     * <p>Dentro da mesma transação, uma ação com a mesma chave substitui a anterior e mantém a
     * posição dela: o registro inserido e alterado em seguida gera uma ação só. Exceções da
     * ação vão para o log e não chegam a quem gravou.</p>
     *
     * @param chave identifica o que a ação trata, por exemplo {@code "Investigacao:<uuid>"}
     * @param acao  ação a executar
     */
    public void aposConfirmar(String chave, Runnable acao) {
        agendar(Objects.requireNonNull(chave, "chave"), Objects.requireNonNull(acao, "acao"));
    }

    /**
     * Agenda uma ação para depois do commit, sem substituir nenhuma outra.
     *
     * @param acao ação a executar
     * @see #aposConfirmar(String, Runnable)
     */
    public void aposConfirmar(Runnable acao) {
        agendar(new Object(), Objects.requireNonNull(acao, "acao"));
    }

    private void agendar(Object chave, Runnable acao) {
        Map<Object, Runnable> acoes = pendentes.get();
        if (acoes == null) {
            rodar(acao);
        } else {
            acoes.put(chave, acao);
        }
    }

    private static void rodar(Runnable acao) {
        try {
            acao.run();
        } catch (RuntimeException e) {
            LOG.warn("Ação após o commit falhou: {}", e.getMessage(), e);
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
