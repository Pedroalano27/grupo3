package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.servico.ServicoObservacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Endpoints de {@code /api/observacoes}, para os dois tipos: o corpo traz
 * {@code "tipo": "VISUAL"} ou {@code "tipo": "CAMERA"} e os campos daquele tipo.
 *
 * <p>Além do CRUD de {@link ControladorCrud}, a busca de relatos próximos no espaço e no tempo,
 * candidatos ao mesmo evento:
 * {@code GET /api/observacoes/proximas?lat=-16.68&lon=-49.25&raioKm=150&de=...&ate=...}.</p>
 */
@RestController
@RequestMapping("/api/observacoes")
@Tag(name = "Observações", description = "Relatos visuais e gravações de câmera")
public class ControladorObservacao extends ControladorCrud<Observacao> {

    private final ServicoObservacao servico;

    /**
     * Cria o controlador.
     *
     * @param servico serviço do recurso
     */
    public ControladorObservacao(ServicoObservacao servico) {
        super(servico);
        this.servico = servico;
    }

    /**
     * Observações a até {@code raioKm} do ponto e, se informado, dentro do período.
     *
     * @param filtros {@code lat}, {@code lon} e {@code raioKm} obrigatórios; {@code de} e
     *                {@code ate} opcionais
     * @return lista em ordem cronológica, possivelmente vazia
     */
    @GetMapping("/proximas")
    @Operation(summary = "Observações num raio e num período",
            description = "Relatos candidatos ao mesmo evento, em ordem cronológica.")
    @Parameter(name = "lat", in = ParameterIn.QUERY, required = true, description = "latitude do centro, de -90 a 90")
    @Parameter(name = "lon", in = ParameterIn.QUERY, required = true, description = "longitude do centro, de -180 a 180")
    @Parameter(name = "raioKm", in = ParameterIn.QUERY, required = true, description = "raio em km, até 2000")
    @Parameter(name = "de", in = ParameterIn.QUERY, description = "instante mínimo, ISO-8601 em UTC")
    @Parameter(name = "ate", in = ParameterIn.QUERY, description = "instante máximo, ISO-8601 em UTC")
    public List<Observacao> proximas(@Parameter(hidden = true) @RequestParam Map<String, String> filtros) {
        Filtros.aceitar(filtros, Set.of("lat", "lon", "raioKm", "de", "ate"));
        double lat = Filtros.numeroObrigatorio(filtros, "lat", -90, 90);
        double lon = Filtros.numeroObrigatorio(filtros, "lon", -180, 180);
        double raioKm = Filtros.numeroObrigatorio(filtros, "raioKm", 0, ControladorEstacao.RAIO_MAXIMO_KM);
        Instant de = Filtros.instante(filtros, "de");
        Instant ate = Filtros.instante(filtros, "ate");
        Filtros.conferirPeriodo(de, ate);
        return servico.listarProximas(lat, lon, raioKm, de, ate);
    }
}
