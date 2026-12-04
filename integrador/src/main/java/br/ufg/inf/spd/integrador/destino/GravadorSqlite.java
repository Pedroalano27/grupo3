package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import com.j256.ormlite.dao.BaseDaoImpl;
import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.field.FieldType;
import com.j256.ormlite.support.ConnectionSource;
import com.j256.ormlite.support.DatabaseConnection;
import com.j256.ormlite.table.TableInfo;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Grava entidades do desktop no SQLite (BD1) com a versão e as datas da origem.
 *
 * <p>Não passa pelo {@code Repositorio} do desktop, que geraria datas novas, conferiria a versão
 * e avisaria os ouvintes. Usa o mapeamento ORMLite da própria entidade (tabela, colunas,
 * conversões e chaves estrangeiras) para montar um único comando:</p>
 * <pre>
 * INSERT INTO "tabela" (...) VALUES (...)
 * ON CONFLICT ("id") DO UPDATE SET ... = excluded....
 * WHERE ("tabela"."versao", "tabela"."atualizado_em") &lt;= (excluded."versao", excluded."atualizado_em")
 * </pre>
 * <p>Se a linha não existe, ela é inserida. Se existe com chave ({@code versao},
 * {@code atualizado_em}) igual ou menor, é substituída; com chave maior, nada muda. A chave igual
 * é aplicada de propósito: no empate total vence o MongoDB (BD2). As datas ficam no formato fixo
 * do {@code InstantPersister}, então a comparação de texto segue a ordem do tempo.</p>
 *
 * <p>Os erros do SQLite (chave estrangeira, {@code UNIQUE}, {@code CHECK}, banco ocupado) saem
 * como {@link SQLException}, com o código do SQLite, para quem chamou decidir se tenta de
 * novo.</p>
 */
public class GravadorSqlite {

    private final BancoDeDados banco;

    /**
     * Cria o gravador.
     *
     * @param banco banco do desktop, com o esquema do domínio já criado
     */
    public GravadorSqlite(BancoDeDados banco) {
        this.banco = Objects.requireNonNull(banco, "banco");
    }

    /**
     * Grava a entidade se a chave da origem for igual ou mais nova que a da linha gravada.
     *
     * @param entidade     entidade com id e campos preenchidos; a versão e as datas dela são ignoradas
     * @param versao       versão da origem
     * @param criadoEm     data de criação da origem
     * @param atualizadoEm data da última alteração na origem
     * @param <T>          tipo da entidade
     * @return {@code true} se inseriu ou substituiu; {@code false} se a linha tinha chave maior
     * @throws SQLException se o SQLite recusar o comando
     */
    public <T extends EntidadeBase> boolean gravarSeMaisNovo(T entidade, long versao, Instant criadoEm,
                                                             Instant atualizadoEm) throws SQLException {
        Objects.requireNonNull(entidade, "entidade");
        Objects.requireNonNull(entidade.getId(), "id");
        Objects.requireNonNull(criadoEm, "criadoEm");
        Objects.requireNonNull(atualizadoEm, "atualizadoEm");

        @SuppressWarnings("unchecked")
        TableInfo<T, String> tabela = tabelaDe((Class<T>) entidade.getClass());
        List<FieldType> colunas = Arrays.stream(tabela.getFieldTypes())
                .filter(coluna -> !coluna.isForeignCollection())
                .toList();
        Object[] valores = new Object[colunas.size()];
        for (int i = 0; i < colunas.size(); i++) {
            FieldType coluna = colunas.get(i);
            valores[i] = switch (coluna.getColumnName()) {
                case EntidadeBase.COLUNA_VERSAO -> coluna.convertJavaFieldToSqlArgValue(versao);
                case EntidadeBase.COLUNA_CRIADO_EM -> coluna.convertJavaFieldToSqlArgValue(criadoEm);
                case EntidadeBase.COLUNA_ATUALIZADO_EM -> coluna.convertJavaFieldToSqlArgValue(atualizadoEm);
                // nas chaves estrangeiras, o ORMLite extrai o id do objeto referenciado
                default -> coluna.extractJavaFieldToSqlArgValue(entidade);
            };
        }

        String sql = upsert(tabela.getTableName(), colunas);
        ConnectionSource fonte = banco.connectionSource();
        DatabaseConnection conexao = fonte.getReadWriteConnection(tabela.getTableName());
        try {
            return conexao.update(sql, valores, colunas.toArray(FieldType[]::new)) > 0;
        } finally {
            fonte.releaseConnection(conexao);
        }
    }

