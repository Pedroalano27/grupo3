package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Laudo;
import br.ufg.inf.spd.desktop.modelo.Participacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao.DadosLaudo;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao.Membro;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.sqlite.SQLiteErrorCode;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao.ANALISTA;
import static br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao.LIDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/** Agregado Investigação no SQLite: equipe por diferença, troca de líder e transação. */
@DisplayName("ServicoInvestigacao do desktop (SQLite em memória)")
class ServicoInvestigacaoTest {

    private static final Instant MOMENTO = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant AGORA = Instant.parse("2026-12-04T12:00:00.123Z");

    private BancoDeDados banco;
    private ServicoInvestigacao servico;
    private Evento evento;
    private Pesquisador ana;
    private Pesquisador rui;
    private Pesquisador bia;

    @BeforeEach
    void abrir() {
        banco = BancoDeDados.emMemoria();
        EsquemaDominio.inicializar(banco);
        servico = new ServicoInvestigacao(banco, Clock.fixed(AGORA, ZoneOffset.UTC));
        evento = new ServicoEvento(banco).salvar(new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, MOMENTO));
        ServicoPesquisador pesquisadores = new ServicoPesquisador(banco);
        ana = pesquisadores.salvar(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        rui = pesquisadores.salvar(new Pesquisador("Rui", "rui@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        bia = pesquisadores.salvar(new Pesquisador("Bia", "bia@ufg.br", "UFG", AreaDePesquisa.METEOROS));
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    private Investigacao criar(List<Membro> equipe, DadosLaudo laudo) {
        return servico.salvar(new Investigacao("Bólido de 30/11", evento, MOMENTO), equipe, laudo, new Validacao());
    }

    private Map<String, Participacao> equipePorPesquisador(String investigacaoId) {
        return servico.equipe(investigacaoId).stream()
                .collect(Collectors.toMap(p -> p.getPesquisador().getId(), p -> p));
    }

    @Test
    @DisplayName("cria investigação, equipe e laudo juntos; o laudo sem data recebe o instante atual")
    void criarAgregado() {
        Investigacao criada = criar(List.of(new Membro(ana.getId(), LIDER), new Membro(rui.getId(), ANALISTA)),
                new DadosLaudo("Bólido confirmado", ClassificacaoEvento.BOLIDO, 0.9, null));

        assertThat(servico.equipe(criada.getId())).extracting(Participacao::getPapel).containsExactly(LIDER, ANALISTA);
        Laudo laudo = servico.laudo(criada.getId()).orElseThrow();
        assertThat(laudo.getEmitidoEm()).isEqualTo(AGORA);
        assertThat(servico.liderPorInvestigacao()).containsEntry(criada.getId(), ana.getId());
        assertThat(servico.investigacoesComLaudo()).containsExactly(criada.getId());
    }

    @Test
    @DisplayName("sem líder, com dois líderes ou com pesquisador repetido: recusado no campo equipe")
    void regrasDaEquipe() {
        for (List<Membro> equipe : List.of(
                List.of(new Membro(ana.getId(), ANALISTA)),
                List.of(new Membro(ana.getId(), LIDER), new Membro(rui.getId(), LIDER)),
                List.of(new Membro(ana.getId(), LIDER), new Membro(ana.getId(), ANALISTA)))) {
            ValidacaoException erro = (ValidacaoException) catchThrowable(() -> criar(equipe, null));
            assertThat(erro.getErros()).containsKey("equipe");
        }
        assertThat(servico.listar()).isEmpty();
    }

    @Test
    @DisplayName("troca de líder num único salvar: rebaixa antes de promover e mantém os UUIDs das linhas")
    void trocaDeLider() {
        Investigacao investigacao = criar(List.of(new Membro(ana.getId(), LIDER), new Membro(rui.getId(), ANALISTA)),
                null);
        Map<String, Participacao> antes = equipePorPesquisador(investigacao.getId());
        long versaoAntes = investigacao.getVersao();

        Investigacao aberta = servico.abrirParaEdicao(investigacao.getId(), versaoAntes);
        servico.salvar(aberta, List.of(new Membro(ana.getId(), ANALISTA), new Membro(rui.getId(), LIDER),
                new Membro(bia.getId(), ANALISTA)), null, new Validacao());

        Map<String, Participacao> depois = equipePorPesquisador(investigacao.getId());
        assertThat(depois.get(rui.getId()).getPapel()).isEqualTo(LIDER);
        assertThat(depois.get(ana.getId()).getPapel()).isEqualTo(ANALISTA);
        assertThat(depois.get(ana.getId()).getId()).isEqualTo(antes.get(ana.getId()).getId());
        assertThat(depois.get(rui.getId()).getId()).isEqualTo(antes.get(rui.getId()).getId());
        assertThat(depois).containsKey(bia.getId());
        assertThat(servico.abrirParaEdicao(investigacao.getId(), versaoAntes + 1).getVersao())
                .as("a raiz sobe de versão mesmo quando só a equipe muda").isEqualTo(versaoAntes + 1);
    }

    @Test
    @DisplayName("promover sem rebaixar antes esbarra no índice único parcial: \"a investigação já tem um líder\"")
    void indiceParcialDoLider() {
        Investigacao investigacao = criar(List.of(new Membro(ana.getId(), LIDER)), null);

        Throwable erro = catchThrowable(() -> banco.repositorio(Participacao.class)
                .inserir(new Participacao(investigacao, rui, LIDER)));

        assertThat(TradutorDeErros.codigoSqlite(erro)).isEqualTo(SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE);
        assertThat(TradutorDeErros.traduzir(erro)).isEqualTo("A investigação já tem um líder.");
    }

    @Test
    @DisplayName("remover membro e laudo; o laudo atualizado mantém o id e a data")
    void removerMembroELaudo() {
        Investigacao investigacao = criar(List.of(new Membro(ana.getId(), LIDER), new Membro(rui.getId(), ANALISTA)),
                new DadosLaudo("Bólido", ClassificacaoEvento.BOLIDO, 0.7, null));
        Laudo primeiro = servico.laudo(investigacao.getId()).orElseThrow();

        Investigacao aberta = servico.abrirParaEdicao(investigacao.getId(), investigacao.getVersao());
        servico.salvar(aberta, List.of(new Membro(ana.getId(), LIDER)),
                new DadosLaudo("Reentrada", ClassificacaoEvento.REENTRADA, 0.95, null), new Validacao());
        Laudo segundo = servico.laudo(investigacao.getId()).orElseThrow();
        assertThat(segundo.getId()).isEqualTo(primeiro.getId());
        assertThat(segundo.getEmitidoEm()).isEqualTo(primeiro.getEmitidoEm());
        assertThat(segundo.getClassificacaoFinal()).isEqualTo(ClassificacaoEvento.REENTRADA);
        assertThat(servico.equipe(investigacao.getId())).hasSize(1);

        aberta = servico.abrirParaEdicao(investigacao.getId(), aberta.getVersao());
        servico.salvar(aberta, List.of(new Membro(ana.getId(), LIDER)), null, new Validacao());
        assertThat(servico.laudo(investigacao.getId())).isEmpty();
    }

    @Test
    @DisplayName("falha no laudo dentro da transação desfaz tudo: equipe e versão da raiz como antes")
    void tudoOuNada() throws SQLException {
        Investigacao investigacao = criar(List.of(new Membro(ana.getId(), LIDER)), null);
        banco.repositorio(Laudo.class).dao().executeRaw(
                "CREATE TRIGGER falha_laudo BEFORE INSERT ON laudo BEGIN SELECT RAISE(ABORT, 'falha simulada'); END");

        Investigacao aberta = servico.abrirParaEdicao(investigacao.getId(), investigacao.getVersao());
        assertThatThrownBy(() -> servico.salvar(aberta,
                List.of(new Membro(rui.getId(), LIDER), new Membro(ana.getId(), ANALISTA)),
                new DadosLaudo("Bólido", ClassificacaoEvento.BOLIDO, 0.8, null), new Validacao()))
                .isInstanceOf(RuntimeException.class);

        assertThat(equipePorPesquisador(investigacao.getId())).containsOnlyKeys(ana.getId());
        assertThat(servico.equipe(investigacao.getId()).get(0).getPapel()).isEqualTo(LIDER);
        assertThat(servico.abrirParaEdicao(investigacao.getId(), investigacao.getVersao()))
                .as("a versão no banco não mudou").isNotNull();
        assertThat(servico.laudo(investigacao.getId())).isEmpty();
    }

    @Test
    @DisplayName("excluir a investigação leva a equipe e o laudo (ON DELETE CASCADE)")
    void excluirEmCascata() {
        Investigacao investigacao = criar(List.of(new Membro(ana.getId(), LIDER)),
                new DadosLaudo("Bólido", ClassificacaoEvento.BOLIDO, 0.8, null));

        servico.excluir(investigacao.getId());

        assertThat(banco.repositorio(Participacao.class).contar()).isZero();
        assertThat(banco.repositorio(Laudo.class).contar()).isZero();
        assertThatCode(() -> new ServicoPesquisador(banco).excluir(ana.getId()))
                .as("sem a equipe, a pesquisadora pode ser excluída").doesNotThrowAnyException();
    }
}
