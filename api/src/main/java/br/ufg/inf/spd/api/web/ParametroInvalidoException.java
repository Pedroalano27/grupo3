package br.ufg.inf.spd.api.web;

/**
 * Indica um parâmetro de consulta (da URL) não aceito pelo recurso ou com valor inválido. A
 * API responde 400.
 */
public class ParametroInvalidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String parametro;

    /**
     * Cria a exceção.
     *
     * @param parametro nome do parâmetro
     * @param mensagem  o que está errado e como corrigir
     */
    public ParametroInvalidoException(String parametro, String mensagem) {
        super(mensagem);
        this.parametro = parametro;
    }

    /** @return nome do parâmetro */
    public String getParametro() {
        return parametro;
    }
}
