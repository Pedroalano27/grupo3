package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.mongodb.core.index.Indexed;

/**
 * Item da lista {@code participantes} embutida na {@link Investigacao}: o lado documental da
 * relação N:M entre {@link Pesquisador} e investigação.
 *
 * <p>No SQLite, cada participante é uma linha da tabela {@code participacao}. O {@code id}
 * aqui é o UUID dessa linha, gerado pelo
 * {@link br.ufg.inf.spd.api.persistencia.GeradorDeId} quando falta, para a sincronização
 * atualizar a mesma linha. O índice em {@code pesquisadorId}
 * ({@code participantes.pesquisadorId} na coleção) atende à consulta "investigações de um
 * pesquisador" e à verificação antes de remover um pesquisador.</p>
 */
public class Participante {

    private String id;

    @NotBlank
    @Indexed
    private String pesquisadorId;

    @NotNull
    private PapelNaInvestigacao papel;

    /** Construtor usado pelo Jackson e pelo Spring Data. */
    public Participante() {
    }

    /**
     * Cria um participante.
     *
     * @param pesquisadorId UUID do pesquisador
     * @param papel         papel na investigação
     */
    public Participante(String pesquisadorId, PapelNaInvestigacao papel) {
        this.pesquisadorId = pesquisadorId;
        this.papel = papel;
    }

    /** @return UUID da participação (o mesmo da linha no SQLite) */
    public String getId() {
        return id;
    }

    /** @param id UUID da participação */
    public void setId(String id) {
        this.id = id;
    }

    /** @return UUID do pesquisador */
    public String getPesquisadorId() {
        return pesquisadorId;
    }

    /** @param pesquisadorId UUID do pesquisador */
    public void setPesquisadorId(String pesquisadorId) {
        this.pesquisadorId = pesquisadorId;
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
