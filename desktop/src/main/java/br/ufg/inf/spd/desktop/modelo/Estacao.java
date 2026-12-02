package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.comum.dominio.Normalizacao;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/**
 * Estação automática de monitoramento do céu (câmera fixa).
 *
 * <p>Tabela {@code estacao}. O código é único e gravado em maiúsculas. Latitude e longitude
 * têm {@code CHECK} de faixa no próprio SQLite. Uma estação registra várias
 * {@link Observacao observações} do tipo câmera (1:N); enquanto houver observação dela, a
 * estação não pode ser removida ({@code ON DELETE RESTRICT}).</p>
 */
@DatabaseTable(tableName = "estacao")
public class Estacao extends EntidadeBase {

    /** Coluna do código, para consultas. */
    public static final String COLUNA_CODIGO = "codigo";

    @DatabaseField(columnName = COLUNA_CODIGO, canBeNull = false, unique = true)
    private String codigo;

    @DatabaseField(canBeNull = false)
    private String nome;

    @DatabaseField(columnDefinition = "REAL NOT NULL CHECK (latitude BETWEEN -90 AND 90)")
    private double latitude;

    @DatabaseField(columnDefinition = "REAL NOT NULL CHECK (longitude BETWEEN -180 AND 180)")
    private double longitude;

    @DatabaseField(columnName = "altitude_m")
    private Double altitudeM;

    @DatabaseField(canBeNull = false)
    private TipoEstacao tipo;

    @DatabaseField(canBeNull = false)
    private boolean ativa = true;

    /** Construtor exigido pelo ORMLite e usado pelas telas. */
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
        this.latitude = latitude;
        this.longitude = longitude;
        this.tipo = tipo;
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

    /** @return altitude em metros, ou nulo se não informada */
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
}
