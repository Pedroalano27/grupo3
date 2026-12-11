package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.servico.ServicoEstacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Endpoints de {@code /api/estacoes}: o CRUD de {@link ControladorCrud} e a busca por raio,
 * {@code GET /api/estacoes/proximas?lat=-16.68&lon=-49.25&raioKm=50}.
 */
@RestController
@RequestMapping("/api/estacoes")
@Tag(name = "Estações", description = "Estações automáticas de câmera")
public class ControladorEstacao extends ControladorCrud<Estacao> {

    /** Maior raio aceito nas buscas por distância, em km. */
    static final double RAIO_MAXIMO_KM = 2000;

    private final ServicoEstacao servico;

    /**
     * Cria o controlador.
     *
     * @param servico serviço do recurso
     */
    public ControladorEstacao(ServicoEstacao servico) {
        super(servico);
        this.servico = servico;
    }

    /**
     * Estações a até {@code raioKm} do ponto, da mais próxima para a mais distante.
     *
     * @param filtros {@code lat}, {@code lon} e {@code raioKm}, todos obrigatórios
     * @return lista, possivelmente vazia
     */
    @GetMapping("/proximas")
    @Operation(summary = "Estações num raio", description = "Ordenadas da mais próxima para a mais distante.")
    @Parameter(name = "lat", in = ParameterIn.QUERY, required = true, description = "latitude do centro, de -90 a 90")
    @Parameter(name = "lon", in = ParameterIn.QUERY, required = true, description = "longitude do centro, de -180 a 180")
    @Parameter(name = "raioKm", in = ParameterIn.QUERY, required = true, description = "raio em km, até 2000")
    public List<Estacao> proximas(@Parameter(hidden = true) @RequestParam Map<String, String> filtros) {
        Filtros.aceitar(filtros, Set.of("lat", "lon", "raioKm"));
        double lat = Filtros.numeroObrigatorio(filtros, "lat", -90, 90);
        double lon = Filtros.numeroObrigatorio(filtros, "lon", -180, 180);
        double raioKm = Filtros.numeroObrigatorio(filtros, "raioKm", 0, RAIO_MAXIMO_KM);
        return servico.listarProximas(lat, lon, raioKm);
    }
}
