package br.ufg.inf.spd.api.servico;

/**
 * Indica que um documento não pode ser removido porque outros apontam para ele, por exemplo
 * uma estação com observações. A API responde 409.
 *
 * <p>É o equivalente do {@code ON DELETE RESTRICT} do SQLite: as duas aplicações recusam a
 * mesma remoção, e o integrador não recebe uma exclusão que o outro banco recusaria.</p>
 */
public class RecursoEmUsoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String recurso;
    private final String id;

    /**
     * Cria a exceção.
     *
     * @param recurso nome do recurso (por exemplo {@code "Estacao"})
     * @param id      identificador do documento
     * @param motivo  o que ainda aponta para ele (por exemplo {@code "há observações da estação"})
     */
    public RecursoEmUsoException(String recurso, String id, String motivo) {
        super(recurso + " " + id + " não pode ser removido(a): " + motivo);
        this.recurso = recurso;
        this.id = id;
    }

    /** @return nome do recurso */
    public String getRecurso() {
        return recurso;
    }

    /** @return identificador do documento */
    public String getId() {
        return id;
    }
}
