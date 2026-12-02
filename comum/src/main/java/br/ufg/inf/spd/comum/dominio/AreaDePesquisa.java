package br.ufg.inf.spd.comum.dominio;

/**
 * Área de atuação de um pesquisador.
 */
public enum AreaDePesquisa {

    /** Meteoros, bólidos e chuvas de meteoros. */
    METEOROS("Meteoros e bólidos"),

    /** Reentradas de satélites, estágios de foguete e outros detritos. */
    DETRITOS_ESPACIAIS("Detritos espaciais"),

    /** Fenômenos da alta atmosfera. */
    ATMOSFERA("Física da atmosfera"),

    /** Câmeras, sensores e calibração das estações. */
    INSTRUMENTACAO("Instrumentação");

    private final String descricao;

    AreaDePesquisa(String descricao) {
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
