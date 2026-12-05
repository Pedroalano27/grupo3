package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.comum.dominio.TipoObservacao;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.ConflitoDeVersaoException;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.sqlite.SQLiteErrorCode;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/** Regras de cada cadastro do desktop, com o SQLite em memória e as restrições reais. */
@DisplayName("Serviços de cadastro do desktop (SQLite em memória)")
class ServicosCadastroTest {

    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12Z");

    private BancoDeDados banco;
    private ServicoPesquisador pesquisadores;
    private ServicoEstacao estacoes;
    private ServicoEvento eventos;
    private ServicoObservacao observacoes;

    @BeforeEach
    void abrir() {
        banco = BancoDeDados.emMemoria();
        EsquemaDominio.inicializar(banco);
        pesquisadores = new ServicoPesquisador(banco);
        estacoes = new ServicoEstacao(banco);
        eventos = new ServicoEvento(banco);
        observacoes = new ServicoObservacao(banco);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    private Pesquisador ana() {
        return pesquisadores.salvar(new Pesquisador("Ana", "Ana@UFG.br", "UFG", AreaDePesquisa.METEOROS));
    }

    @Test
    @DisplayName("pesquisador: e-mail guardado em minúsculas; inválido e campos vazios são recusados por campo")
    void pesquisadorValidacao() {
        assertThat(ana().getEmail()).isEqualTo("ana@ufg.br");

        ValidacaoException erro = (ValidacaoException) catchThrowable(() ->
                pesquisadores.salvar(new Pesquisador("", "sem-arroba", null, null)));
        assertThat(erro.getErros()).containsOnlyKeys("nome", "email", "instituicao", "area");
        assertThat(pesquisadores.listar()).hasSize(1);
    }

    @Test
    @DisplayName("pesquisador: e-mail repetido vem do UNIQUE do banco, traduzido, e o objeto volta a ser novo")
    void emailRepetido() {
        ana();
        Pesquisador outra = new Pesquisador("Outra Ana", "ana@ufg.br", "UnB", AreaDePesquisa.ATMOSFERA);

        Throwable erro = catchThrowable(() -> pesquisadores.salvar(outra));

        assertThat(erro).isInstanceOf(PersistenciaException.class);
        assertThat(TradutorDeErros.codigoSqlite(erro)).isEqualTo(SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE);
        assertThat(TradutorDeErros.traduzir(erro)).isEqualTo("Já existe um pesquisador com este e-mail.");
        assertThat(outra.getId()).isNull();
    }

    @Test
    @DisplayName("edição com versão antiga é recusada antes de gravar")
    void conflitoDeVersao() {
        Pesquisador gravada = ana();
        Pesquisador outraJanela = pesquisadores.abrirParaEdicao(gravada.getId(), gravada.getVersao());
        outraJanela.setInstituicao("UFG - IF");
        pesquisadores.salvar(outraJanela);

        Throwable erro = catchThrowable(() -> pesquisadores.abrirParaEdicao(gravada.getId(), gravada.getVersao()));

        assertThat(erro).isInstanceOf(ConflitoDeVersaoException.class);
        assertThat(TradutorDeErros.traduzir(erro)).contains("alterado em outro lugar");
    }

    @Test
    @DisplayName("estação: código em maiúsculas, posição fora da faixa recusada, exclusão bloqueada por observação")
    void estacao() {
        Estacao goiania = estacoes.salvar(new Estacao("go-01", "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY));
        assertThat(goiania.getCodigo()).isEqualTo("GO-01");

        Estacao fora = new Estacao("go-02", "Fora", 95, -49.25, TipoEstacao.CAMERA_ALL_SKY);
        ValidacaoException erro = (ValidacaoException) catchThrowable(() -> estacoes.salvar(fora));
        assertThat(erro.getErros()).containsOnlyKeys("latitude");

        observacoes.salvar(Observacao.camera(MOMENTO, -16.68, -49.25, goiania, "https://exemplo.org/v.mp4"));
        assertThatThrownBy(() -> estacoes.excluir(goiania.getId())).isInstanceOf(EmUsoException.class)
                .hasMessageContaining("1 observação");
        assertThat(estacoes.listar()).hasSize(1);
    }

    @Test
    @DisplayName("evento: fim antes do início e posição pela metade são recusados")
    void eventoRegras() {
        Evento evento = new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, MOMENTO);
        evento.setFim(MOMENTO.minusSeconds(1));
        evento.setLatitudeEstimada(-16.0);

        ValidacaoException erro = (ValidacaoException) catchThrowable(() -> eventos.salvar(evento));

        assertThat(erro.getErros()).containsKeys("fim", "longitudeEstimada");
    }

    @Test
    @DisplayName("evento: exclusão bloqueada por observação; lista do mais recente para o mais antigo")
    void eventoEmUso() {
        Evento antigo = eventos.salvar(new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, MOMENTO));
        eventos.salvar(new Evento("AT-2026-0002", ClassificacaoEvento.METEORO, MOMENTO.plusSeconds(3600)));
        Observacao visual = Observacao.visual(MOMENTO, -16.7, -49.3, "astro_go");
        visual.setEvento(antigo);
        observacoes.salvar(visual);

        assertThat(eventos.listar()).extracting(Evento::getCodigo).containsExactly("AT-2026-0002", "AT-2026-0001");
        assertThatThrownBy(() -> eventos.excluir(antigo.getId())).isInstanceOf(EmUsoException.class);
    }

    @Test
    @DisplayName("observação: cada tipo exige os seus campos e só eles")
    void observacaoPorTipo() {
        Observacao visual = Observacao.doTipo(TipoObservacao.VISUAL);
        visual.setOcorridaEm(MOMENTO);
        ValidacaoException semObservador = (ValidacaoException) catchThrowable(() -> observacoes.salvar(visual));
        assertThat(semObservador.getErros()).containsOnlyKeys("observador");

        Observacao camera = Observacao.doTipo(TipoObservacao.CAMERA);
        camera.setOcorridaEm(MOMENTO);
        Estacao inexistente = new Estacao();
        inexistente.setId("nao-existe");
        camera.setEstacao(inexistente);
        camera.setUrlVideo("ftp://exemplo.org/v.mp4");
        camera.setQuadros(0);
        ValidacaoException erros = (ValidacaoException) catchThrowable(() -> observacoes.salvar(camera));
        assertThat(erros.getErros()).containsOnlyKeys("estacao", "urlVideo", "quadros");
    }

    @Test
    @DisplayName("sem a verificação do serviço, a chave estrangeira do banco ainda impede a exclusão")
    void chaveEstrangeiraComoGarantia() {
        Evento evento = eventos.salvar(new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, MOMENTO));
        Observacao visual = Observacao.visual(MOMENTO, -16.7, -49.3, "astro_go");
        visual.setEvento(evento);
        observacoes.salvar(visual);

        Throwable erro = catchThrowable(() -> banco.repositorio(Evento.class).remover(evento.getId()));

        assertThat(TradutorDeErros.codigoSqlite(erro))
                .as("o RESTRICT do SQLite é um gatilho interno com RAISE")
                .isEqualTo(SQLiteErrorCode.SQLITE_CONSTRAINT_TRIGGER);
        assertThat(TradutorDeErros.chaveEstrangeira(erro)).isTrue();
        assertThat(TradutorDeErros.traduzir(erro)).contains("há registros ligados a este");
    }

