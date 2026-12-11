package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.api.servico.ServicoCrud;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Endpoints REST de CRUD comuns a todos os recursos.
 *
 * <p>Cada recurso cria uma subclasse com o caminho base:</p>
 * <pre>{@code
 * @RestController
 * @RequestMapping("/api/pesquisadores")
 * public class ControladorPesquisador extends ControladorCrud<Pesquisador> {
 *     public ControladorPesquisador(ServicoPesquisador servico) {
 *         super(servico);
 *     }
 * }
 * }</pre>
 *
 * <table>
 *   <caption>Endpoints gerados</caption>
 *   <tr><th>Método</th><th>Caminho</th><th>Sucesso</th><th>Erros</th></tr>
 *   <tr><td>GET</td><td>/</td><td>200 lista</td><td>400 (parâmetro não aceito)</td></tr>
 *   <tr><td>GET</td><td>/{id}</td><td>200</td><td>404</td></tr>
 *   <tr><td>POST</td><td>/</td><td>201 + Location</td><td>400, 409 (id repetido)</td></tr>
 *   <tr><td>PUT</td><td>/{id}</td><td>200</td><td>400, 404, 409 (versão desatualizada)</td></tr>
 *   <tr><td>DELETE</td><td>/{id}</td><td>204</td><td>404</td></tr>
 * </table>
 *
 * <p><b>Consulta própria.</b> O {@code GET /} recebe os parâmetros da URL num mapa. Sem
 * parâmetros, lista tudo; com algum parâmetro, a implementação padrão responde 400.</p>
 *
 * <p>Um recurso com consulta própria no mesmo caminho (por exemplo,
 * {@code GET /api/eventos?status=ABERTO}) <b>sobrescreve</b> {@link #listar(Map)}, em vez de
 * criar outro método com {@code @GetMapping}: dois métodos no mesmo caminho dão erro de
 * mapeamento ambíguo ao iniciar a aplicação. O {@code params} do {@code @GetMapping} também não
 * serve, porque só funciona com parâmetros obrigatórios. Na sobrescrita, cada parâmetro é
 * descrito com {@code @Parameter(name = ..., in = ParameterIn.QUERY)}, para aparecer no
 * Swagger, e lido com {@link Filtros}.</p>
 *
 * <p>Os erros seguem o formato Problem Details (RFC 9457), montado por
 * {@link TratadorDeErros}.</p>
 *
 * @param <T> tipo do documento
 */
public abstract class ControladorCrud<T extends DocumentoBase> {

    private final ServicoCrud<T> servico;

    /**
     * Cria o controlador.
     *
     * @param servico serviço do recurso
     */
    protected ControladorCrud(ServicoCrud<T> servico) {
        this.servico = Objects.requireNonNull(servico, "servico");
    }

    /**
     * Lista todos os documentos. As subclasses com consulta própria sobrescrevem este método.
     *
     * @param filtros parâmetros da URL; a implementação padrão não aceita nenhum
     * @return lista, possivelmente vazia
     * @throws ParametroInvalidoException se vier algum parâmetro
     */
    @GetMapping
    public List<T> listar(@Parameter(hidden = true) @RequestParam Map<String, String> filtros) {
        Filtros.aceitar(filtros, Set.of());
        return servico.listar();
    }

    /**
     * Busca um documento.
     *
     * @param id UUID do documento
     * @return o documento
     */
    @GetMapping("/{id}")
    public T buscar(@PathVariable String id) {
        return servico.buscar(id);
    }

    /**
     * Cria um documento.
     *
     * @param corpo documento a criar (validado com Bean Validation)
     * @return 201 com o documento criado e o cabeçalho {@code Location}
     */
    @PostMapping
    public ResponseEntity<T> criar(@Valid @RequestBody T corpo) {
        T criado = servico.criar(corpo);
        URI local = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.getId())
                .toUri();
        return ResponseEntity.created(local).body(criado);
    }

    /**
     * Substitui um documento.
     *
     * @param id    UUID do documento
     * @param corpo novo conteúdo; envie {@code versao} para detectar alterações concorrentes
     * @return o documento gravado
     */
    @PutMapping("/{id}")
    public T atualizar(@PathVariable String id, @Valid @RequestBody T corpo) {
        return servico.atualizar(id, corpo);
    }

    /**
     * Remove um documento.
     *
     * @param id UUID do documento
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable String id) {
        servico.remover(id);
    }

    /**
     * Serviço do recurso, para endpoints específicos nas subclasses.
     *
     * @return o serviço
     */
    protected ServicoCrud<T> servico() {
        return servico;
    }
}
