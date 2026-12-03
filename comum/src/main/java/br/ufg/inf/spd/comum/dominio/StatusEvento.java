package br.ufg.inf.spd.comum.dominio;

/**
 * Situação de um evento na curadoria.
 */
public enum StatusEvento {

    /** Recebendo observações; ainda não confirmado. */
    ABERTO("Aberto"),

    /** Fenômeno real, confirmado por pesquisadores. */
    CONFIRMADO("Confirmado"),

    /** Alarme falso (avião, satélite visível, reflexo etc.). */
    DESCARTADO("Descartado");

    private final String descricao;

    StatusEvento(String descricao) {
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
