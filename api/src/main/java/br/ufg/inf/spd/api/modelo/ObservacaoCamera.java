package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.comum.dominio.TipoObservacao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Observação de câmera: uma {@link Estacao} gravou o fenômeno.
 *
 * <p>{@code estacaoId} é obrigatório e indexado: a estação não pode ser removida enquanto
 * tiver observações, a mesma regra do {@code ON DELETE RESTRICT} do SQLite. O vídeo só aceita
 * endereços {@code http} ou {@code https}, como o {@code CHECK} do SQLite.</p>
 */
@Document("observacoes")
@TypeAlias("CAMERA")
public class ObservacaoCamera extends Observacao {

    /** Campo da referência à estação, para consultas. */
    public static final String CAMPO_ESTACAO_ID = "estacaoId";

    @NotBlank
    @Indexed
    private String estacaoId;

    @NotBlank
    @Size(max = 500)
    @Pattern(regexp = "^https?://\\S+$", message = "deve ser um endereço http ou https")
    private String urlVideo;

    @Positive
    private Integer quadros;

    @Positive
    private Double fps;

    /** Construtor usado pelo Jackson e pelo Spring Data. */
    public ObservacaoCamera() {
        super(TipoObservacao.CAMERA);
    }

    /**
     * Cria uma observação de câmera.
     *
     * @param ocorridaEm instante da gravação
     * @param latitude   latitude da estação
     * @param longitude  longitude da estação
     * @param estacaoId  UUID da estação que gravou
     * @param urlVideo   endereço http ou https do vídeo
     */
    public ObservacaoCamera(Instant ocorridaEm, double latitude, double longitude, String estacaoId,
                            String urlVideo) {
        super(TipoObservacao.CAMERA, ocorridaEm, latitude, longitude);
        this.estacaoId = estacaoId;
        this.urlVideo = urlVideo;
    }

    /** @return UUID da estação que gravou */
    public String getEstacaoId() {
        return estacaoId;
    }

    /** @param estacaoId UUID da estação que gravou */
    public void setEstacaoId(String estacaoId) {
        this.estacaoId = estacaoId;
    }

    /** @return endereço do vídeo */
    public String getUrlVideo() {
        return urlVideo;
    }

    /** @param urlVideo endereço http ou https do vídeo */
    public void setUrlVideo(String urlVideo) {
        this.urlVideo = urlVideo;
    }

    /** @return número de quadros com o fenômeno, ou nulo */
    public Integer getQuadros() {
        return quadros;
    }

    /** @param quadros número de quadros, maior que zero (opcional) */
    public void setQuadros(Integer quadros) {
        this.quadros = quadros;
    }

    /** @return quadros por segundo, ou nulo */
    public Double getFps() {
        return fps;
    }

    /** @param fps quadros por segundo, maior que zero (opcional) */
    public void setFps(Double fps) {
        this.fps = fps;
    }
}
