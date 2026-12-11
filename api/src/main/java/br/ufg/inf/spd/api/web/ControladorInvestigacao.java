package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Laudo;
import br.ufg.inf.spd.api.servico.ServicoInvestigacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Endpoints de {@code /api/investigacoes}: o CRUD de {@link ControladorCrud}, a consulta por
 * participante ({@code GET /api/investigacoes?pesquisadorId=...}) e o subrecurso do laudo,
 * {@code /api/investigacoes/{id}/laudo}.
 *
 * <p>O laudo não muda pelo {@code PUT} da investigação (o campo é somente leitura no JSON):
 * só pelo subrecurso. Assim quem edita a equipe não apaga o laudo por engano.</p>
 */
@RestController
@RequestMapping("/api/investigacoes")
@Tag(name = "Investigações", description = "Investigações de eventos, com equipe e laudo")
public class ControladorInvestigacao extends ControladorCrud<Investigacao> {

    private static final String PESQUISADOR_ID = "pesquisadorId";

    private final ServicoInvestigacao servico;

    /**
     * Cria o controlador.
     *
     * @param servico serviço do recurso
     */
    public ControladorInvestigacao(ServicoInvestigacao servico) {
        super(servico);
        this.servico = servico;
    }

    /**
     * Lista as investigações, todas ou só as de que um pesquisador participa.
     *
     * @param filtros aceita {@code pesquisadorId}
     * @return lista, possivelmente vazia
     */
    @Override
    @Operation(summary = "Lista as investigações", description = "Com pesquisadorId, só aquelas de que ele participa.")
    @Parameter(name = PESQUISADOR_ID, in = ParameterIn.QUERY, description = "UUID do pesquisador")
    public List<Investigacao> listar(@Parameter(hidden = true) @RequestParam Map<String, String> filtros) {
        Filtros.aceitar(filtros, Set.of(PESQUISADOR_ID));
        String pesquisadorId = Filtros.texto(filtros, PESQUISADOR_ID);
        return pesquisadorId == null ? servico.listar() : servico.listarPorPesquisador(pesquisadorId);
    }

    /**
     * Laudo da investigação.
     *
     * @param id UUID da investigação
     * @return o laudo; 404 se a investigação não existir ou ainda não tiver laudo
     */
    @GetMapping("/{id}/laudo")
    @Operation(summary = "Busca o laudo da investigação")
    public Laudo buscarLaudo(@PathVariable String id) {
        return servico.buscarLaudo(id);
    }

    /**
     * Emite ou substitui o laudo.
     *
     * @param id    UUID da investigação
     * @param laudo laudo (validado com Bean Validation)
     * @return o laudo gravado
     */
    @PutMapping("/{id}/laudo")
    @Operation(summary = "Emite ou substitui o laudo",
            description = "Um laudo que já existia mantém o id. Sem emitidoEm, vale o anterior ou o instante atual.")
    public Laudo gravarLaudo(@PathVariable String id, @Valid @RequestBody Laudo laudo) {
        return servico.gravarLaudo(id, laudo);
    }

    /**
     * Remove o laudo, mantendo a investigação.
     *
     * @param id UUID da investigação
     */
    @DeleteMapping("/{id}/laudo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove o laudo")
    public void removerLaudo(@PathVariable String id) {
        servico.removerLaudo(id);
    }
}
