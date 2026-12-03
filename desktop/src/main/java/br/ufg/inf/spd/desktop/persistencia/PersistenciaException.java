package br.ufg.inf.spd.desktop.persistencia;

/**
 * Falha de acesso ao banco. Envolve a {@link java.sql.SQLException} do ORMLite em uma exceção
 * não verificada, para que controllers e telas não precisem declarar {@code throws SQLException}.
 */
public class PersistenciaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção com uma mensagem.
     *
     * @param mensagem descrição do problema
     */
    public PersistenciaException(String mensagem) {
        super(mensagem);
    }

    /**
     * Cria a exceção com uma mensagem e a causa original.
     *
     * @param mensagem descrição do problema
     * @param causa    exceção original (normalmente {@link java.sql.SQLException})
     */
    public PersistenciaException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
