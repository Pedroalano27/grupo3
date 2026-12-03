package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.Normalizacao;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/**
 * Pesquisador que participa de investigações.
 *
 * <p>Tabela {@code pesquisador}. O e-mail é único ({@code UNIQUE}) e gravado em minúsculas,
 * a mesma regra do índice único do MongoDB. A relação N:M com {@link Investigacao} fica na
 * classe de associação {@link Participacao}.</p>
 */
@DatabaseTable(tableName = "pesquisador")
public class Pesquisador extends EntidadeBase {

    /** Coluna do e-mail, para consultas. */
    public static final String COLUNA_EMAIL = "email";

    /** Coluna da instituição, para consultas. */
    public static final String COLUNA_INSTITUICAO = "instituicao";

    @DatabaseField(canBeNull = false)
    private String nome;

    @DatabaseField(columnName = COLUNA_EMAIL, canBeNull = false, unique = true)
    private String email;

    @DatabaseField(columnName = COLUNA_INSTITUICAO, canBeNull = false)
    private String instituicao;

    @DatabaseField(canBeNull = false)
    private AreaDePesquisa area;

    /** Construtor exigido pelo ORMLite e usado pelas telas. */
    public Pesquisador() {
    }

    /**
     * Cria um pesquisador.
     *
     * @param nome        nome completo
     * @param email       e-mail (é normalizado em minúsculas)
     * @param instituicao instituição de vínculo
     * @param area        área de pesquisa
     */
    public Pesquisador(String nome, String email, String instituicao, AreaDePesquisa area) {
        this.nome = nome;
        this.email = Normalizacao.email(email);
        this.instituicao = instituicao;
        this.area = area;
    }

    /** @return nome completo */
    public String getNome() {
        return nome;
    }

    /** @param nome nome completo */
    public void setNome(String nome) {
        this.nome = nome;
    }

    /** @return e-mail, em minúsculas */
    public String getEmail() {
        return email;
    }

    /** @param email e-mail; é normalizado por {@link Normalizacao#email(String)} */
    public void setEmail(String email) {
        this.email = Normalizacao.email(email);
    }

    /** @return instituição de vínculo */
    public String getInstituicao() {
        return instituicao;
    }

    /** @param instituicao instituição de vínculo */
    public void setInstituicao(String instituicao) {
        this.instituicao = instituicao;
    }

    /** @return área de pesquisa */
    public AreaDePesquisa getArea() {
        return area;
    }

    /** @param area área de pesquisa */
    public void setArea(AreaDePesquisa area) {
        this.area = area;
    }
}
