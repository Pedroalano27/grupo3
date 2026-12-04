package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Laudo;
import br.ufg.inf.spd.desktop.modelo.Participacao;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao;
import br.ufg.inf.spd.desktop.servico.TradutorDeErros;
import br.ufg.inf.spd.integrador.Exemplos;
import br.ufg.inf.spd.integrador.transformacao.Transformadores;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.sqlite.SQLiteErrorCode;

import java.time.Clock;
import java.util.Map;
import java.util.stream.Collectors;

import static br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao.ANALISTA;
import static br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao.LIDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/** O agregado Investigação aplicado no SQLite, com as restrições reais do esquema. */
@DisplayName("DestinoSqlite: agregado Investigação, versão e remoção")
class DestinoSqliteTest {

    private BancoDeDados banco;
    private DestinoSqlite destino;
    private ServicoInvestigacao investigacoes;

    @BeforeEach
    void abrir() {
        banco = BancoDeDados.emMemoria();
        EsquemaDominio.inicializar(banco);
        destino = new DestinoSqlite(banco, new Transformadores());
        investigacoes = new ServicoInvestigacao(banco, Clock.systemUTC());
        destino.gravar(Exemplos.ana(0, Exemplos.CRIADO));
        destino.gravar(Exemplos.rui());
        destino.gravar(Exemplos.evento());
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    private Map<String, Object> papeis() {
        return investigacoes.equipe(Exemplos.INVESTIGACAO).stream()
                .collect(Collectors.toMap(p -> p.getPesquisador().getId(), Participacao::getPapel));
    }

    @Test
    @DisplayName("troca de líder e retirada do laudo numa mensagem só, sem esbarrar no índice parcial de LÍDER")
    void trocaDeLider() {
        assertThat(destino.gravar(Exemplos.investigacao(1, Exemplos.CRIADO))).isTrue();
        assertThat(papeis()).containsEntry(Exemplos.ANA, LIDER).containsEntry(Exemplos.RUI, ANALISTA);
        assertThat(investigacoes.laudo(Exemplos.INVESTIGACAO)).isPresent();

        assertThat(destino.gravar(Exemplos.investigacaoComTrocaDeLider(2, Exemplos.ALTERADO))).isTrue();

        assertThat(papeis()).containsEntry(Exemplos.ANA, ANALISTA).containsEntry(Exemplos.RUI, LIDER);
        assertThat(investigacoes.equipe(Exemplos.INVESTIGACAO)).extracting(Participacao::getId)
                .containsExactlyInAnyOrder("part-ana", "part-rui");
        assertThat(investigacoes.laudo(Exemplos.INVESTIGACAO)).isEmpty();
        assertThat(banco.repositorio(Investigacao.class).obter(Exemplos.INVESTIGACAO).getVersao()).isEqualTo(2);
    }

    @Test
    @DisplayName("mensagem mais antiga não toca nem a raiz nem as partes")
    void mensagemAntiga() {
        destino.gravar(Exemplos.investigacaoComTrocaDeLider(2, Exemplos.ALTERADO));

        assertThat(destino.gravar(Exemplos.investigacao(1, Exemplos.CRIADO))).isFalse();

        assertThat(papeis()).containsEntry(Exemplos.RUI, LIDER);
        assertThat(investigacoes.laudo(Exemplos.INVESTIGACAO)).isEmpty();
    }

    @Test
    @DisplayName("remoção com chave antiga não remove; com a chave atual remove e leva as partes em cascata")
    void remocaoCondicional() {
        destino.gravar(Exemplos.investigacao(2, Exemplos.ALTERADO));

        assertThat(destino.remover(Raiz.INVESTIGACAO, Exemplos.investigacao(1, Exemplos.ALTERADO).chave())).isFalse();
        assertThat(banco.repositorio(Investigacao.class).existe(Exemplos.INVESTIGACAO)).isTrue();

        assertThat(destino.remover(Raiz.INVESTIGACAO, Exemplos.investigacao(2, Exemplos.ALTERADO).chave())).isTrue();
        assertThat(banco.repositorio(Investigacao.class).existe(Exemplos.INVESTIGACAO)).isFalse();
        assertThat(banco.repositorio(Participacao.class).contar()).isZero();
        assertThat(banco.repositorio(Laudo.class).contar()).isZero();
    }

    @Test
    @DisplayName("referência que ainda não chegou: o SQLite recusa com chave estrangeira e nada fica gravado")
    void referenciaQueNaoChegou() {
        Throwable erro = catchThrowable(() -> destino.gravar(Exemplos.camera()));

        assertThat(TradutorDeErros.codigoSqlite(erro)).isEqualTo(SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY);
        assertThat(TradutorDeErros.chaveEstrangeira(erro)).isTrue();
        assertThat(banco.repositorio(br.ufg.inf.spd.desktop.modelo.Observacao.class).contar()).isZero();
    }

    @Test
    @DisplayName("remover algo ainda referenciado esbarra no RESTRICT do SQLite")
    void remocaoBloqueada() {
        destino.gravar(Exemplos.estacao());
        destino.gravar(Exemplos.camera());

        Throwable erro = catchThrowable(() -> destino.remover(Raiz.ESTACAO, Exemplos.estacao().chave()));

        assertThat(TradutorDeErros.chaveEstrangeira(erro)).isTrue();
    }
}
