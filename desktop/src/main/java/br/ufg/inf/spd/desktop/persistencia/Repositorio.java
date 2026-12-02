package br.ufg.inf.spd.desktop.persistencia;

import br.ufg.inf.spd.comum.mensagem.OperationType;
import com.j256.ormlite.dao.Dao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Repositório genérico de CRUD sobre um {@link Dao} do ORMLite.
 *
 * <p>Acrescenta ao DAO:</p>
 * <ul>
 *   <li>geração do UUID e preenchimento de {@code criado_em}/{@code atualizado_em};</li>
 *   <li>tradução de "nenhuma linha atualizada" em {@link EntidadeNaoEncontradaException} ou
 *       {@link ConflitoDeVersaoException};</li>
 *   <li>avisos para {@link OuvintePersistencia} depois de cada gravação;</li>
 *   <li>exceções não verificadas ({@link PersistenciaException}) no lugar de
 *       {@link SQLException}.</li>
 * </ul>
 *
 * <p>Consultas específicas de cada entidade usam {@link #dao()} com o {@code QueryBuilder}
 * do ORMLite. Instâncias são obtidas por {@link BancoDeDados#repositorio(Class)}.</p>
 *
 * @param <T> tipo da entidade
 */
public class Repositorio<T extends EntidadeBase> {

    private static final Logger LOG = LoggerFactory.getLogger(Repositorio.class);

    private final Dao<T, String> dao;
    private final Class<T> classe;
    private final Clock relogio;
    private final List<OuvintePersistencia<? super T>> ouvintes = new CopyOnWriteArrayList<>();

    /**
     * Cria o repositório. Use {@link BancoDeDados#repositorio(Class)}.
     *
     * @param dao     DAO do ORMLite para a entidade
     * @param classe  classe da entidade
     * @param relogio relógio usado nas datas de criação e alteração
     */
    Repositorio(Dao<T, String> dao, Class<T> classe, Clock relogio) {
        this.dao = Objects.requireNonNull(dao, "dao");
        this.classe = Objects.requireNonNull(classe, "classe");
        this.relogio = Objects.requireNonNull(relogio, "relogio");
    }

    /**
     * Insere uma entidade nova. Gera o UUID se ele não estiver preenchido.
     *
     * @param entidade entidade a inserir
     * @return a mesma entidade, com id, datas e versão preenchidos
     * @throws PersistenciaException se o banco recusar (id repetido, campo obrigatório nulo,
     *                               chave estrangeira inválida etc.)
     */
    public T inserir(T entidade) {
        Objects.requireNonNull(entidade, "entidade");
        if (entidade.getId() == null) {
            entidade.setId(UUID.randomUUID().toString());
        }
        entidade.marcarCriacao(relogio.instant());
        executar("inserir", () -> dao.create(entidade));
        notificar(OperationType.CREATE, entidade);
        return entidade;
    }

    /**
     * Grava as alterações de uma entidade existente.
     *
     * @param entidade entidade lida do banco e alterada
     * @return a mesma entidade, com {@code atualizadoEm} e {@code versao} novos
     * @throws EntidadeNaoEncontradaException se não houver registro com esse id
     * @throws ConflitoDeVersaoException      se o registro foi alterado depois de lido
     * @throws PersistenciaException          se o banco recusar a gravação
     */
    public T atualizar(T entidade) {
        Objects.requireNonNull(entidade, "entidade");
        String id = exigirId(entidade);
        Instant anterior = entidade.getAtualizadoEm();
        entidade.marcarAtualizacao(relogio.instant());
        int linhas = executar("atualizar", () -> dao.update(entidade));
        if (linhas == 0) {
            entidade.restaurarAtualizacao(anterior);
            if (!existe(id)) {
                throw new EntidadeNaoEncontradaException(classe, id);
            }
            throw new ConflitoDeVersaoException(classe, id, entidade.getVersao());
        }
        notificar(OperationType.UPDATE, entidade);
        return entidade;
    }

    /**
     * Busca uma entidade pelo id.
     *
     * @param id UUID da entidade
     * @return a entidade, ou vazio se não existir
     */
    public Optional<T> buscarPorId(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(executar("buscar", () -> dao.queryForId(id)));
    }

    /**
     * Busca uma entidade que precisa existir.
     *
     * @param id UUID da entidade
     * @return a entidade
     * @throws EntidadeNaoEncontradaException se não existir
     */
    public T obter(String id) {
        return buscarPorId(id).orElseThrow(() -> new EntidadeNaoEncontradaException(classe, id));
    }

    /**
     * Lista todas as entidades da tabela.
     *
     * @return lista, possivelmente vazia
     */
    public List<T> listarTodos() {
        return executar("listar", dao::queryForAll);
    }

    /**
     * Informa se existe entidade com o id.
     *
     * @param id UUID da entidade
     * @return {@code true} se existir
     */
    public boolean existe(String id) {
        return id != null && executar("verificar", () -> dao.idExists(id));
    }

    /**
     * Conta as linhas da tabela.
     *
     * @return número de entidades
     */
    public long contar() {
        return executar("contar", dao::countOf);
    }

    /**
     * Remove a entidade com o id informado.
     *
     * @param id UUID da entidade
     * @return {@code true} se havia uma entidade e ela foi removida
     * @throws PersistenciaException se o banco recusar (por exemplo, outra tabela ainda
     *                               referencia esta entidade)
     */
    public boolean remover(String id) {
        Optional<T> existente = buscarPorId(id);
        if (existente.isEmpty()) {
            return false;
        }
        executar("remover", () -> dao.deleteById(id));
        notificar(OperationType.DELETE, existente.get());
        return true;
    }

    /**
     * Registra um ouvinte das gravações deste repositório.
     *
     * @param ouvinte ouvinte a registrar
     */
    public void adicionarOuvinte(OuvintePersistencia<? super T> ouvinte) {
        ouvintes.add(Objects.requireNonNull(ouvinte, "ouvinte"));
    }

    /**
     * Remove um ouvinte registrado.
     *
     * @param ouvinte ouvinte a remover
     */
    public void removerOuvinte(OuvintePersistencia<? super T> ouvinte) {
        ouvintes.remove(ouvinte);
    }

    /**
     * DAO do ORMLite, para consultas específicas da entidade.
     *
     * <pre>{@code
     * List<Imovel> baratos = repositorio.dao().queryBuilder()
     *         .where().le("preco", 300_000).query();
     * }</pre>
     *
     * @return o DAO
     */
    public Dao<T, String> dao() {
        return dao;
    }

    /**
     * Classe da entidade administrada.
     *
     * @return a classe
     */
    public Class<T> classe() {
        return classe;
    }

    private String exigirId(T entidade) {
        if (entidade.getId() == null) {
            throw new IllegalArgumentException(classe.getSimpleName() + " sem id: use inserir()");
        }
        return entidade.getId();
    }

    private void notificar(OperationType operacao, T entidade) {
        for (OuvintePersistencia<? super T> ouvinte : ouvintes) {
            try {
                ouvinte.aoGravar(operacao, entidade);
            } catch (RuntimeException e) {
                LOG.warn("Ouvinte falhou em {} de {}: {}", operacao, entidade, e.getMessage(), e);
            }
        }
    }

    private <R> R executar(String acao, OperacaoSql<R> operacao) {
        try {
            return operacao.executar();
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao " + acao + " " + classe.getSimpleName()
                    + ": " + mensagemDoBanco(e), e);
        }
    }

    private static String mensagemDoBanco(SQLException e) {
        Throwable atual = e;
        while (atual.getCause() != null && atual.getCause() != atual) {
            atual = atual.getCause();
        }
        return atual.getMessage();
    }

    /** Operação do ORMLite que pode lançar {@link SQLException}. */
    @FunctionalInterface
    private interface OperacaoSql<R> {
        R executar() throws SQLException;
    }
}
