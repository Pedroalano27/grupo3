package br.ufg.inf.spd.comum.dominio;

/**
 * Situação de uma investigação.
 */
public enum StatusInvestigacao {

    /** Investigação aberta, ainda sem laudo final. */
    EM_ANDAMENTO("Em andamento"),

    /** Investigação encerrada com laudo. */
    CONCLUIDA("Concluída");

    private final String descricao;

    StatusInvestigacao(String descricao) {
        this.descricao = descricao;
    }

    /**
     * Nome para exibir nas telas.
     *
     * @return descrição em português
     */
    public String descricao() {
        return descricao;
    }
}
