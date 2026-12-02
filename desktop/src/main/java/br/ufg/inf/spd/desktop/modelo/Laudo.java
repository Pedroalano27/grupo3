package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.InstantPersister;
import com.j256.ormlite.field.DataType;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

import java.time.Instant;

/**
 * Conclusão de uma {@link Investigacao}: relação 1:1.
 *
 * <p>Tabela {@code laudo}. O 1:1 é garantido pelo banco: {@code investigacao_id} é
 * {@code NOT NULL UNIQUE}, então uma investigação não pode ter dois laudos. Com
 * {@code ON DELETE CASCADE}, o laudo some junto com a investigação. A confiança tem
 * {@code CHECK} de 0 a 1.</p>
 *
 * <p>No MongoDB, o laudo fica embutido no documento da investigação ({@code laudo}), com o
 * mesmo UUID desta linha: é sempre lido junto com ela e não existe sozinho.</p>
 */
@DatabaseTable(tableName = "laudo")
public class Laudo extends EntidadeBase {

    /** Coluna da chave estrangeira da investigação. */
    public static final String COLUNA_INVESTIGACAO = "investigacao_id";

    @DatabaseField(foreign = true, columnName = COLUNA_INVESTIGACAO,
            columnDefinition = "VARCHAR(36) NOT NULL UNIQUE REFERENCES investigacao(id) ON DELETE CASCADE")
    private Investigacao investigacao;

    @DatabaseField(canBeNull = false, dataType = DataType.LONG_STRING)
    private String conclusao;

    @DatabaseField(columnName = "classificacao_final", canBeNull = false)
    private ClassificacaoEvento classificacaoFinal;

    @DatabaseField(columnDefinition = "REAL NOT NULL CHECK (confianca BETWEEN 0 AND 1)")
    private double confianca;

    @DatabaseField(columnName = "emitido_em", canBeNull = false, persisterClass = InstantPersister.class)
    private Instant emitidoEm;

    /** Construtor exigido pelo ORMLite e usado pelas telas. */
    public Laudo() {
    }

    /**
     * Cria um laudo.
     *
     * @param investigacao       investigação concluída
     * @param conclusao          texto da conclusão
     * @param classificacaoFinal classificação final do evento
     * @param confianca          confiança de 0 a 1
     * @param emitidoEm          instante de emissão
     */
    public Laudo(Investigacao investigacao, String conclusao, ClassificacaoEvento classificacaoFinal,
                 double confianca, Instant emitidoEm) {
        this.investigacao = investigacao;
        this.conclusao = conclusao;
        this.classificacaoFinal = classificacaoFinal;
        this.confianca = confianca;
        this.emitidoEm = emitidoEm;
    }

    /** @return investigação (só o id vem preenchido) */
    public Investigacao getInvestigacao() {
        return investigacao;
    }

    /** @param investigacao investigação concluída */
    public void setInvestigacao(Investigacao investigacao) {
        this.investigacao = investigacao;
    }

    /** @return texto da conclusão */
    public String getConclusao() {
        return conclusao;
    }

    /** @param conclusao texto da conclusão */
    public void setConclusao(String conclusao) {
        this.conclusao = conclusao;
    }

    /** @return classificação final do evento */
    public ClassificacaoEvento getClassificacaoFinal() {
        return classificacaoFinal;
    }

    /** @param classificacaoFinal classificação final do evento */
    public void setClassificacaoFinal(ClassificacaoEvento classificacaoFinal) {
        this.classificacaoFinal = classificacaoFinal;
    }

    /** @return confiança de 0 a 1 */
    public double getConfianca() {
        return confianca;
    }

    /** @param confianca confiança de 0 a 1 */
    public void setConfianca(double confianca) {
        this.confianca = confianca;
    }

    /** @return instante de emissão */
    public Instant getEmitidoEm() {
        return emitidoEm;
    }

    /** @param emitidoEm instante de emissão */
    public void setEmitidoEm(Instant emitidoEm) {
        this.emitidoEm = emitidoEm;
    }
}
