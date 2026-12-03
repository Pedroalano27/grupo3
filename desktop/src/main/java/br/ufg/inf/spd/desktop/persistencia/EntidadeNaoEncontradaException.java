package br.ufg.inf.spd.desktop.persistencia;

/** Indica que uma entidade com o {@code id} informado não existe no banco. */
public class EntidadeNaoEncontradaException extends PersistenciaException {

    private static final long serialVersionUID = 1L;

    private final String id;

    /**
     * Cria a exceção.
     *
     * @param classe classe da entidade procurada
     * @param id     identificador procurado
     */
    public EntidadeNaoEncontradaException(Class<?> classe, String id) {
        super(classe.getSimpleName() + " não encontrado(a): " + id);
        this.id = id;
    }

    /**
     * Identificador que não foi encontrado.
     *
     * @return o UUID procurado
     */
    public String getId() {
        return id;
    }
}
