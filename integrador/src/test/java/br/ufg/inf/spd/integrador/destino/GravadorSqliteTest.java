package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.Repositorio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Teste decisivo da gravação no SQLite: o integrador, pelo mapeamento ORMLite do desktop, tem de
 * gravar a mesma linha que o desktop gravaria, com a versão e as datas da origem, e o desktop tem
 * de continuar alterando o que o integrador gravou.
 *
 * <p>Usa um arquivo de verdade numa pasta temporária, com o esquema criado por
 * {@link EsquemaDominio}, e lê as linhas por uma conexão JDBC separada, como outro processo
 * faria.</p>
 */
@DisplayName("Gravação no SQLite com o mapeamento do desktop (teste decisivo)")
class GravadorSqliteTest {

    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12.250Z");
    private static final Instant CRIADO = Instant.parse("2026-12-01T10:00:00.123Z");

    @TempDir
    Path pasta;

    private Path arquivo;
    private BancoDeDados banco;
    private GravadorSqlite gravador;

    @BeforeEach
    void abrir() {
        arquivo = pasta.resolve("spd-desktop.db");
        banco = BancoDeDados.emArquivo(arquivo);
        EsquemaDominio.inicializar(banco);
        gravador = new GravadorSqlite(banco);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    /** Lê a linha como outro processo leria, com o tipo que o SQLite guardou em cada coluna. */
    private Map<String, Object> linha(String tabela, String id) throws SQLException {
        try (Connection conexao = DriverManager.getConnection("jdbc:sqlite:" + arquivo);
             PreparedStatement consulta = conexao.prepareStatement("SELECT * FROM " + tabela + " WHERE id = ?")) {
            consulta.setString(1, id);
            try (ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) {
                    return null;
                }
                ResultSetMetaData colunas = resultado.getMetaData();
                Map<String, Object> valores = new LinkedHashMap<>();
                for (int i = 1; i <= colunas.getColumnCount(); i++) {
                    valores.put(colunas.getColumnName(i), resultado.getObject(i));
                }
                return valores;
            }
        }
    }

    /** Grava pelo integrador com a versão e as datas que a entidade já tem. */
    private boolean regravar(EntidadeBase entidade) throws SQLException {
        return gravador.gravarSeMaisNovo(entidade, entidade.getVersao(), entidade.getCriadoEm(),
                entidade.getAtualizadoEm());
    }

    private static SQLiteErrorCode codigo(Throwable erro) {
        for (Throwable atual = erro; atual != null; atual = atual.getCause()) {
            if (atual instanceof SQLiteException sqlite) {
                return sqlite.getResultCode();
            }
        }
        return null;
    }

