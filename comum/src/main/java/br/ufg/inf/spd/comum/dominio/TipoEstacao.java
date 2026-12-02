package br.ufg.inf.spd.comum.dominio;

/**
 * Tipo de equipamento de uma estação automática.
 */
public enum TipoEstacao {

    /** Câmera com lente olho de peixe, que cobre o céu inteiro. */
    CAMERA_ALL_SKY("Câmera all-sky"),

    /** Câmera apontada para uma região do céu, com mais resolução. */
    CAMERA_CAMPO_ESTREITO("Câmera de campo estreito");

    private final String descricao;

    TipoEstacao(String descricao) {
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
