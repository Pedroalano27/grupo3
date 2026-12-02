package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.Normalizacao;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.InstantPersister;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

import java.time.Instant;

/**
 * Fenômeno real no céu, identificado a partir de várias observações.
 *
 * <p>Tabela {@code evento}. O código (por exemplo {@code AT-2026-0001}) é digitado pelo
 * pesquisador, único e gravado em maiúsculas: se cada banco gerasse o próprio código, os dois
 * colidiriam na sincronização. Restrições verificadas pelo próprio SQLite:</p>
 * <ul>
 *   <li>{@code fim} é opcional, mas, se existir, não pode ser anterior a {@code inicio}. A
 *       comparação funciona no texto porque o {@link InstantPersister} grava as datas num
 *       formato fixo, em que a ordem do texto é a ordem do tempo;</li>
 *   <li>a posição estimada tem as duas coordenadas ou nenhuma, cada uma na sua faixa.</li>
 * </ul>
 *
 * <p>Um evento agrupa várias {@link Observacao observações} e pode ser estudado em várias
 * {@link Investigacao investigações} (duas relações 1:N).</p>
 */
@DatabaseTable(tableName = "evento")
public class Evento extends EntidadeBase {

    /** Coluna do código, para consultas. */
    public static final String COLUNA_CODIGO = "codigo";

    /** Coluna do status, para consultas. */
    public static final String COLUNA_STATUS = "status";

    /** Coluna do início, para consultas por período. */
    public static final String COLUNA_INICIO = "inicio";

    @DatabaseField(columnName = COLUNA_CODIGO, canBeNull = false, unique = true)
    private String codigo;

    @DatabaseField(canBeNull = false)
    private ClassificacaoEvento classificacao;

    @DatabaseField(columnName = COLUNA_STATUS, canBeNull = false)
    private StatusEvento status = StatusEvento.ABERTO;

    @DatabaseField(columnName = COLUNA_INICIO, canBeNull = false, persisterClass = InstantPersister.class)
    private Instant inicio;

    @DatabaseField(persisterClass = InstantPersister.class,
            columnDefinition = "VARCHAR(24) CHECK (fim IS NULL OR fim >= inicio)")
    private Instant fim;

    @DatabaseField(columnName = "latitude_estimada",
            columnDefinition = "REAL CHECK (latitude_estimada IS NULL OR latitude_estimada BETWEEN -90 AND 90)")
    private Double latitudeEstimada;

    @DatabaseField(columnName = "longitude_estimada",
            columnDefinition = "REAL CHECK ((longitude_estimada IS NULL OR longitude_estimada BETWEEN -180 AND 180)"
                    + " AND ((latitude_estimada IS NULL) = (longitude_estimada IS NULL)))")
    private Double longitudeEstimada;

    @DatabaseField(columnName = "magnitude_pico")
    private Double magnitudePico;

    /** Construtor exigido pelo ORMLite e usado pelas telas. */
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

    /** @return instante de fim, ou nulo se ainda não definido */
    public Instant getFim() {
        return fim;
    }

    /** @param fim instante de fim (opcional; não pode ser anterior ao início) */
    public void setFim(Instant fim) {
        this.fim = fim;
    }

    /** @return latitude estimada, ou nulo enquanto não houver triangulação */
    public Double getLatitudeEstimada() {
        return latitudeEstimada;
    }

    /** @param latitudeEstimada latitude estimada (junto com a longitude, ou nenhuma) */
    public void setLatitudeEstimada(Double latitudeEstimada) {
        this.latitudeEstimada = latitudeEstimada;
    }

    /** @return longitude estimada, ou nulo enquanto não houver triangulação */
    public Double getLongitudeEstimada() {
        return longitudeEstimada;
    }

    /** @param longitudeEstimada longitude estimada (junto com a latitude, ou nenhuma) */
    public void setLongitudeEstimada(Double longitudeEstimada) {
        this.longitudeEstimada = longitudeEstimada;
    }

    /** @return magnitude aparente de pico (menor = mais brilhante), ou nulo */
    public Double getMagnitudePico() {
        return magnitudePico;
    }

    /** @param magnitudePico magnitude aparente de pico (opcional) */
    public void setMagnitudePico(Double magnitudePico) {
        this.magnitudePico = magnitudePico;
    }
}
