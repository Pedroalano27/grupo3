package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.Normalizacao;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Pesquisador que participa de investigações (coleção {@code pesquisadores}).
 *
 * <p>O e-mail tem índice único e é gravado em minúsculas, a mesma regra do SQLite. A relação
 * N:M com {@link Investigacao} fica do lado da investigação, na lista embutida
 * {@code participantes}: é lá que ela é lida e alterada.</p>
 */
@Document("pesquisadores")
public class Pesquisador extends DocumentoBase {

    @NotBlank
    @Size(max = 150)
    private String nome;

    @NotBlank
    @Email
    @Indexed(unique = true)
    private String email;

    @NotBlank
    @Size(max = 150)
    @Indexed
    private String instituicao;

    @NotNull
    private AreaDePesquisa area;

    /** Construtor usado pelo Jackson e pelo Spring Data. */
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
