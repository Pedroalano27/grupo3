package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.api.persistencia.AgregadoComPartes;
import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dominio.StatusInvestigacao;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Investigação de um {@link Evento} (coleção {@code investigacoes}): a raiz do agregado com os
 * {@link Participante participantes} (N:M) e o {@link Laudo} (1:1), ambos embutidos.
 *
 * <p><b>Por que embutir.</b> Participantes e laudo só existem dentro da investigação e são
 * lidos junto com ela: uma consulta traz tudo, e a gravação do documento é atômica. O
 * evento, ao contrário, é referenciado por {@code eventoId}: existe sozinho e é compartilhado
 * por várias investigações.</p>
 *
 * <p><b>Regras do agregado</b>, validadas no serviço da investigação: exatamente um
 * participante {@code LIDER}; nenhum pesquisador repetido; {@code eventoId} e cada
 * {@code pesquisadorId} precisam existir.</p>
 *
 * <p>O {@code laudo} é somente leitura no JSON deste recurso: tem endpoint próprio
 * ({@code /api/investigacoes/{id}/laudo}). Assim um {@code PUT} da investigação não apaga o
 * laudo por engano.</p>
 */
@Document("investigacoes")
public class Investigacao extends DocumentoBase implements AgregadoComPartes {

    /** Caminho do id do pesquisador dentro da lista embutida, para consultas. */
    public static final String CAMPO_PARTICIPANTES_PESQUISADOR = "participantes.pesquisadorId";

    @NotBlank
    @Size(max = 200)
    private String titulo;

    @NotBlank
    @Indexed
    private String eventoId;

    @NotNull
    private StatusInvestigacao status = StatusInvestigacao.EM_ANDAMENTO;

    @NotNull
    private Instant abertaEm;

    @Valid
    private List<Participante> participantes = new ArrayList<>();

    @Valid
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Laudo laudo;

    /** Construtor usado pelo Jackson e pelo Spring Data. */
    public Investigacao() {
    }

    /**
     * Cria uma investigação em andamento.
     *
     * @param titulo   título curto
     * @param eventoId UUID do evento investigado
     * @param abertaEm instante de abertura
     */
    public Investigacao(String titulo, String eventoId, Instant abertaEm) {
        this.titulo = titulo;
        this.eventoId = eventoId;
        this.abertaEm = abertaEm;
    }

    @Override
    public void completarIdsDasPartes(Supplier<String> novoId) {
        for (Participante participante : participantes) {
            if (participante.getId() == null || participante.getId().isBlank()) {
                participante.setId(novoId.get());
            }
        }
        if (laudo != null && (laudo.getId() == null || laudo.getId().isBlank())) {
            laudo.setId(novoId.get());
        }
    }

    /** @return título curto */
    public String getTitulo() {
        return titulo;
    }

    /** @param titulo título curto */
    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    /** @return UUID do evento investigado */
    public String getEventoId() {
        return eventoId;
    }

    /** @param eventoId UUID do evento investigado */
    public void setEventoId(String eventoId) {
        this.eventoId = eventoId;
    }

    /** @return situação da investigação */
    public StatusInvestigacao getStatus() {
        return status;
    }

    /** @param status situação da investigação */
    public void setStatus(StatusInvestigacao status) {
        this.status = status;
    }

    /** @return instante de abertura */
    public Instant getAbertaEm() {
        return abertaEm;
    }

    /** @param abertaEm instante de abertura */
    public void setAbertaEm(Instant abertaEm) {
        this.abertaEm = abertaEm;
    }

    /** @return participantes (lista nunca nula) */
    public List<Participante> getParticipantes() {
        return participantes;
    }

    /** @param participantes participantes; nulo vira lista vazia */
    public void setParticipantes(List<Participante> participantes) {
        this.participantes = participantes == null ? new ArrayList<>() : new ArrayList<>(participantes);
    }

    /** @return laudo, ou nulo enquanto não for emitido */
    public Laudo getLaudo() {
        return laudo;
    }

    /** @param laudo laudo (use o endpoint do laudo; o JSON deste recurso ignora o campo) */
    public void setLaudo(Laudo laudo) {
        this.laudo = laudo;
    }
}
