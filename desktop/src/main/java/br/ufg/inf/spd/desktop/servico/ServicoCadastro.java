package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.ConflitoDeVersaoException;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import br.ufg.inf.spd.desktop.persistencia.Repositorio;

import java.sql.SQLException;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Regras de cadastro comuns às entidades da tela: listar, abrir para edição, validar,
 * gravar e excluir.
 *
 * <p>As subclasses dizem a ordem da lista ({@link #ordem()}), as regras de cada campo
 * ({@link #validar}) e quem impede a exclusão ({@link #verificarExclusao}). A tela nunca altera
 * o objeto mostrado na tabela: abre uma cópia com {@link #abrirParaEdicao}, que confere a
 * versão, e grava a cópia. Assim um erro de validação não deixa a tabela com dados que não
 * estão no banco.</p>
 *
 * @param <T> tipo da entidade
 */
public abstract class ServicoCadastro<T extends EntidadeBase> {

    /** Banco da aplicação. */
    protected final BancoDeDados banco;
    /** Repositório da entidade. */
    protected final Repositorio<T> repositorio;

    /**
     * Cria o serviço.
     *
     * @param banco  banco aberto
     * @param classe classe da entidade
     */
    protected ServicoCadastro(BancoDeDados banco, Class<T> classe) {
        this.banco = Objects.requireNonNull(banco, "banco");
        this.repositorio = banco.repositorio(classe);
    }

    /**
     * Todos os registros, na ordem da tela.
     *
     * @return lista, possivelmente vazia
     */
    public List<T> listar() {
        List<T> todos = repositorio.listarTodos();
        todos.sort(ordem());
        return todos;
    }

    /**
     * Cópia atual do registro para edição.
     *
     * @param id           UUID do registro
     * @param versaoNaTela versão que a tela mostrava
     * @return o registro como está no banco
     * @throws ConflitoDeVersaoException se alguém gravou depois que a tela carregou
     * @throws br.ufg.inf.spd.desktop.persistencia.EntidadeNaoEncontradaException se não existir
     */
    public T abrirParaEdicao(String id, long versaoNaTela) {
        T atual = repositorio.obter(id);
        if (atual.getVersao() != versaoNaTela) {
            throw new ConflitoDeVersaoException(repositorio.classe(), id, versaoNaTela);
        }
        return atual;
    }

    /**
     * Valida e grava: insere se não tiver id, senão atualiza com controle de versão.
     *
     * @param entidade  registro preenchido pela tela
     * @param validacao erros de conversão já encontrados pela tela
     * @return o registro gravado
     * @throws ValidacaoException se algum campo for inválido
     */
    public T salvar(T entidade, Validacao validacao) {
        validar(entidade, validacao);
        validacao.lancarSeHouver();
        boolean nova = entidade.getId() == null;
        try {
            return nova ? repositorio.inserir(entidade) : repositorio.atualizar(entidade);
        } catch (RuntimeException e) {
            if (nova) {
                entidade.setId(null); // o inserir já tinha posto um id; a próxima tentativa é nova de novo
            }
            throw e;
        }
    }

    /**
     * Valida e grava, sem erros prévios.
     *
     * @param entidade registro
     * @return o registro gravado
     */
    public T salvar(T entidade) {
        return salvar(entidade, new Validacao());
    }

    /**
     * Exclui o registro.
     *
     * @param id UUID do registro
     * @throws EmUsoException se outros registros apontam para ele
     */
    public void excluir(String id) {
        verificarExclusao(id);
        repositorio.remover(id);
    }

    /** @return ordem dos registros na tela */
    protected abstract Comparator<T> ordem();

    /**
     * Regras de cada campo.
     *
     * @param entidade  registro a gravar
     * @param validacao onde registrar os erros
     */
    protected abstract void validar(T entidade, Validacao validacao);

    /**
     * Recusa a exclusão se outros registros apontam para este. A implementação padrão não
     * faz nada.
     *
     * @param id UUID do registro
     * @throws EmUsoException se o registro estiver em uso
     */
    protected void verificarExclusao(String id) {
    }

    /**
     * Quantos registros de outra entidade apontam para este pela coluna.
     *
     * @param classe entidade que referencia
     * @param coluna coluna da chave estrangeira
     * @param id     UUID referenciado
     * @return número de registros
     */
    protected long contarReferencias(Class<? extends EntidadeBase> classe, String coluna, String id) {
        try {
            return banco.repositorio(classe).dao().queryBuilder().where().eq(coluna, id).countOf();
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao contar referências em " + classe.getSimpleName(), e);
        }
    }

    /**
     * Ordem com nulos no fim.
     *
     * @param chave campo de ordenação
     * @param <T>   tipo da entidade
     * @param <C>   tipo do campo
     * @return comparador
     */
    protected static <T, C extends Comparable<? super C>> Comparator<T> porCampo(
            java.util.function.Function<T, C> chave) {
        return Comparator.comparing(chave, Comparator.nullsLast(Comparator.naturalOrder()));
    }
}
