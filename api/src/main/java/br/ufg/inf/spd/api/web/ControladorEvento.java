package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Evento;
import br.ufg.inf.spd.api.servico.ServicoEvento;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Endpoints de {@code /api/eventos}: o CRUD de {@link ControladorCrud} e a consulta por
 * situação e período, {@code GET /api/eventos?status=ABERTO&de=2026-11-01T00:00:00Z}.
 */
@RestController
@RequestMapping("/api/eventos")
@Tag(name = "Eventos", description = "Fenômenos identificados a partir das observações")
public class ControladorEvento extends ControladorCrud<Evento> {

    private static final String STATUS = "status";
    private static final String DE = "de";
    private static final String ATE = "ate";

    private final ServicoEvento servico;

    /**
     * Cria o controlador.
     *
     * @param servico serviço do recurso
     */
    public ControladorEvento(ServicoEvento servico) {
        super(servico);
        this.servico = servico;
    }

    /**
     * Lista os eventos, todos ou filtrados. Com algum filtro, a ordem é do início mais recente
     * para o mais antigo.
     *
     * @param filtros aceita {@code status}, {@code de} e {@code ate}, todos opcionais
     * @return lista, possivelmente vazia
     */
    @Override
    @Operation(summary = "Lista os eventos", description = "Filtros opcionais por situação e pelo instante de início.")
    @Parameter(name = STATUS, in = ParameterIn.QUERY, description = "ABERTO, CONFIRMADO ou DESCARTADO")
    @Parameter(name = DE, in = ParameterIn.QUERY, description = "início mínimo, ISO-8601 em UTC")
    @Parameter(name = ATE, in = ParameterIn.QUERY, description = "início máximo, ISO-8601 em UTC")
    public List<Evento> listar(@Parameter(hidden = true) @RequestParam Map<String, String> filtros) {
        Filtros.aceitar(filtros, Set.of(STATUS, DE, ATE));
        StatusEvento status = Filtros.enumeracao(filtros, STATUS, StatusEvento.class);
        Instant de = Filtros.instante(filtros, DE);
        Instant ate = Filtros.instante(filtros, ATE);
        Filtros.conferirPeriodo(de, ate);
        if (status == null && de == null && ate == null) {
            return servico.listar();
        }
        return servico.listarPor(status, de, ate);
    }
}
