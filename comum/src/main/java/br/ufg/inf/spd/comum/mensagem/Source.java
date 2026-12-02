package br.ufg.inf.spd.comum.mensagem;

/**
 * Banco de dados onde uma operação aconteceu.
 *
 * <p>O integrador usa este campo para saber para onde a operação deve ser aplicada
 * (sempre o banco oposto) e para descartar o "eco": quando ele grava no destino, o destino
 * pode publicar a mesma alteração de volta, e a mensagem precisa ser reconhecida como
 * repetida em vez de gerar um laço infinito.</p>
 */
public enum Source {

    /** SQLite, acessado pela aplicação desktop via ORMLite. */
    BD1("SQLite (aplicação desktop)"),

    /** MongoDB, acessado pela API via Spring Data MongoDB. */
    BD2("MongoDB (API)");

    private final String descricao;

    Source(String descricao) {
        this.descricao = descricao;
    }

    /**
     * Descrição legível do banco, para logs e telas.
     *
     * @return descrição do banco
     */
    public String descricao() {
        return descricao;
    }

    /**
     * Banco para onde uma operação originada aqui deve ser replicada.
     *
     * @return {@link #BD2} para {@link #BD1} e vice-versa
     */
    public Source oposta() {
        return this == BD1 ? BD2 : BD1;
    }
}
