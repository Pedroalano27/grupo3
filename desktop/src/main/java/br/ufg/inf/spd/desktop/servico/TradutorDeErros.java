package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.desktop.persistencia.ConflitoDeVersaoException;
import br.ufg.inf.spd.desktop.persistencia.EntidadeNaoEncontradaException;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduz as exceções da gravação em mensagens para o usuário.
 *
 * <p>Para os erros do SQLite, a categoria vem do código de resultado
 * ({@link SQLiteErrorCode}), não do texto; o texto só serve para dizer qual restrição falhou
 * (por exemplo {@code pesquisador.email}).</p>
 */
public final class TradutorDeErros {

    private static final Pattern DETALHE = Pattern.compile("constraint failed: ([^)\\]]+)");

    /** Mensagem por restrição única, como o SQLite a descreve. */
    private static final Map<String, String> UNICAS = Map.of(
            "pesquisador.email", "Já existe um pesquisador com este e-mail.",
            "estacao.codigo", "Já existe uma estação com este código.",
            "evento.codigo", "Já existe um evento com este código.",
            "participacao.investigacao_id", "A investigação já tem um líder.",
            "participacao.investigacao_id, participacao.pesquisador_id", "O pesquisador já está na equipe.",
            "laudo.investigacao_id", "A investigação já tem laudo.");

    private TradutorDeErros() {
    }

    /**
     * Mensagem para o usuário.
     *
     * @param erro exceção da gravação
     * @return texto em português
     */
    public static String traduzir(Throwable erro) {
        if (erro instanceof ValidacaoException) {
            return "Corrija os campos destacados.";
        }
        if (erro instanceof EmUsoException) {
            return erro.getMessage();
        }
        if (erro instanceof ConflitoDeVersaoException) {
            return "Este registro foi alterado em outro lugar depois que você o abriu. "
                    + "A tela foi recarregada; refaça a alteração.";
        }
        if (erro instanceof EntidadeNaoEncontradaException) {
            return "O registro não existe mais. A lista foi recarregada.";
        }
        SQLiteException sqlite = causaSqlite(erro);
        if (sqlite != null) {
            return traduzirSqlite(sqlite);
        }
        return "Erro inesperado: " + erro.getMessage();
    }

    /**
     * Código de resultado do SQLite na cadeia de causas.
     *
     * @param erro exceção
     * @return o código, ou {@code null} se não veio do SQLite
     */
    public static SQLiteErrorCode codigoSqlite(Throwable erro) {
        SQLiteException sqlite = causaSqlite(erro);
        return sqlite == null ? null : sqlite.getResultCode();
    }

    /**
     * Diz se o erro é uma violação de chave estrangeira.
     *
     * <p>O SQLite implementa {@code ON DELETE RESTRICT} como um gatilho interno com
     * {@code RAISE}; nesse caso o código é {@code SQLITE_CONSTRAINT_TRIGGER} e a mensagem é
     * "FOREIGN KEY constraint failed". As demais violações (inserção ou atualização que aponta
     * para um registro inexistente) vêm como {@code SQLITE_CONSTRAINT_FOREIGNKEY}.</p>
     *
     * @param erro exceção
     * @return {@code true} se alguma chave estrangeira recusou a operação
     */
    public static boolean chaveEstrangeira(Throwable erro) {
        SQLiteException sqlite = causaSqlite(erro);
        return sqlite != null && chaveEstrangeira(sqlite);
    }

    private static boolean chaveEstrangeira(SQLiteException e) {
        return e.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY
                || (e.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_TRIGGER
                        && e.getMessage() != null && e.getMessage().contains("FOREIGN KEY constraint failed"));
    }

    private static String traduzirSqlite(SQLiteException e) {
        if (chaveEstrangeira(e)) {
            return "O banco recusou a operação: há registros ligados a este, ou ele aponta para um registro "
                    + "que não existe.";
        }
        String detalhe = detalhe(e.getMessage());
        return switch (e.getResultCode()) {
            case SQLITE_CONSTRAINT_UNIQUE, SQLITE_CONSTRAINT_PRIMARYKEY ->
                    UNICAS.getOrDefault(detalhe, "Já existe um registro com este valor (" + detalhe + ").");
            case SQLITE_CONSTRAINT_CHECK -> "Valor fora das regras do banco (" + detalhe + ").";
            case SQLITE_CONSTRAINT_NOTNULL -> "Campo obrigatório vazio (" + detalhe + ").";
            case SQLITE_BUSY, SQLITE_BUSY_SNAPSHOT, SQLITE_BUSY_RECOVERY, SQLITE_LOCKED ->
                    "O banco está ocupado por outro processo. Tente de novo.";
            default -> "Erro do banco: " + e.getMessage();
        };
    }

    private static String detalhe(String mensagem) {
        if (mensagem == null) {
            return "";
        }
        Matcher m = DETALHE.matcher(mensagem);
        return m.find() ? m.group(1).strip() : mensagem;
    }

    private static SQLiteException causaSqlite(Throwable erro) {
        Throwable atual = erro;
        int profundidade = 0;
        while (atual != null && profundidade++ < 20) {
            if (atual instanceof SQLiteException sqlite) {
                return sqlite;
            }
            atual = atual.getCause();
        }
        return null;
    }
}
