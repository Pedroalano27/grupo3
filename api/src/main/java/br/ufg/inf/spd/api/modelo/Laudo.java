package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Conclusão de uma {@link Investigacao}, embutida no documento dela (campo {@code laudo}):
 * o lado documental da relação 1:1.
 *
 * <p>Embutir faz sentido porque o laudo só existe com a investigação e é sempre lido junto
 * com ela. A gravação passa pela investigação (buscar, alterar o laudo, {@code save}), para
 * que a versão do documento suba e um {@code PUT} concorrente da investigação dê conflito em
 * vez de apagar o laudo. O {@code id} é o UUID da linha {@code laudo} no SQLite.</p>
 */
public class Laudo {

    private String id;

    @NotBlank
    @Size(max = 5000)
    private String conclusao;

    @NotNull
    private ClassificacaoEvento classificacaoFinal;

    @NotNull
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private Double confianca;

    private Instant emitidoEm;

    /** Construtor usado pelo Jackson e pelo Spring Data. */
    public Laudo() {
    }

    /**
     * Cria um laudo.
     *
     * @param conclusao          texto da conclusão
     * @param classificacaoFinal classificação final do evento
     * @param confianca          confiança de 0 a 1
     * @param emitidoEm          instante de emissão
     */
    public Laudo(String conclusao, ClassificacaoEvento classificacaoFinal, double confianca, Instant emitidoEm) {
        this.conclusao = conclusao;
        this.classificacaoFinal = classificacaoFinal;
        this.confianca = confianca;
        this.emitidoEm = emitidoEm;
    }

    /** @return UUID do laudo (o mesmo da linha no SQLite) */
    public String getId() {
        return id;
    }

    /** @param id UUID do laudo */
    public void setId(String id) {
        this.id = id;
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
    public Double getConfianca() {
        return confianca;
    }

    /** @param confianca confiança de 0 a 1 */
    public void setConfianca(Double confianca) {
        this.confianca = confianca;
    }

    /** @return instante de emissão, ou nulo se ainda não emitido */
    public Instant getEmitidoEm() {
        return emitidoEm;
    }

    /** @param emitidoEm instante de emissão */
    public void setEmitidoEm(Instant emitidoEm) {
        this.emitidoEm = emitidoEm;
    }
}
