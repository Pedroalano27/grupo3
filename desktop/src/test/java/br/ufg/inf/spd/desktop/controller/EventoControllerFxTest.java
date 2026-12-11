package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.Validacao;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Carrega a vista real da aba de eventos (crud.fxml) com um banco em memória. */
class EventoControllerFxTest {

    /** Aba que responde às perguntas de confirmação sem abrir janela. */
    private static final class AbaDeTeste extends EventoController {
        boolean aceitaDescartar;
        int perguntas;

        AbaDeTeste(ServicoEvento servico) {
            super(servico);
        }

        @Override
        protected boolean confirmar(String mensagem) {
            perguntas++;
            return aceitaDescartar;
        }
    }

    private BancoDeDados banco;
    private AbaDeTeste aba;
    private Parent raiz;

    @BeforeAll
    static void iniciarJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException jaIniciado) {
            // Toolkit já iniciado por outro teste.
        }
    }

    @BeforeEach
    void abrirAba() throws Exception {
        banco = BancoDeDados.emMemoria();
        EsquemaDominio.inicializar(banco);
        ServicoEvento servico = new ServicoEvento(banco);
        gravar(servico, "AT-ANTIGO", ClassificacaoEvento.values()[0], StatusEvento.ABERTO, "2026-01-05T12:00:00Z");
        gravar(servico, "AT-RECENTE", ClassificacaoEvento.values()[1], StatusEvento.CONFIRMADO, "2026-03-05T12:00:00Z");
        gravar(servico, "AT-MEIO", ClassificacaoEvento.values()[0], StatusEvento.CONFIRMADO, "2026-02-05T12:00:00Z");

        aba = new AbaDeTeste(servico);
        raiz = noFx(() -> {
            FXMLLoader carregador = new FXMLLoader(
                    getClass().getResource("/br/ufg/inf/spd/desktop/view/crud.fxml"));
            carregador.setController(aba);
            Parent carregada = carregador.load();
            // o SplitPane só cria seus filhos (e o lookup só os acha) depois de ter cena e skin
            new Scene(carregada);
            carregada.applyCss();
            carregada.layout();
            aba.recarregar();
            return carregada;
        });
    }

    @AfterEach
    void fecharBanco() throws Exception {
        banco.close();
    }

    @Test
    void tabelaComecaPelosEventosMaisRecentes() throws Exception {
        List<String> codigos = noFx(() -> aba.tabela.getItems().stream().map(Evento::getCodigo).toList());

        assertThat(codigos).containsExactly("AT-RECENTE", "AT-MEIO", "AT-ANTIGO");
        assertThat(aba.tabela.getColumns()).extracting(c -> c.getText())
                .containsExactly("Código", "Classificação", "Situação", "Início", "Fim", "Magnitude", "Posição");
    }

    @Test
    void filtroDeSituacaoReduzATabela() throws Exception {
        noFx(() -> {
            filtroDeSituacao().setValue(StatusEvento.CONFIRMADO);
            return null;
        });
        assertThat(noFx(() -> aba.tabela.getItems().size())).isEqualTo(2);

        noFx(() -> {
            filtroDeSituacao().setValue(null);
            return null;
        });
        assertThat(noFx(() -> aba.tabela.getItems().size())).isEqualTo(3);
    }

    @Test
    void trocarDeLinhaComAlteracaoPerguntaAntesDeDescartar() throws Exception {
        noFx(() -> {
            aba.tabela.getSelectionModel().select(0);
            return null;
        });
        assertThat(noFx(() -> aba.alterado())).isFalse();

        noFx(() -> {
            ((TextField) raiz.lookup("#campo-codigo")).setText("EDITADO");
            aba.aceitaDescartar = false;
            aba.tabela.getSelectionModel().select(1);
            return null;
        });
        noFx(() -> null); // deixa passar a pergunta, que roda logo depois da mudança de seleção

        assertThat(aba.perguntas).isEqualTo(1);
        assertThat(noFx(() -> aba.tabela.getSelectionModel().getSelectedIndex())).isZero();
        assertThat(noFx(() -> ((TextField) raiz.lookup("#campo-codigo")).getText())).isEqualTo("EDITADO");

        noFx(() -> {
            aba.aceitaDescartar = true;
            aba.tabela.getSelectionModel().select(1);
            return null;
        });
        noFx(() -> null);

        assertThat(aba.perguntas).isEqualTo(2);
        assertThat(noFx(() -> ((TextField) raiz.lookup("#campo-codigo")).getText())).isEqualTo("AT-MEIO");
        assertThat(noFx(() -> aba.alterado())).isFalse();
    }

    @Test
    void novoSoPerguntaQuandoHaAlteracoes() throws Exception {
        noFx(() -> {
            aba.novo();
            return null;
        });
        assertThat(aba.perguntas).isZero();

        noFx(() -> {
            ((TextField) raiz.lookup("#campo-codigo")).setText("RASCUNHO");
            aba.aceitaDescartar = false;
            aba.novo();
            return null;
        });
        assertThat(aba.perguntas).isEqualTo(1);
        assertThat(noFx(() -> ((TextField) raiz.lookup("#campo-codigo")).getText())).isEqualTo("RASCUNHO");
    }

    @SuppressWarnings("unchecked")
    private ComboBox<StatusEvento> filtroDeSituacao() {
        FlowPane barra = (FlowPane) raiz.lookup("#barraFiltros");
        return (ComboBox<StatusEvento>) barra.getChildren().get(1);
    }

    private static void gravar(ServicoEvento servico, String codigo, ClassificacaoEvento classificacao,
                               StatusEvento status, String inicio) {
        Evento e = new Evento();
        e.setCodigo(codigo);
        e.setClassificacao(classificacao);
        e.setStatus(status);
        e.setInicio(Instant.parse(inicio));
        servico.salvar(e, new Validacao());
    }

    private static <R> R noFx(Callable<R> tarefa) throws Exception {
        FutureTask<R> futuro = new FutureTask<>(tarefa);
        Platform.runLater(futuro);
        return futuro.get(10, TimeUnit.SECONDS);
    }
}
