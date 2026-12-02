package br.ufg.inf.spd.comum.dominio;

/**
 * Papel de um pesquisador numa investigação (atributo da relação N:M).
 */
public enum PapelNaInvestigacao {

    /** Responsável pela investigação; exatamente um por investigação. */
    LIDER("Líder"),

    /** Pesquisador que analisa as observações. */
    ANALISTA("Analista");

    private final String descricao;

    PapelNaInvestigacao(String descricao) {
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
