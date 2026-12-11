package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.integracao.PublicadorApi;
import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Objects;

/**
 * Regras de CRUD comuns a todos os documentos.
 *
 * <p>Cada recurso cria uma subclasse com {@code @Service}:</p>
 * <pre>{@code
 * @Service
 * public class ServicoPesquisador extends ServicoCrud<Pesquisador> {
 *     public ServicoPesquisador(RepositorioPesquisador repositorio) {
 *         super(repositorio, "Pesquisador");
 *     }
 * }
 * }</pre>
 *
 * <p>O que esta classe resolve e um {@code repository.save()} direto não resolve:</p>
 * <ul>
 *   <li>{@link #criar} usa {@code insert}: um id repetido gera erro em vez de sobrescrever o
 *       documento existente;</li>
 *   <li>{@link #atualizar} preserva {@code criadoEm}. O corpo de um {@code PUT} não traz esse
 *       campo, e um {@code save} direto gravaria nulo por cima do valor original;</li>
 *   <li>{@link #atualizar} usa a versão enviada pelo cliente, quando houver, para detectar
 *       alterações concorrentes;</li>
 *   <li>{@link #remover} publica a remoção no Redis com o último estado do documento, quando
 *       a publicação está ligada ({@link PublicadorApi}).</li>
 * </ul>
 *
 * <p>Três ganchos permitem às subclasses acrescentar regras sem reescrever o CRUD:</p>
 * <ul>
 *   <li>{@link #validarReferencias}: antes de criar ou atualizar, conferir se os ids
 *       referenciados existem (lançar {@link ReferenciaInexistenteException}, 422);</li>
 *   <li>{@link #prepararAtualizacao}: antes de atualizar, copiar do documento gravado o que o
 *       corpo do {@code PUT} não pode alterar, como uma parte embutida que tem endpoint
 *       próprio;</li>
 *   <li>{@link #verificarRemocao}: antes de remover, recusar se outros documentos apontam
 *       para este (lançar {@link RecursoEmUsoException}, 409).</li>
 * </ul>
 *
 * @param <T> tipo do documento
 */
public class ServicoCrud<T extends DocumentoBase> {

    private final MongoRepository<T, String> repositorio;
    private final String nomeRecurso;
    private PublicadorApi publicador;

    /**
     * Cria o serviço.
     *
     * @param repositorio repositório Spring Data do documento
     * @param nomeRecurso nome usado nas mensagens de erro
     */
    public ServicoCrud(MongoRepository<T, String> repositorio, String nomeRecurso) {
        this.repositorio = Objects.requireNonNull(repositorio, "repositorio");
        this.nomeRecurso = Objects.requireNonNull(nomeRecurso, "nomeRecurso");
    }

    /**
     * Lista todos os documentos.
     *
     * @return lista, possivelmente vazia
     */
    public List<T> listar() {
        return repositorio.findAll();
    }

    /**
     * Busca um documento que precisa existir.
     *
     * @param id UUID do documento
     * @return o documento
     * @throws RecursoNaoEncontradoException se não existir
     */
    public T buscar(String id) {
        return repositorio.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(nomeRecurso, id));
    }

    /**
     * Cria um documento. Se o {@code id} vier preenchido (caso do integrador), ele é mantido;
     * senão um UUID é gerado. Datas e versão enviadas pelo cliente são ignoradas.
     *
     * @param documento documento a criar
     * @return o documento gravado, com id, versão 0 e datas
     * @throws org.springframework.dao.DuplicateKeyException se já existir documento com o id
     */
    public T criar(T documento) {
        Objects.requireNonNull(documento, "documento");
        documento.setVersao(null);
        documento.setCriadoEm(null);
        documento.setAtualizadoEm(null);
        validarReferencias(documento);
        return repositorio.insert(documento);
    }

    /**
     * Substitui um documento existente.
     *
     * @param id        UUID do documento
     * @param documento novo conteúdo; se trouxer {@code versao}, ela precisa ser a atual
     * @return o documento gravado, com a versão incrementada
     * @throws RecursoNaoEncontradoException se não existir
     * @throws org.springframework.dao.OptimisticLockingFailureException se a versão enviada
     *         estiver desatualizada
     */
    public T atualizar(String id, T documento) {
        Objects.requireNonNull(documento, "documento");
        T atual = buscar(id);
        documento.setId(id);
        documento.setCriadoEm(atual.getCriadoEm());
        if (documento.getVersao() == null) {
            documento.setVersao(atual.getVersao());
        }
        prepararAtualizacao(atual, documento);
        validarReferencias(documento);
        return repositorio.save(documento);
    }

    /**
     * Remove um documento.
     *
     * @param id UUID do documento
     * @throws RecursoNaoEncontradoException se não existir
     */
    public void remover(String id) {
        if (!repositorio.existsById(id)) {
            throw new RecursoNaoEncontradoException(nomeRecurso, id);
        }
        verificarRemocao(id);
        T ultimoEstado = publicador == null ? null : repositorio.findById(id).orElse(null);
        repositorio.deleteById(id);
        if (ultimoEstado != null) {
            publicador.removido(ultimoEstado);
        }
    }

    /**
     * Publicador das remoções. Opcional: sem ele (publicação desligada, testes com Mockito)
     * a remoção só apaga.
     *
     * @param publicador publicador da API
     */
    @Autowired(required = false)
    public void setPublicador(PublicadorApi publicador) {
        this.publicador = publicador;
    }

    /**
     * Gancho chamado antes de criar e de atualizar. A implementação padrão não faz nada.
     *
     * @param documento documento que será gravado
     * @throws ReferenciaInexistenteException se a subclasse encontrar uma referência inválida
     */
    protected void validarReferencias(T documento) {
    }

    /**
     * Gancho chamado ao atualizar, depois de copiar {@code id}, {@code criadoEm} e
     * {@code versao}. A implementação padrão não faz nada.
     *
     * @param atual documento como está gravado
     * @param novo  documento que vai substituí-lo; pode ser alterado aqui
     */
    protected void prepararAtualizacao(T atual, T novo) {
    }

    /**
     * Gancho chamado antes de remover um documento que existe. A implementação padrão não
     * faz nada.
     *
     * @param id UUID do documento
     * @throws RecursoEmUsoException se a subclasse encontrar documentos que apontam para ele
     */
    protected void verificarRemocao(String id) {
    }

    /**
     * Conta os documentos.
     *
     * @return número de documentos
     */
    public long contar() {
        return repositorio.count();
    }

    /**
     * Nome do recurso, usado nas mensagens.
     *
     * @return o nome
     */
    public String nomeRecurso() {
        return nomeRecurso;
    }

    /**
     * Repositório, para consultas específicas nas subclasses.
     *
     * @return o repositório
     */
    protected MongoRepository<T, String> repositorio() {
        return repositorio;
    }
}
