package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.comum.dominio.StatusInvestigacao;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.InstantPersister;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

import java.time.Instant;

/**
 * Investigação de um {@link Evento}: a raiz do agregado formado por ela, pelas
 * {@link Participacao participações} (N:M com {@link Pesquisador}) e pelo {@link Laudo} (1:1).
 *
 * <p>Tabela {@code investigacao}. Como raiz do agregado, é a única das três que vira mensagem
 * de sincronização, levando participantes e laudo juntos (decisão D8). Por isso:</p>
 * <ul>
 *   <li>participações e laudo são apagados junto com a investigação
 *       ({@code ON DELETE CASCADE} nas tabelas deles);</li>
 *   <li>toda mudança em participação ou laudo deve também atualizar a investigação, na
 *       mesma transação, para que a versão da raiz suba;</li>
 *   <li>a regra "exatamente um LÍDER" é do agregado e é validada no serviço da investigação
 *       (o banco garante só "no máximo um", com um índice parcial).</li>
 * </ul>
 *
 * <p>Não há {@code @ForeignCollectionField} aqui de propósito: uma coleção preguiçosa do
 * ORMLite, se serializada em JSON, carregaria todos os filhos e voltaria para o pai em
 * ciclo. As participações são buscadas pelo repositório de {@link Participacao}.</p>
 */
@DatabaseTable(tableName = "investigacao")
public class Investigacao extends EntidadeBase {

    /** Coluna da chave estrangeira do evento. */
    public static final String COLUNA_EVENTO = "evento_id";

    @DatabaseField(canBeNull = false)
    private String titulo;

    @DatabaseField(foreign = true, columnName = COLUNA_EVENTO,
            columnDefinition = "VARCHAR(36) NOT NULL REFERENCES evento(id) ON DELETE RESTRICT")
    private Evento evento;

    @DatabaseField(canBeNull = false)
    private StatusInvestigacao status = StatusInvestigacao.EM_ANDAMENTO;

    @DatabaseField(columnName = "aberta_em", canBeNull = false, persisterClass = InstantPersister.class)
    private Instant abertaEm;

    /** Construtor exigido pelo ORMLite e usado pelas telas. */
    public Investigacao() {
    }

    /**
     * Cria uma investigação em andamento.
     *
     * @param titulo   título curto
     * @param evento   evento investigado
     * @param abertaEm instante de abertura
     */
    public Investigacao(String titulo, Evento evento, Instant abertaEm) {
        this.titulo = titulo;
        this.evento = evento;
        this.abertaEm = abertaEm;
    }

    /** @return título curto */
    public String getTitulo() {
        return titulo;
    }

    /** @param titulo título curto */
    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    /** @return evento investigado (só o id vem preenchido) */
    public Evento getEvento() {
        return evento;
    }

    /** @param evento evento investigado */
    public void setEvento(Evento evento) {
        this.evento = evento;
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
}
