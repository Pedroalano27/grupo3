package br.ufg.inf.spd.desktop.persistencia;

import br.ufg.inf.spd.comum.mensagem.OperationType;

/**
 * Recebe um aviso depois de cada inserção, alteração ou remoção feita por um
 * {@link Repositorio}.
 *
 * <p>É o ponto de encaixe da integração (etapa 2): um ouvinte converte a entidade em
 * {@link br.ufg.inf.spd.comum.mensagem.CrudOperation} e a publica no Redis, sem que o
 * repositório precise conhecer o Redis.</p>
 *
 * <pre>{@code
 * repositorio.adicionarOuvinte((operacao, entidade) ->
 *         publisher.publishOperation(paraMensagem(operacao, entidade)));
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
     * do commit. Exceções lançadas aqui são registradas no log e não desfazem a gravação.</p>
     *
     * @param operacao tipo da gravação
     * @param entidade entidade no estado gravado (na remoção, o último estado conhecido)
     */
    void aoGravar(OperationType operacao, T entidade);
}
