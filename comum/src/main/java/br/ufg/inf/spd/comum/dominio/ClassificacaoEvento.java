package br.ufg.inf.spd.comum.dominio;

/**
 * Classificação de um fenômeno observado no céu.
 */
public enum ClassificacaoEvento {

    /** Rastro luminoso de um meteoroide entrando na atmosfera. */
    METEORO("Meteoro"),

    /** Meteoro muito brilhante, mais que o planeta Vênus. */
    BOLIDO("Bólido"),

    /** Reentrada de satélite, foguete ou outro objeto artificial. */
    REENTRADA("Reentrada"),

    /** Fenômeno ainda sem explicação. */
    NAO_IDENTIFICADO("Não identificado");

    private final String descricao;

    ClassificacaoEvento(String descricao) {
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
