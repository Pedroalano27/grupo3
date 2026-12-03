package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.api.servico.ServicoCrud;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Objects;

/**
 * Endpoints REST de CRUD comuns a todos os recursos.
 *
 * <p>Cada recurso cria uma subclasse com o caminho base:</p>
 * <pre>{@code
 * @RestController
 * @RequestMapping("/api/imoveis")
 * public class ControladorImovel extends ControladorCrud<Imovel> {
 *     public ControladorImovel(ServicoImovel servico) {
 *         super(servico);
 *     }
 * }
 * }</pre>
 *
 * <table>
 *   <caption>Endpoints gerados</caption>
 *   <tr><th>Método</th><th>Caminho</th><th>Sucesso</th><th>Erros</th></tr>
 *   <tr><td>GET</td><td>/</td><td>200 lista</td><td></td></tr>
 *   <tr><td>GET</td><td>/{id}</td><td>200</td><td>404</td></tr>
 *   <tr><td>POST</td><td>/</td><td>201 + Location</td><td>400, 409 (id repetido)</td></tr>
 *   <tr><td>PUT</td><td>/{id}</td><td>200</td><td>400, 404, 409 (versão desatualizada)</td></tr>
 *   <tr><td>DELETE</td><td>/{id}</td><td>204</td><td>404</td></tr>
 * </table>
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
     * Lista todos os documentos.
     *
     * @return lista, possivelmente vazia
     */
    @GetMapping
    public List<T> listar() {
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
