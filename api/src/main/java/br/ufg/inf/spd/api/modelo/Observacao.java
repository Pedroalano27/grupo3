package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dominio.TipoObservacao;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Relato de um fenômeno (coleção {@code observacoes}), com duas subclasses:
 * {@link ObservacaoVisual} e {@link ObservacaoCamera}.
 *
 * <p><b>Coleção polimórfica.</b> Os dois tipos ficam na mesma coleção, cada documento só com
 * os seus campos: nada de colunas vazias, como acontece na tabela única do SQLite. O campo
 * {@code tipo} ({@code VISUAL} ou {@code CAMERA}) aparece no JSON e no documento, e decide a
 * subclasse em dois lugares:</p>
 * <ul>
 *   <li>na API, o Jackson lê {@code tipo} para criar a subclasse certa
 *       ({@code @JsonTypeInfo} com {@code EXISTING_PROPERTY});</li>
 *   <li>no MongoDB, o Spring Data grava o apelido da classe em {@code _class}
 *       ({@code @TypeAlias} nas subclasses). As subclasses também têm {@code @Document}, para
 *       serem registradas ao iniciar a aplicação, antes da primeira leitura.</li>
 * </ul>
 *
 * <p><b>Consulta no espaço e no tempo.</b> O índice composto {@code (localizacao 2dsphere,
 * ocorridaEm)} atende à consulta principal do AstroTrace: relatos próximos de um ponto numa
 * janela de tempo, que provavelmente são o mesmo fenômeno. É o único índice geográfico da
 * coleção, para que as consultas {@code $near} não fiquem ambíguas.</p>
 *
 * <p>{@code eventoId} é uma referência opcional ao {@link Evento}: a observação chega antes de
 * ser agrupada.</p>
 */
@Document("observacoes")
@CompoundIndex(name = "localizacao_ocorrida_em", def = "{'localizacao': '2dsphere', 'ocorridaEm': 1}")
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "tipo")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ObservacaoVisual.class, name = "VISUAL"),
        @JsonSubTypes.Type(value = ObservacaoCamera.class, name = "CAMERA")})
public abstract class Observacao extends DocumentoBase {

    /** Campo do ponto GeoJSON, para consultas geográficas. */
    public static final String CAMPO_LOCALIZACAO = "localizacao";

    /** Campo do instante, para consultas por período. */
    public static final String CAMPO_OCORRIDA_EM = "ocorridaEm";

    private TipoObservacao tipo;

    @NotNull
    private Instant ocorridaEm;

    @NotNull
    @DecimalMin("-90.0")
    @DecimalMax("90.0")
    private Double latitude;

    @NotNull
    @DecimalMin("-180.0")
    @DecimalMax("180.0")
    private Double longitude;

    @Size(max = 2000)
    private String descricao;

    @Indexed
    private String eventoId;

    @JsonIgnore
    private GeoJsonPoint localizacao;

    /**
     * Construtor das subclasses.
     *
     * @param tipo tipo fixo da subclasse
     */
    protected Observacao(TipoObservacao tipo) {
        this.tipo = tipo;
    }

    /**
     * Construtor das subclasses com os campos comuns obrigatórios.
     *
     * @param tipo       tipo fixo da subclasse
     * @param ocorridaEm instante do fenômeno
     * @param latitude   latitude em graus, de -90 a 90
     * @param longitude  longitude em graus, de -180 a 180
     */
    protected Observacao(TipoObservacao tipo, Instant ocorridaEm, double latitude, double longitude) {
        this.tipo = tipo;
        this.ocorridaEm = ocorridaEm;
        this.latitude = latitude;
        this.longitude = longitude;
        this.localizacao = Geo.ponto(this.latitude, this.longitude);
    }

    /** @return tipo da observação; vem da subclasse */
    public TipoObservacao getTipo() {
        return tipo;
    }

    /** @return instante do fenômeno */
    public Instant getOcorridaEm() {
        return ocorridaEm;
    }

    /** @param ocorridaEm instante do fenômeno */
    public void setOcorridaEm(Instant ocorridaEm) {
        this.ocorridaEm = ocorridaEm;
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

    /** @return descrição livre, ou nulo */
    public String getDescricao() {
        return descricao;
    }

    /** @param descricao descrição livre (opcional) */
    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    /** @return UUID do evento a que a observação pertence, ou nulo */
    public String getEventoId() {
        return eventoId;
    }

    /** @param eventoId UUID do evento (opcional) */
    public void setEventoId(String eventoId) {
        this.eventoId = eventoId;
    }

    /** @return ponto GeoJSON (longitude, latitude), fora do JSON da API */
    @JsonIgnore
    public GeoJsonPoint getLocalizacao() {
        return localizacao;
    }
}
