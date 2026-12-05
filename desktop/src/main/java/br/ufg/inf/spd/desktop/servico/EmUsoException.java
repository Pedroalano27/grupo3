package br.ufg.inf.spd.desktop.servico;

/**
 * Exclusão recusada porque outros registros apontam para este. É verificada antes do
 * {@code DELETE}, para a mensagem dizer quem usa o registro; a restrição
 * {@code ON DELETE RESTRICT} do SQLite continua como garantia.
 */
public class EmUsoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param mensagem explicação para o usuário
     */
    public EmUsoException(String mensagem) {
        super(mensagem);
    }
}
