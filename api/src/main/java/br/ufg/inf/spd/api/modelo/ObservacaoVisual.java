package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.comum.dominio.TipoObservacao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Observação visual: uma pessoa viu o fenômeno e fez o relato.
 *
 * <p>Só guarda um apelido público de quem viu, sem CPF, telefone ou endereço: junto com as
 * coordenadas e o horário, um nome completo identificaria onde a pessoa estava (minimização
 * de dados, LGPD).</p>
 */
@Document("observacoes")
@TypeAlias("VISUAL")
public class ObservacaoVisual extends Observacao {

    @NotBlank
    @Size(max = 60)
    private String observador;

    private Double magnitudeEstimada;

    @Size(max = 30)
    private String cor;

    @Positive
    private Double duracaoSegundos;

    /** Construtor usado pelo Jackson e pelo Spring Data. */
    public ObservacaoVisual() {
        super(TipoObservacao.VISUAL);
    }

    /**
     * Cria uma observação visual.
     *
     * @param ocorridaEm instante do avistamento
     * @param latitude   latitude do observador
     * @param longitude  longitude do observador
     * @param observador apelido público de quem viu
     */
    public ObservacaoVisual(Instant ocorridaEm, double latitude, double longitude, String observador) {
        super(TipoObservacao.VISUAL, ocorridaEm, latitude, longitude);
        this.observador = observador;
    }

    /** @return apelido público de quem viu */
    public String getObservador() {
        return observador;
    }

    /** @param observador apelido público de quem viu */
    public void setObservador(String observador) {
        this.observador = observador;
    }

    /** @return magnitude estimada pelo observador, ou nulo */
    public Double getMagnitudeEstimada() {
        return magnitudeEstimada;
    }

    /** @param magnitudeEstimada magnitude estimada (opcional) */
    public void setMagnitudeEstimada(Double magnitudeEstimada) {
        this.magnitudeEstimada = magnitudeEstimada;
    }

    /** @return cor percebida, ou nulo */
    public String getCor() {
        return cor;
    }

    /** @param cor cor percebida (opcional) */
    public void setCor(String cor) {
        this.cor = cor;
    }

    /** @return duração percebida em segundos, ou nulo */
    public Double getDuracaoSegundos() {
        return duracaoSegundos;
    }

    /** @param duracaoSegundos duração percebida em segundos, maior que zero (opcional) */
    public void setDuracaoSegundos(Double duracaoSegundos) {
        this.duracaoSegundos = duracaoSegundos;
    }
}
