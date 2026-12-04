package br.ufg.inf.spd.desktop.persistencia;

import com.j256.ormlite.field.DatabaseField;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Superclasse de todas as entidades persistidas no SQLite.
 *
 * <p>Toda tabela ganha quatro colunas:</p>
 * <ul>
 *   <li>{@code id}: UUID em texto, chave primária. É o mesmo valor usado como {@code _id} no
 *       MongoDB, então a mesma entidade tem a mesma identidade nos dois bancos e o integrador
 *       não precisa de tabela de correspondência;</li>
 *   <li>{@code criado_em} e {@code atualizado_em}: preenchidos pelo {@link Repositorio};</li>
 *   <li>{@code versao}: controle de concorrência otimista do ORMLite. Cada {@code UPDATE}
 *       só é aplicado se a versão gravada ainda for a lida e a incrementa; se outra gravação
 *       ocorreu antes, o {@link Repositorio} lança {@link ConflitoDeVersaoException}.</li>
 * </ul>
 *
 * <p>Exemplo de entidade do domínio:</p>
 * <pre>{@code
 * @DatabaseTable(tableName = "pesquisador")
 * public class Pesquisador extends EntidadeBase {
 *     @DatabaseField(canBeNull = false)
 *     private String nome;
 *
 *     public Pesquisador() { }  // exigido pelo ORMLite
 * }
 * }</pre>
 *
 * <p>O ORMLite lê as anotações das superclasses, por isso as colunas daqui aparecem em todas
 * as tabelas sem repetição.</p>
 */
public abstract class EntidadeBase {

    /** Nome da coluna da chave primária, para uso em consultas com {@code QueryBuilder}. */
    public static final String COLUNA_ID = "id";

    /** Nome da coluna da data de criação. */
    public static final String COLUNA_CRIADO_EM = "criado_em";

    /** Nome da coluna da data da última alteração. */
    public static final String COLUNA_ATUALIZADO_EM = "atualizado_em";

    /** Nome da coluna da versão (controle otimista). */
    public static final String COLUNA_VERSAO = "versao";

    @DatabaseField(columnName = COLUNA_ID, id = true, width = 36)
    private String id;

    @DatabaseField(columnName = COLUNA_CRIADO_EM, canBeNull = false, persisterClass = InstantPersister.class)
    private Instant criadoEm;

    @DatabaseField(columnName = COLUNA_ATUALIZADO_EM, canBeNull = false, persisterClass = InstantPersister.class)
    private Instant atualizadoEm;

    @DatabaseField(columnName = COLUNA_VERSAO, version = true, canBeNull = false)
    private long versao;

    /** Construtor para subclasses; o ORMLite exige um construtor sem argumentos. */
    protected EntidadeBase() {
    }

    /**
     * Identificador (UUID) da entidade.
     *
     * @return o UUID, ou nulo se a entidade ainda não foi inserida
     */
    public String getId() {
        return id;
    }

    /**
     * Define o identificador. Normalmente o {@link Repositorio} gera um UUID ao inserir; este
     * método existe para que o integrador grave a entidade com o mesmo UUID que ela tem no
     * outro banco.
     *
     * @param id UUID da entidade
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * Instante em que a entidade foi inserida.
     *
     * @return o instante, ou nulo se ainda não foi inserida
     */
    public Instant getCriadoEm() {
        return criadoEm;
    }

    /**
     * Instante da última gravação.
     *
     * @return o instante, ou nulo se ainda não foi inserida
     */
    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    /**
     * Versão atual do registro: 0 depois da inserção e mais 1 a cada atualização, a mesma
     * regra do {@code @Version} do Spring Data MongoDB.
     *
     * @return a versão
     */
    public long getVersao() {
        return versao;
    }

    /**
     * Marca a criação: datas de criação e de alteração recebem o mesmo instante.
     *
     * @param agora instante da gravação
     */
    void marcarCriacao(Instant agora) {
        Instant truncado = truncar(agora);
        this.criadoEm = truncado;
        this.atualizadoEm = truncado;
    }

    /**
     * Marca uma alteração.
     *
     * @param agora instante da gravação
     */
    void marcarAtualizacao(Instant agora) {
        this.atualizadoEm = truncar(agora);
    }

    /**
     * Restaura a data de alteração quando uma atualização é recusada.
     *
     * @param anterior valor que havia antes da tentativa
     */
    void restaurarAtualizacao(Instant anterior) {
        this.atualizadoEm = anterior;
    }

    private static Instant truncar(Instant instante) {
        return Objects.requireNonNull(instante, "instante").truncatedTo(ChronoUnit.MILLIS);
    }

    /**
     * Duas entidades são iguais quando são da mesma classe e têm o mesmo {@code id}.
     * Entidades sem {@code id} só são iguais a si mesmas.
     */
    @Override
    public boolean equals(Object outro) {
        if (this == outro) {
            return true;
        }
        if (outro == null || getClass() != outro.getClass() || id == null) {
            return false;
        }
        return id.equals(((EntidadeBase) outro).id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[id=" + id + ", versao=" + versao + "]";
    }
}
