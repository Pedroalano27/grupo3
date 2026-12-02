package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import br.ufg.inf.spd.desktop.persistencia.Repositorio;

import java.sql.SQLException;
import java.util.List;

/**
 * Cria o esquema do domínio no SQLite, na ordem certa, com os índices que o ORMLite não
 * expressa por anotação.
 *
 * <p><b>Por que a ordem importa.</b> O {@link BancoDeDados} cria cada tabela na primeira vez
 * que o repositório dela é pedido. O SQLite aceita criar uma tabela com
 * {@code REFERENCES evento(id)} antes de {@code evento} existir, mas recusa gravar nela
 * ({@code no such table: main.evento}). Chamando {@link #inicializar} uma vez, ao abrir o
 * banco, todas as tabelas existem antes da primeira gravação, em qualquer tela ou teste.</p>
 *
 * <p><b>Índices extras.</b> Os únicos de {@code participacao} (o par investigação-pesquisador
 * e o índice parcial de um só líder) e os índices das chaves estrangeiras e das consultas
 * por período: o SQLite, diferente de outros bancos, não indexa chaves estrangeiras
 * sozinho.</p>
 *
 * <p><b>Esquema antigo.</b> O ORMLite só cria tabelas que não existem; não altera colunas.
 * Se o modelo mudar, apague o arquivo {@code spd-desktop.db} de desenvolvimento.</p>
 */
public final class EsquemaDominio {

    /** Entidades do domínio, na ordem das dependências (quem é referenciado vem antes). */
    public static final List<Class<? extends EntidadeBase>> ENTIDADES = List.of(
            Pesquisador.class,
            Estacao.class,
            Evento.class,
            Observacao.class,
            Investigacao.class,
            Participacao.class,
            Laudo.class);

    /** Índices criados depois das tabelas. Todos usam {@code IF NOT EXISTS}. */
    static final List<String> INDICES = List.of(
            "CREATE UNIQUE INDEX IF NOT EXISTS ux_participacao_investigacao_pesquisador"
                    + " ON participacao (investigacao_id, pesquisador_id)",
            "CREATE UNIQUE INDEX IF NOT EXISTS ux_participacao_um_lider"
                    + " ON participacao (investigacao_id) WHERE papel = 'LIDER'",
            "CREATE INDEX IF NOT EXISTS ix_participacao_pesquisador ON participacao (pesquisador_id)",
            "CREATE INDEX IF NOT EXISTS ix_pesquisador_instituicao ON pesquisador (instituicao)",
            "CREATE INDEX IF NOT EXISTS ix_evento_status_inicio ON evento (status, inicio)",
            "CREATE INDEX IF NOT EXISTS ix_observacao_ocorrida_em ON observacao (ocorrida_em)",
            "CREATE INDEX IF NOT EXISTS ix_observacao_evento ON observacao (evento_id)",
            "CREATE INDEX IF NOT EXISTS ix_observacao_estacao ON observacao (estacao_id)",
            "CREATE INDEX IF NOT EXISTS ix_investigacao_evento ON investigacao (evento_id)");

    private EsquemaDominio() {
    }

    /**
     * Cria as tabelas e os índices que ainda não existirem. Pode ser chamado mais de uma vez.
     *
     * @param banco banco aberto
     * @throws PersistenciaException se o SQLite recusar algum comando
     */
    public static void inicializar(BancoDeDados banco) {
        for (Class<? extends EntidadeBase> entidade : ENTIDADES) {
            banco.repositorio(entidade);
        }
        Repositorio<Pesquisador> qualquer = banco.repositorio(Pesquisador.class);
        for (String sql : INDICES) {
            try {
                qualquer.dao().executeRaw(sql);
            } catch (SQLException e) {
                throw new PersistenciaException("não foi possível criar o índice: " + sql, e);
            }
        }
    }
}
