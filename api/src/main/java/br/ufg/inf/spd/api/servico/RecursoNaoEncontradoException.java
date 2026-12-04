package br.ufg.inf.spd.api.servico;

/** Indica que não existe documento com o id pedido. A API responde 404. */
public class RecursoNaoEncontradoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String recurso;
    private final String id;

    /**
     * Cria a exceção.
     *
     * @param recurso nome do recurso (por exemplo {@code "Pesquisador"})
     * @param id      identificador procurado
     */
    public RecursoNaoEncontradoException(String recurso, String id) {
        super(recurso + " não encontrado(a): " + id);
        this.recurso = recurso;
        this.id = id;
    }

    /**
     * Nome do recurso procurado.
     *
     * @return o nome do recurso
     */
    public String getRecurso() {
        return recurso;
    }

    /**
     * Identificador procurado.
     *
     * @return o id
     */
    public String getId() {
        return id;
    }
}
