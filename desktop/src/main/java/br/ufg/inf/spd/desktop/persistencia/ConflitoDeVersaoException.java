package br.ufg.inf.spd.desktop.persistencia;

/**
 * Indica que a entidade foi alterada por outra gravação depois de ter sido lida: a versão em
 * memória não é mais a versão do banco. A tela deve recarregar a entidade e tentar de novo.
 */
public class ConflitoDeVersaoException extends PersistenciaException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param classe        classe da entidade
     * @param id            identificador da entidade
     * @param versaoLocal   versão que estava em memória
     */
    public ConflitoDeVersaoException(Class<?> classe, String id, long versaoLocal) {
        super(classe.getSimpleName() + " " + id + " foi alterado(a) por outra gravação"
                + " (versão local " + versaoLocal + " desatualizada)");
    }
}
