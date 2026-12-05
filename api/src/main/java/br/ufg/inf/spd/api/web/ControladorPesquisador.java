package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.servico.ServicoPesquisador;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Endpoints de {@code /api/pesquisadores}: o CRUD de {@link ControladorCrud} e a consulta por
 * instituição, {@code GET /api/pesquisadores?instituicao=UFG}.
 */
@RestController
@RequestMapping("/api/pesquisadores")
@Tag(name = "Pesquisadores", description = "Pesquisadores do laboratório")
public class ControladorPesquisador extends ControladorCrud<Pesquisador> {

    private static final String INSTITUICAO = "instituicao";

    private final ServicoPesquisador servico;

    /**
     * Cria o controlador.
     *
     * @param servico serviço do recurso
     */
    public ControladorPesquisador(ServicoPesquisador servico) {
        super(servico);
        this.servico = servico;
    }

    /**
     * Lista os pesquisadores, todos ou só os de uma instituição.
     *
     * @param filtros aceita {@code instituicao}
     * @return lista, possivelmente vazia
     */
    @Override
    @Operation(summary = "Lista os pesquisadores", description = "Com instituicao, só os daquela instituição.")
    @Parameter(name = INSTITUICAO, in = ParameterIn.QUERY, description = "nome exato da instituição")
    public List<Pesquisador> listar(@Parameter(hidden = true) @RequestParam Map<String, String> filtros) {
        Filtros.aceitar(filtros, Set.of(INSTITUICAO));
        String instituicao = Filtros.texto(filtros, INSTITUICAO);
        return instituicao == null ? servico.listar() : servico.listarPorInstituicao(instituicao);
    }
}
