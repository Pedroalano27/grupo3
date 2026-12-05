package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.comum.dominio.TipoObservacao;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.InstantPersister;
import com.j256.ormlite.field.DataType;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

import java.time.Instant;
import java.util.Objects;

/**
 * Relato de um fenômeno: visual (uma pessoa viu) ou de câmera (uma estação gravou).
 *
 * <p><b>Herança em tabela única.</b> O ORMLite não mapeia herança para uma tabela só, então
 * os dois tipos ficam nesta classe, na tabela {@code observacao}, distinguidos pela coluna
 * {@code tipo} (o "discriminador"). As colunas de um tipo ficam nulas no outro, e um
 * {@code CHECK} no SQLite garante a combinação certa:</p>
 * <ul>
 *   <li>{@code VISUAL}: exige {@code observador}; proíbe estação, vídeo, quadros e fps;</li>
 *   <li>{@code CAMERA}: exige estação e vídeo; proíbe observador, magnitude, cor e duração.</li>
 * </ul>
 * <p>Na API, o MongoDB guarda os dois tipos na mesma coleção, cada documento só com os seus
 * campos, e o Java usa duas subclasses. Essa diferença é um dos pontos do relatório
 * (descasamento objeto-relacional).</p>
 *
 * <p>Relações: N:1 opcional com {@link Evento} (a observação pode ainda não ter sido
 * agrupada) e N:1 com {@link Estacao} só no tipo câmera. As duas usam
 * {@code ON DELETE RESTRICT}. Use as fábricas {@link #visual} e {@link #camera} para criar.</p>
 */
@DatabaseTable(tableName = "observacao")
public class Observacao extends EntidadeBase {

    /** Coluna do discriminador. */
    public static final String COLUNA_TIPO = "tipo";

    /** Coluna do instante, para consultas por período. */
    public static final String COLUNA_OCORRIDA_EM = "ocorrida_em";

    /** Coluna da chave estrangeira do evento. */
    public static final String COLUNA_EVENTO = "evento_id";

    /** Coluna da chave estrangeira da estação. */
    public static final String COLUNA_ESTACAO = "estacao_id";

    @DatabaseField(columnName = COLUNA_TIPO, columnDefinition = "VARCHAR(10) NOT NULL CHECK ("
            + "(tipo = 'VISUAL' AND observador IS NOT NULL AND estacao_id IS NULL AND url_video IS NULL"
            + " AND quadros IS NULL AND fps IS NULL)"
            + " OR (tipo = 'CAMERA' AND estacao_id IS NOT NULL AND url_video IS NOT NULL AND observador IS NULL"
            + " AND magnitude_estimada IS NULL AND cor IS NULL AND duracao_segundos IS NULL))")
    private TipoObservacao tipo;

    @DatabaseField(columnName = COLUNA_OCORRIDA_EM, canBeNull = false, persisterClass = InstantPersister.class)
    private Instant ocorridaEm;

    @DatabaseField(columnDefinition = "REAL NOT NULL CHECK (latitude BETWEEN -90 AND 90)")
    private double latitude;

    @DatabaseField(columnDefinition = "REAL NOT NULL CHECK (longitude BETWEEN -180 AND 180)")
    private double longitude;

    @DatabaseField(dataType = DataType.LONG_STRING)
    private String descricao;

    @DatabaseField(foreign = true, columnName = COLUNA_EVENTO,
            columnDefinition = "VARCHAR(36) REFERENCES evento(id) ON DELETE RESTRICT")
    private Evento evento;

    // --- só VISUAL ---

    @DatabaseField
    private String observador;

    @DatabaseField(columnName = "magnitude_estimada")
    private Double magnitudeEstimada;

    @DatabaseField
    private String cor;

    @DatabaseField(columnName = "duracao_segundos",
            columnDefinition = "REAL CHECK (duracao_segundos IS NULL OR duracao_segundos > 0)")
    private Double duracaoSegundos;

    // --- só CAMERA ---

    @DatabaseField(foreign = true, columnName = COLUNA_ESTACAO,
            columnDefinition = "VARCHAR(36) REFERENCES estacao(id) ON DELETE RESTRICT")
    private Estacao estacao;

    @DatabaseField(columnName = "url_video", columnDefinition = "VARCHAR(500) CHECK (url_video IS NULL"
            + " OR url_video LIKE 'http://%' OR url_video LIKE 'https://%')")
    private String urlVideo;

    @DatabaseField(columnDefinition = "INTEGER CHECK (quadros IS NULL OR quadros > 0)")
    private Integer quadros;

    @DatabaseField(columnDefinition = "REAL CHECK (fps IS NULL OR fps > 0)")
    private Double fps;

    /** Construtor exigido pelo ORMLite. Prefira {@link #visual} e {@link #camera}. */
    public Observacao() {
    }

    /**
     * Cria uma observação visual.
     *
     * @param ocorridaEm instante do avistamento
     * @param latitude   latitude do observador, de -90 a 90
     * @param longitude  longitude do observador, de -180 a 180
     * @param observador apelido público de quem viu (sem dados pessoais: ver LGPD na Seção 4)
     * @return a observação, ainda não gravada
     */
    public static Observacao visual(Instant ocorridaEm, double latitude, double longitude, String observador) {
        Observacao observacao = base(TipoObservacao.VISUAL, ocorridaEm, latitude, longitude);
        observacao.observador = Objects.requireNonNull(observador, "observador");
        return observacao;
    }

