package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dominio.Normalizacao;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexType;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexed;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Estação automática de monitoramento do céu (coleção {@code estacoes}).
 *
 * <p>O código tem índice único e é gravado em maiúsculas. A posição fica em dois formatos:
 * {@code latitude} e {@code longitude}, que aparecem no JSON da API e são validados, e
 * {@code localizacao}, um ponto GeoJSON com índice {@code 2dsphere}, usado nas consultas por
 * distância. Os {@code set} das coordenadas recalculam o ponto, então os dois formatos nunca
 * ficam diferentes.</p>
 */
@Document("estacoes")
public class Estacao extends DocumentoBase {

    /** Campo do ponto GeoJSON, para consultas geográficas. */
    public static final String CAMPO_LOCALIZACAO = "localizacao";

    @NotBlank
    @Size(max = 30)
    @Indexed(unique = true)
    private String codigo;

    @NotBlank
    @Size(max = 150)
    private String nome;

    @NotNull
    @DecimalMin("-90.0")
    @DecimalMax("90.0")
    private Double latitude;

    @NotNull
    @DecimalMin("-180.0")
    @DecimalMax("180.0")
    private Double longitude;

    private Double altitudeM;

    @NotNull
    private TipoEstacao tipo;

    private boolean ativa = true;

    @JsonIgnore
    @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE)
    private GeoJsonPoint localizacao;

    /** Construtor usado pelo Jackson e pelo Spring Data. */
    public Estacao() {
    }

    /**
     * Cria uma estação ativa.
     *
     * @param codigo    código único (é normalizado em maiúsculas)
     * @param nome      nome da estação
     * @param latitude  latitude em graus, de -90 a 90
     * @param longitude longitude em graus, de -180 a 180
     * @param tipo      tipo de câmera
     */
    public Estacao(String codigo, String nome, double latitude, double longitude, TipoEstacao tipo) {
        this.codigo = Normalizacao.codigo(codigo);
        this.nome = nome;
        this.tipo = tipo;
        this.latitude = latitude;
        this.longitude = longitude;
        this.localizacao = Geo.ponto(this.latitude, this.longitude);
    }

    /** @return código único, em maiúsculas */
    public String getCodigo() {
        return codigo;
    }

    /** @param codigo código; é normalizado por {@link Normalizacao#codigo(String)} */
    public void setCodigo(String codigo) {
        this.codigo = Normalizacao.codigo(codigo);
    }

    /** @return nome da estação */
    public String getNome() {
        return nome;
    }

    /** @param nome nome da estação */
    public void setNome(String nome) {
        this.nome = nome;
    }

    /** @return latitude em graus */
    public Double getLatitude() {
        return latitude;
    }

    /** @param latitude latitude em graus; recalcula a {@code localizacao} */
    public void setLatitude(Double latitude) {
        this.latitude = latitude;
        this.localizacao = Geo.ponto(this.latitude, this.longitude);
    }

    /** @return longitude em graus */
    public Double getLongitude() {
        return longitude;
    }

    /** @param longitude longitude em graus; recalcula a {@code localizacao} */
    public void setLongitude(Double longitude) {
        this.longitude = longitude;
        this.localizacao = Geo.ponto(this.latitude, this.longitude);
    }

    /** @return altitude em metros, ou nulo */
    public Double getAltitudeM() {
        return altitudeM;
    }

    /** @param altitudeM altitude em metros (opcional) */
    public void setAltitudeM(Double altitudeM) {
        this.altitudeM = altitudeM;
    }

    /** @return tipo de câmera */
    public TipoEstacao getTipo() {
        return tipo;
    }

    /** @param tipo tipo de câmera */
    public void setTipo(TipoEstacao tipo) {
        this.tipo = tipo;
    }

    /** @return se a estação está em operação */
    public boolean isAtiva() {
        return ativa;
    }

    /** @param ativa se a estação está em operação */
    public void setAtiva(boolean ativa) {
        this.ativa = ativa;
    }

    /** @return ponto GeoJSON (longitude, latitude), fora do JSON da API */
    @JsonIgnore
    public GeoJsonPoint getLocalizacao() {
        return localizacao;
    }
}
