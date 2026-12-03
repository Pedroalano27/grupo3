package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/**
 * Classe de associação da relação N:M entre {@link Pesquisador} e {@link Investigacao}, com o
 * papel do pesquisador como atributo da relação.
 *
 * <p>Tabela {@code participacao}, com duas chaves estrangeiras:</p>
 * <ul>
 *   <li>{@code investigacao_id ... ON DELETE CASCADE}: a participação faz parte do agregado
 *       da investigação e some com ela;</li>
 *   <li>{@code pesquisador_id ... ON DELETE RESTRICT}: um pesquisador que participa de alguma
 *       investigação não pode ser removido.</li>
 * </ul>
 * <p>O {@link EsquemaDominio} cria dois índices únicos que o ORMLite não expressa por
 * anotação: o par (investigação, pesquisador) e um índice parcial que permite só um
 * {@code LIDER} por investigação. No MongoDB, a participação é um item da lista
 * {@code participantes} embutida na investigação, com o mesmo UUID desta linha.</p>
 */
@DatabaseTable(tableName = "participacao")
public class Participacao extends EntidadeBase {

    /** Coluna da chave estrangeira da investigação. */
    public static final String COLUNA_INVESTIGACAO = "investigacao_id";

    /** Coluna da chave estrangeira do pesquisador. */
    public static final String COLUNA_PESQUISADOR = "pesquisador_id";

    /** Coluna do papel. */
    public static final String COLUNA_PAPEL = "papel";

    @DatabaseField(foreign = true, columnName = COLUNA_INVESTIGACAO,
            columnDefinition = "VARCHAR(36) NOT NULL REFERENCES investigacao(id) ON DELETE CASCADE")
    private Investigacao investigacao;

    @DatabaseField(foreign = true, columnName = COLUNA_PESQUISADOR,
            columnDefinition = "VARCHAR(36) NOT NULL REFERENCES pesquisador(id) ON DELETE RESTRICT")
    private Pesquisador pesquisador;

    @DatabaseField(columnName = COLUNA_PAPEL, canBeNull = false)
    private PapelNaInvestigacao papel;

    /** Construtor exigido pelo ORMLite. */
    public Participacao() {
    }

    /**
     * Cria uma participação.
     *
     * @param investigacao investigação
     * @param pesquisador  pesquisador
     * @param papel        papel do pesquisador nesta investigação
     */
    public Participacao(Investigacao investigacao, Pesquisador pesquisador, PapelNaInvestigacao papel) {
        this.investigacao = investigacao;
        this.pesquisador = pesquisador;
        this.papel = papel;
    }

    /** @return investigação (só o id vem preenchido) */
    public Investigacao getInvestigacao() {
        return investigacao;
    }

    /** @param investigacao investigação */
    public void setInvestigacao(Investigacao investigacao) {
        this.investigacao = investigacao;
    }

    /** @return pesquisador (só o id vem preenchido) */
    public Pesquisador getPesquisador() {
        return pesquisador;
    }

    /** @param pesquisador pesquisador */
    public void setPesquisador(Pesquisador pesquisador) {
        this.pesquisador = pesquisador;
    }

    /** @return papel na investigação */
    public PapelNaInvestigacao getPapel() {
        return papel;
    }

    /** @param papel papel na investigação */
    public void setPapel(PapelNaInvestigacao papel) {
        this.papel = papel;
    }
}
