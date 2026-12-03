package br.ufg.inf.spd.comum.mensagem;

/**
 * Indica que um texto recebido do Redis não é uma {@link CrudOperation} válida: JSON mal
 * formado, campo obrigatório ausente ou valor desconhecido (por exemplo, uma operação que
 * não existe em {@link OperationType}).
 */
public class InvalidMessageException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção com uma mensagem.
     *
     * @param mensagem descrição do problema
     */
    public InvalidMessageException(String mensagem) {
        super(mensagem);
    }

    /**
     * Cria a exceção com uma mensagem e a causa original.
     *
     * @param mensagem descrição do problema
     * @param causa    exceção que revelou o problema
     */
    public InvalidMessageException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