    /**
     * Cria uma observação de câmera.
     *
     * @param ocorridaEm instante da gravação
     * @param latitude   latitude da estação
     * @param longitude  longitude da estação
     * @param estacao    estação que gravou
     * @param urlVideo   endereço http ou https do vídeo
     * @return a observação, ainda não gravada
     */
    public static Observacao camera(Instant ocorridaEm, double latitude, double longitude,
                                    Estacao estacao, String urlVideo) {
        Observacao observacao = base(TipoObservacao.CAMERA, ocorridaEm, latitude, longitude);
        observacao.estacao = Objects.requireNonNull(estacao, "estacao");
        observacao.urlVideo = Objects.requireNonNull(urlVideo, "urlVideo");
        return observacao;
    }

    /**
     * Observação vazia de um tipo, para a tela que preenche os campos depois. O tipo não muda
     * mais; os campos obrigatórios do tipo são conferidos na gravação pelo serviço e pelo
     * {@code CHECK} da tabela.
     *
     * @param tipo tipo da observação
     * @return observação sem os demais campos
     */
    public static Observacao doTipo(TipoObservacao tipo) {
        Observacao observacao = new Observacao();
        observacao.tipo = Objects.requireNonNull(tipo, "tipo");
        return observacao;
    }

    private static Observacao base(TipoObservacao tipo, Instant ocorridaEm, double latitude, double longitude) {
        Observacao observacao = new Observacao();
        observacao.tipo = tipo;
        observacao.ocorridaEm = Objects.requireNonNull(ocorridaEm, "ocorridaEm");
        observacao.latitude = latitude;
        observacao.longitude = longitude;
        return observacao;
    }

    /** @return tipo da observação (discriminador) */
    public TipoObservacao getTipo() {
        return tipo;
    }

    /** @return se é uma observação visual */
    public boolean isVisual() {
        return tipo == TipoObservacao.VISUAL;
    }

    /** @return se é uma observação de câmera */
    public boolean isCamera() {
        return tipo == TipoObservacao.CAMERA;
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
    public double getLatitude() {
        return latitude;
    }

    /** @param latitude latitude em graus, de -90 a 90 */
    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    /** @return longitude em graus */
    public double getLongitude() {
        return longitude;
    }

    /** @param longitude longitude em graus, de -180 a 180 */
    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    /** @return descrição livre, ou nulo */
    public String getDescricao() {
        return descricao;
    }

    /** @param descricao descrição livre (opcional) */
    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    /** @return evento a que a observação foi associada, ou nulo (só o id vem preenchido) */
    public Evento getEvento() {
        return evento;
    }

    /** @param evento evento a que a observação pertence (opcional) */
    public void setEvento(Evento evento) {
        this.evento = evento;
    }

    /** @return apelido de quem viu (só VISUAL) */
    public String getObservador() {
        return observador;
    }

    /** @param observador apelido público de quem viu (só VISUAL) */
    public void setObservador(String observador) {
        this.observador = observador;
    }

    /** @return magnitude estimada pelo observador (só VISUAL), ou nulo */
    public Double getMagnitudeEstimada() {
        return magnitudeEstimada;
    }

    /** @param magnitudeEstimada magnitude estimada (só VISUAL, opcional) */
    public void setMagnitudeEstimada(Double magnitudeEstimada) {
        this.magnitudeEstimada = magnitudeEstimada;
    }

    /** @return cor percebida (só VISUAL), ou nulo */
    public String getCor() {
        return cor;
    }

    /** @param cor cor percebida (só VISUAL, opcional) */
    public void setCor(String cor) {
        this.cor = cor;
    }

    /** @return duração percebida em segundos (só VISUAL), ou nulo */
    public Double getDuracaoSegundos() {
        return duracaoSegundos;
    }

    /** @param duracaoSegundos duração percebida em segundos, maior que zero (só VISUAL) */
    public void setDuracaoSegundos(Double duracaoSegundos) {
        this.duracaoSegundos = duracaoSegundos;
    }

    /** @return estação que gravou (só CAMERA; só o id vem preenchido) */
    public Estacao getEstacao() {
        return estacao;
    }

    /** @param estacao estação que gravou (só CAMERA) */
    public void setEstacao(Estacao estacao) {
        this.estacao = estacao;
    }

    /** @return endereço do vídeo (só CAMERA) */
    public String getUrlVideo() {
        return urlVideo;
    }

    /** @param urlVideo endereço http ou https do vídeo (só CAMERA) */
    public void setUrlVideo(String urlVideo) {
        this.urlVideo = urlVideo;
    }

    /** @return número de quadros com o fenômeno (só CAMERA), ou nulo */
    public Integer getQuadros() {
        return quadros;
    }

    /** @param quadros número de quadros, maior que zero (só CAMERA, opcional) */
    public void setQuadros(Integer quadros) {
        this.quadros = quadros;
    }

    /** @return quadros por segundo do vídeo (só CAMERA), ou nulo */
    public Double getFps() {
        return fps;
    }

    /** @param fps quadros por segundo, maior que zero (só CAMERA, opcional) */
    public void setFps(Double fps) {
        this.fps = fps;
    }
}