    @Test
    @DisplayName("apontar para um registro inexistente vem como SQLITE_CONSTRAINT_FOREIGNKEY")
    void chaveEstrangeiraNaInsercao() {
        Evento fantasma = new Evento();
        fantasma.setId("nao-existe");
        Observacao visual = Observacao.visual(MOMENTO, -16.7, -49.3, "astro_go");
        visual.setEvento(fantasma);

        Throwable erro = catchThrowable(() -> banco.repositorio(Observacao.class).inserir(visual));

        assertThat(TradutorDeErros.codigoSqlite(erro)).isEqualTo(SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY);
        assertThat(TradutorDeErros.chaveEstrangeira(erro)).isTrue();
        assertThat(TradutorDeErros.traduzir(erro)).contains("aponta para um registro que não existe");
    }

    @Test
    @DisplayName("sem a validação do serviço, o CHECK do banco ainda recusa o período invertido")
    void checkComoGarantia() {
        Evento invertido = new Evento("AT-2026-0003", ClassificacaoEvento.BOLIDO, MOMENTO);
        invertido.setFim(MOMENTO.minusSeconds(60));

        Throwable erro = catchThrowable(() -> banco.repositorio(Evento.class).inserir(invertido));

        assertThat(TradutorDeErros.codigoSqlite(erro)).isEqualTo(SQLiteErrorCode.SQLITE_CONSTRAINT_CHECK);
        assertThat(TradutorDeErros.traduzir(erro)).startsWith("Valor fora das regras do banco");
    }
}
