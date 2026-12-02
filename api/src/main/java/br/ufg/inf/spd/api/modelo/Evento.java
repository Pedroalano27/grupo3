package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.Normalizacao;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Fenômeno real no céu, identificado a partir de várias observações (coleção
 * {@code eventos}).
 *
 * <p>O código é digitado pelo pesquisador, único e gravado em maiúsculas. As regras que o
 * SQLite verifica com {@code CHECK} são verificadas aqui com Bean Validation, para que os dois
 * bancos aceitem exatamente os mesmos dados: {@code fim} não anterior a {@code inicio}, e a
 * posição estimada com as duas coordenadas ou nenhuma. O índice composto
 * {@code (status, inicio)} atende à listagem por situação e período.</p>
 *
 * <p>As observações e as investigações do evento apontam para ele por {@code eventoId}
 * (referência, não embutido): podem ser muitas, e cada uma é consultada sozinha.</p>
 */
@Document("eventos")
@CompoundIndex(name = "status_inicio", def = "{'status': 1, 'inicio': -1}")
public class Evento extends DocumentoBase {

    @NotBlank
    @Size(max = 30)
    @Indexed(unique = true)
    private String codigo;

    @NotNull
    private ClassificacaoEvento classificacao;

    @NotNull
    private StatusEvento status = StatusEvento.ABERTO;

    @NotNull
    private Instant inicio;

    private Instant fim;

    @DecimalMin("-90.0")
    @DecimalMax("90.0")
    private Double latitudeEstimada;

    @DecimalMin("-180.0")
    @DecimalMax("180.0")
    private Double longitudeEstimada;

    private Double magnitudePico;

    /** Construtor usado pelo Jackson e pelo Spring Data. */
    public Evento() {
    }

    /**
     * Cria um evento aberto.
     *
     * @param codigo        código único (é normalizado em maiúsculas)
     * @param classificacao classificação inicial
     * @param inicio        instante em que o fenômeno começou
     */
    public Evento(String codigo, ClassificacaoEvento classificacao, Instant inicio) {
        this.codigo = Normalizacao.codigo(codigo);
        this.classificacao = classificacao;
        this.inicio = inicio;
    }

    /**
     * Regra equivalente ao {@code CHECK (fim IS NULL OR fim >= inicio)} do SQLite.
     *
     * @return falso se {@code fim} for anterior a {@code inicio}
     */
    @JsonIgnore
    @AssertTrue(message = "o fim não pode ser anterior ao início")
    public boolean isPeriodoValido() {
        return fim == null || inicio == null || !fim.isBefore(inicio);
    }

    /**
     * A posição estimada tem as duas coordenadas ou nenhuma, como no SQLite.
     *
     * @return falso se só uma das coordenadas estiver preenchida
     */
    @JsonIgnore
    @AssertTrue(message = "informe latitude e longitude estimadas juntas, ou nenhuma")
    public boolean isPosicaoEstimadaCompleta() {
        return (latitudeEstimada == null) == (longitudeEstimada == null);
    }

    /** @return código único, em maiúsculas */
    public String getCodigo() {
        return codigo;
    }

    /** @param codigo código; é normalizado por {@link Normalizacao#codigo(String)} */
    public void setCodigo(String codigo) {
        this.codigo = Normalizacao.codigo(codigo);
    }

    /** @return classificação do fenômeno */
    public ClassificacaoEvento getClassificacao() {
        return classificacao;
    }

    /** @param classificacao classificação do fenômeno */
    public void setClassificacao(ClassificacaoEvento classificacao) {
        this.classificacao = classificacao;
    }

    /** @return situação na curadoria */
    public StatusEvento getStatus() {
        return status;
    }

    /** @param status situação na curadoria */
    public void setStatus(StatusEvento status) {
        this.status = status;
    }

    /** @return instante de início */
    public Instant getInicio() {
        return inicio;
    }

    /** @param inicio instante de início */
    public void setInicio(Instant inicio) {
        this.inicio = inicio;
    }

    /** @return instante de fim, ou nulo */
    public Instant getFim() {
        return fim;
    }

    /** @param fim instante de fim (opcional; não pode ser anterior ao início) */
    public void setFim(Instant fim) {
        this.fim = fim;
    }

    /** @return latitude estimada, ou nulo */
    public Double getLatitudeEstimada() {
        return latitudeEstimada;
    }

    /** @param latitudeEstimada latitude estimada (junto com a longitude, ou nenhuma) */
    public void setLatitudeEstimada(Double latitudeEstimada) {
        this.latitudeEstimada = latitudeEstimada;
    }

    /** @return longitude estimada, ou nulo */
    public Double getLongitudeEstimada() {
        return longitudeEstimada;
    }

    /** @param longitudeEstimada longitude estimada (junto com a latitude, ou nenhuma) */
    public void setLongitudeEstimada(Double longitudeEstimada) {
        this.longitudeEstimada = longitudeEstimada;
    }

    /** @return magnitude aparente de pico, ou nulo */
    public Double getMagnitudePico() {
        return magnitudePico;
    }

    /** @param magnitudePico magnitude aparente de pico (opcional) */
    public void setMagnitudePico(Double magnitudePico) {
        this.magnitudePico = magnitudePico;
    }
}
