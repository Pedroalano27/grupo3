package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import br.ufg.inf.spd.desktop.servico.ServicoEstacao;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao;
import br.ufg.inf.spd.desktop.servico.ServicoObservacao;
import br.ufg.inf.spd.desktop.servico.ServicoPesquisador;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Controller da tela principal ({@code view/principal.fxml}): uma aba por cadastro e a aba
 * "Banco", com o diagnóstico do SQLite.
 *
 * <p>Cada aba de cadastro carrega a mesma vista, {@code view/crud.fxml}, com o controller da
 * sua entidade. Ao abrir uma aba, a tabela e as listas de escolha são relidas do banco, para
 * que um evento cadastrado em outra aba já apareça nas observações.</p>
 */
public class PrincipalController {

    private final BancoDeDados banco;
    private final Map<Tab, ControladorCrudFx<?>> controladores = new IdentityHashMap<>();

    @FXML
    private TabPane abas;

    @FXML
    private Label rotuloUrl;

    @FXML
    private Label rotuloVersao;

    @FXML
    private Label rotuloChaves;

    @FXML
    private Label rotuloTabelas;

    @FXML
    private Label rotuloStatus;

    /**
     * Cria o controller com o banco aberto pela {@link br.ufg.inf.spd.desktop.App}.
     *
     * @param banco banco da aplicação
     */
    public PrincipalController(BancoDeDados banco) {
        this.banco = Objects.requireNonNull(banco, "banco");
    }

    @FXML
    private void initialize() {
        ServicoPesquisador pesquisadores = new ServicoPesquisador(banco);
        ServicoEstacao estacoes = new ServicoEstacao(banco);
        ServicoEvento eventos = new ServicoEvento(banco);
        int posicao = 0;
        posicao = adicionarAba(posicao, "Pesquisadores", new PesquisadorController(pesquisadores));
        posicao = adicionarAba(posicao, "Estações", new EstacaoController(estacoes));
        posicao = adicionarAba(posicao, "Eventos", new EventoController(eventos));
        posicao = adicionarAba(posicao, "Observações",
                new ObservacaoController(new ServicoObservacao(banco), eventos, estacoes));
        adicionarAba(posicao, "Investigações",
                new InvestigacaoController(new ServicoInvestigacao(banco), eventos, pesquisadores));
        abas.getSelectionModel().selectedItemProperty().addListener((obs, antes, agora) -> {
            ControladorCrudFx<?> controlador = controladores.get(agora);
            if (controlador != null) {
                controlador.recarregar();
            } else {
                atualizar();
            }
        });
        abas.getSelectionModel().selectFirst();
        ControladorCrudFx<?> primeiro = controladores.get(abas.getSelectionModel().getSelectedItem());
        if (primeiro != null) {
            primeiro.recarregar();
        }
        atualizar();
    }

    private int adicionarAba(int posicao, String titulo, ControladorCrudFx<?> controlador) {
        FXMLLoader carregador = new FXMLLoader(PrincipalController.class.getResource("/br/ufg/inf/spd/desktop/view/crud.fxml"));
        carregador.setController(controlador);
        Parent conteudo;
        try {
            conteudo = carregador.load();
        } catch (IOException e) {
            throw new UncheckedIOException("não foi possível carregar a aba " + titulo, e);
        }
        Tab aba = new Tab(titulo, conteudo);
        aba.setClosable(false);
        abas.getTabs().add(posicao, aba);
        controladores.put(aba, controlador);
        return posicao + 1;
    }

    /** Relê o diagnóstico do banco e atualiza os rótulos. */
    @FXML
    void atualizar() {
        try {
            BancoDeDados.Diagnostico d = banco.diagnostico();
            rotuloUrl.setText(d.url());
            rotuloVersao.setText(d.versaoSqlite());
            rotuloChaves.setText(d.chavesEstrangeiras() ? "ligadas" : "DESLIGADAS");
            rotuloTabelas.setText(Long.toString(d.tabelas()));
            rotuloStatus.setText("Banco conectado.");
        } catch (PersistenciaException e) {
            rotuloStatus.setText("Erro: " + e.getMessage());
        }
    }
}
