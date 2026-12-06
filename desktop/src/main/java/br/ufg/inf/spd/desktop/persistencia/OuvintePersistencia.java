package br.ufg.inf.spd.desktop.persistencia;

import br.ufg.inf.spd.comum.mensagem.OperationType;

/**
 * Recebe um aviso depois de cada inserção, alteração ou remoção feita por um
 * {@link Repositorio}.
 *
 * <p>É o ponto de encaixe da integração: o
 * {@link br.ufg.inf.spd.desktop.integracao.PublicadorDesktop} converte a entidade em
 * {@link br.ufg.inf.spd.comum.mensagem.CrudOperation} e a publica no Redis depois do commit,
 * sem que o repositório precise conhecer o Redis.</p>
 *
 * <pre>{@code
 * repositorio.adicionarOuvinte((operacao, entidade) ->
 *         banco.aposConfirmar(() -> publicar(operacao, entidade)));
 * }</pre>
 *
 * @param <T> tipo da entidade
 */
@FunctionalInterface
public interface OuvintePersistencia<T extends EntidadeBase> {

    /**
     * Chamado depois que a gravação foi executada no banco.
     *
     * <p>Se a gravação estiver dentro de {@link BancoDeDados#emTransacao}, o aviso chega antes
     * do commit; o que só deve acontecer com a gravação confirmada (publicar no Redis, por
     * exemplo) vai para {@link BancoDeDados#aposConfirmar}. Exceções lançadas aqui são
     * registradas no log e não desfazem a gravação.</p>
     *
     * @param operacao tipo da gravação
     * @param entidade entidade no estado gravado (na remoção, o último estado conhecido)
     */
    void aoGravar(OperationType operacao, T entidade);
}