    /**
     * Remove a linha se a chave gravada for igual ou mais antiga que a da remoção. Uma linha com
     * chave maior (alterada depois, no destino ou por outra mensagem) fica.
     *
     * @param classe       entidade da tabela
     * @param id           UUID da linha
     * @param versao       versão da origem no momento da remoção
     * @param atualizadoEm última alteração na origem antes da remoção
     * @param <T>          tipo da entidade
     * @return {@code true} se removeu; {@code false} se a linha não existia ou tinha chave maior
     * @throws SQLException se o SQLite recusar (por exemplo, uma chave estrangeira com RESTRICT)
     */
    public <T extends EntidadeBase> boolean removerSeMaisAntigo(Class<T> classe, String id, long versao,
                                                                Instant atualizadoEm) throws SQLException {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(atualizadoEm, "atualizadoEm");
        TableInfo<T, String> tabela = tabelaDe(classe);
        FieldType colunaId = tabela.getFieldTypeByColumnName(EntidadeBase.COLUNA_ID);
        FieldType colunaVersao = tabela.getFieldTypeByColumnName(EntidadeBase.COLUNA_VERSAO);
        FieldType colunaAtualizadoEm = tabela.getFieldTypeByColumnName(EntidadeBase.COLUNA_ATUALIZADO_EM);
        String nome = aspas(tabela.getTableName());
        String sql = "DELETE FROM " + nome + " WHERE " + aspas(EntidadeBase.COLUNA_ID) + " = ?"
                + " AND (" + aspas(EntidadeBase.COLUNA_VERSAO) + ", " + aspas(EntidadeBase.COLUNA_ATUALIZADO_EM) + ")"
                + " <= (?, ?)";
        Object[] valores = {
                colunaId.convertJavaFieldToSqlArgValue(id),
                colunaVersao.convertJavaFieldToSqlArgValue(versao),
                colunaAtualizadoEm.convertJavaFieldToSqlArgValue(atualizadoEm)};
        ConnectionSource fonte = banco.connectionSource();
        DatabaseConnection conexao = fonte.getReadWriteConnection(tabela.getTableName());
        try {
            return conexao.delete(sql, valores, new FieldType[]{colunaId, colunaVersao, colunaAtualizadoEm}) > 0;
        } finally {
            fonte.releaseConnection(conexao);
        }
    }

    private <T extends EntidadeBase> TableInfo<T, String> tabelaDe(Class<T> classe) {
        Dao<T, String> dao = banco.repositorio(classe).dao();
        if (dao instanceof BaseDaoImpl<T, String> base) {
            return base.getTableInfo();
        }
        throw new IllegalStateException("DAO sem metadados de tabela: " + dao.getClass().getName());
    }

    /**
     * Monta o {@code INSERT ... ON CONFLICT DO UPDATE} condicional da tabela.
     *
     * @param tabela  nome da tabela
     * @param colunas colunas na ordem dos valores
     * @return o comando SQL, com um parâmetro por coluna
     */
    static String upsert(String tabela, List<FieldType> colunas) {
        String nomes = colunas.stream().map(c -> aspas(c.getColumnName())).collect(Collectors.joining(", "));
        String parametros = colunas.stream().map(c -> "?").collect(Collectors.joining(", "));
        String atribuicoes = colunas.stream()
                .map(FieldType::getColumnName)
                .filter(nome -> !nome.equals(EntidadeBase.COLUNA_ID))
                .map(nome -> aspas(nome) + " = excluded." + aspas(nome))
                .collect(Collectors.joining(", "));
        String versao = aspas(EntidadeBase.COLUNA_VERSAO);
        String atualizadoEm = aspas(EntidadeBase.COLUNA_ATUALIZADO_EM);
        return "INSERT INTO " + aspas(tabela) + " (" + nomes + ") VALUES (" + parametros + ")"
                + " ON CONFLICT (" + aspas(EntidadeBase.COLUNA_ID) + ") DO UPDATE SET " + atribuicoes
                + " WHERE (" + aspas(tabela) + "." + versao + ", " + aspas(tabela) + "." + atualizadoEm + ")"
                + " <= (excluded." + versao + ", excluded." + atualizadoEm + ")";
    }

    private static String aspas(String nome) {
        return '"' + nome + '"';
    }
}
