package br.ufg.inf.spd.comum.dominio;

/**
 * Discriminador dos tipos de observação.
 */
public enum TipoObservacao {

    /** Relato de uma pessoa que viu o fenômeno. */
    VISUAL("Visual"),

    /** Registro em vídeo de uma estação automática. */
    CAMERA("Câmera");

    private final String descricao;

    TipoObservacao(String descricao) {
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