    private static Estacao estacao(String codigo) {
        Estacao estacao = new Estacao(codigo, "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY);
        estacao.setAltitudeM(749.0);
        estacao.setAtiva(false);
        return estacao;
    }

    private static Observacao camera(Estacao estacao) {
        Observacao camera = Observacao.camera(MOMENTO, -15.8, -47.9, estacao,
                "https://videos.exemplo.org/bolido.mp4");
        camera.setDescricao("Rastro verde de norte para sul");
        camera.setQuadros(240);
        camera.setFps(29.97);
        return camera;
    }

    @Test
    @DisplayName("pesquisador: mesma linha do desktop, versão exata, e o desktop segue dela")
    void pesquisadorComVersaoExata() throws SQLException {
        Repositorio<Pesquisador> pesquisadores = banco.repositorio(Pesquisador.class);
        Pesquisador doDesktop = pesquisadores.inserir(
                new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        String id = doDesktop.getId();
        Map<String, Object> esperado = linha("pesquisador", id);
        pesquisadores.remover(id);

        assertThat(regravar(doDesktop)).isTrue();
        assertThat(linha("pesquisador", id)).isEqualTo(esperado);

        Instant atualizadoEm = CRIADO.plusSeconds(60);
        assertThat(gravador.gravarSeMaisNovo(doDesktop, 7, CRIADO, atualizadoEm)).isTrue();
        Pesquisador lido = pesquisadores.obter(id);
        assertThat(lido.getVersao()).isEqualTo(7);
        assertThat(lido.getCriadoEm()).isEqualTo(CRIADO);
        assertThat(lido.getAtualizadoEm()).isEqualTo(atualizadoEm);
        assertThat(lido.getEmail()).isEqualTo("ana@ufg.br");

        lido.setInstituicao("UnB");
        assertThat(pesquisadores.atualizar(lido).getVersao()).isEqualTo(8);
        assertThat(linha("pesquisador", id)).containsEntry("versao", 8).containsEntry("instituicao", "UnB");
    }

    @Test
    @DisplayName("estação: o booleano e o Double anulável saem na mesma linha do desktop")
    void estacaoIgualAoDesktop() throws SQLException {
        Repositorio<Estacao> estacoes = banco.repositorio(Estacao.class);
        Estacao doDesktop = estacoes.inserir(estacao("GO-01"));
        String id = doDesktop.getId();
        Map<String, Object> esperado = linha("estacao", id);
        estacoes.remover(id);

        assertThat(regravar(doDesktop)).isTrue();

        assertThat(linha("estacao", id)).isEqualTo(esperado);
        Estacao lida = estacoes.obter(id);
        assertThat(lida.isAtiva()).isFalse();
        assertThat(lida.getAltitudeM()).isEqualTo(749.0);
    }

    @Test
    @DisplayName("observação de câmera: a chave estrangeira sai como o id da estação, igual ao desktop")
    void observacaoCameraIgualAoDesktop() throws SQLException {
        Estacao estacao = banco.repositorio(Estacao.class).inserir(estacao("GO-01"));
        Repositorio<Observacao> observacoes = banco.repositorio(Observacao.class);
        Observacao doDesktop = observacoes.inserir(camera(estacao));
        String id = doDesktop.getId();
        Map<String, Object> esperado = linha("observacao", id);
        observacoes.remover(id);

        assertThat(regravar(doDesktop)).isTrue();

        assertThat(linha("observacao", id)).isEqualTo(esperado).containsEntry("estacao_id", estacao.getId());
        Observacao lida = observacoes.obter(id);
        assertThat(lida.getEstacao().getId()).isEqualTo(estacao.getId());
        assertThat(lida.getQuadros()).isEqualTo(240);
    }

    @Test
    @DisplayName("observação antes da estação falha com FOREIGNKEY e passa depois que a estação chega")
    void chaveEstrangeiraForaDeOrdem() throws SQLException {
        Estacao estacao = estacao("GO-01");
        estacao.setId(UUID.randomUUID().toString());
        Observacao observacao = camera(estacao);
        observacao.setId(UUID.randomUUID().toString());

        SQLException erro = catchThrowableOfType(SQLException.class,
                () -> gravador.gravarSeMaisNovo(observacao, 1, CRIADO, CRIADO));

        assertThat(codigo(erro)).isEqualTo(SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY);
        assertThat(linha("observacao", observacao.getId())).isNull();

        assertThat(gravador.gravarSeMaisNovo(estacao, 1, CRIADO, CRIADO)).isTrue();
        assertThat(gravador.gravarSeMaisNovo(observacao, 1, CRIADO, CRIADO)).isTrue();
    }

    @Test
    @DisplayName("e-mail de outra linha falha com UNIQUE, que não adianta tentar de novo")
    void unicoDeOutraLinha() throws SQLException {
        banco.repositorio(Pesquisador.class).inserir(new Pesquisador("Ana", "ana@ufg.br", "UFG",
                AreaDePesquisa.METEOROS));
        Pesquisador outro = new Pesquisador("Ana B.", "ana@ufg.br", "UnB", AreaDePesquisa.ATMOSFERA);
        outro.setId(UUID.randomUUID().toString());

        SQLException erro = catchThrowableOfType(SQLException.class,
                () -> gravador.gravarSeMaisNovo(outro, 1, CRIADO, CRIADO));

        assertThat(codigo(erro)).isEqualTo(SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE);
    }

    @Test
    @DisplayName("só grava chave igual ou mais nova: a versão vem antes da data, e no empate aplica")
    void regraDaVersao() throws SQLException {
        Pesquisador origem = new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS);
        String id = UUID.randomUUID().toString();
        origem.setId(id);
        assertThat(gravador.gravarSeMaisNovo(origem, 3, CRIADO, CRIADO.plusSeconds(10))).as("linha nova").isTrue();

        origem.setNome("empate total");
        assertThat(gravador.gravarSeMaisNovo(origem, 3, CRIADO, CRIADO.plusSeconds(10))).as("empate").isTrue();
        assertThat(linha("pesquisador", id)).containsEntry("nome", "empate total");

        origem.setNome("versão menor, data maior");
        assertThat(gravador.gravarSeMaisNovo(origem, 2, CRIADO, CRIADO.plusSeconds(99))).isFalse();

        origem.setNome("mesma versão, data menor");
        assertThat(gravador.gravarSeMaisNovo(origem, 3, CRIADO, CRIADO.plusSeconds(5))).isFalse();
        assertThat(linha("pesquisador", id)).containsEntry("nome", "empate total");

        origem.setNome("versão maior, data menor");
        assertThat(gravador.gravarSeMaisNovo(origem, 4, CRIADO, CRIADO.plusSeconds(1))).isTrue();
        assertThat(linha("pesquisador", id))
                .containsEntry("versao", 4)
                .containsEntry("nome", "versão maior, data menor")
                .containsEntry("atualizado_em", "2026-12-01T10:00:01.123Z");
    }
}
