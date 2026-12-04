package br.ufg.inf.spd.api.persistencia;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import java.time.Instant;

/**
 * Superclasse de todos os documentos gravados no MongoDB.
 *
 * <p>Espelha a {@code EntidadeBase} da aplicação desktop, campo a campo:</p>
 * <ul>
 *   <li>{@code id} ({@code _id} no MongoDB): UUID em texto, o mesmo da linha no SQLite.
 *       É gerado por {@link GeradorDeId} quando não vem preenchido;</li>
 *   <li>{@code versao}: {@code @Version} do Spring Data, controle de concorrência otimista.
 *       Começa em 0 e cada gravação só é aceita se a versão enviada for a atual;</li>
 *   <li>{@code criadoEm} e {@code atualizadoEm}: preenchidos pela auditoria do Spring Data e
 *       somente leitura no JSON da API.</li>
 * </ul>
 *
 * <p>Exemplo de documento do domínio:</p>
 * <pre>{@code
 * @Document("pesquisadores")
 * public class Pesquisador extends DocumentoBase {
 *     @NotBlank
 *     private String nome;
 * }
 * }</pre>
 */
public abstract class DocumentoBase {

    @Id
    private String id;

    @Version
    private Long versao;

    @CreatedDate
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant criadoEm;

    @LastModifiedDate
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant atualizadoEm;

    /** Construtor para subclasses. */
    protected DocumentoBase() {
    }

    /**
     * Identificador (UUID) do documento.
     *
     * @return o UUID, ou nulo antes da primeira gravação
     */
    public String getId() {
        return id;
    }

    /**
     * Define o identificador. Usado pelo integrador para gravar com o mesmo UUID do SQLite.
     *
     * @param id UUID do documento
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * Versão do documento para controle otimista.
     *
     * @return a versão, ou nulo antes da primeira gravação
     */
    public Long getVersao() {
        return versao;
    }

    /**
     * Define a versão esperada na próxima gravação.
     *
     * @param versao versão lida anteriormente
     */
    public void setVersao(Long versao) {
        this.versao = versao;
    }

    /**
     * Instante da criação, preenchido pela auditoria.
     *
     * @return o instante, ou nulo antes da primeira gravação
     */
    public Instant getCriadoEm() {
        return criadoEm;
    }

    /**
     * Define o instante de criação (usado ao atualizar, para preservar o valor original).
     *
     * @param criadoEm instante de criação
     */
    public void setCriadoEm(Instant criadoEm) {
        this.criadoEm = criadoEm;
    }

    /**
     * Instante da última gravação, preenchido pela auditoria.
     *
     * @return o instante, ou nulo antes da primeira gravação
     */
    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    /**
     * Define o instante da última gravação.
     *
     * @param atualizadoEm instante da última gravação
     */
    public void setAtualizadoEm(Instant atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }

    /**
     * Dois documentos são iguais quando são da mesma classe e têm o mesmo {@code id}.
     * Documentos sem {@code id} só são iguais a si mesmos.
     */
    @Override
    public boolean equals(Object outro) {
        if (this == outro) {
            return true;
        }
        if (outro == null || getClass() != outro.getClass() || id == null) {
            return false;
        }
        return id.equals(((DocumentoBase) outro).id);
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
