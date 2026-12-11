package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.desktop.persistencia.ConflitoDeVersaoException;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.EntidadeNaoEncontradaException;
import br.ufg.inf.spd.desktop.servico.Conversores;
import br.ufg.inf.spd.desktop.servico.ServicoCadastro;
import br.ufg.inf.spd.desktop.servico.TradutorDeErros;
import br.ufg.inf.spd.desktop.servico.Validacao;
import br.ufg.inf.spd.desktop.servico.ValidacaoException;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * Base das abas de cadastro: tabela à esquerda, formulário à direita e os botões Novo,
 * Salvar e Excluir. A vista é sempre {@code view/crud.fxml}; cada aba é uma subclasse que diz
 * as colunas, os campos e como passar dos campos para a entidade.
 *
 * <p>Fluxo de uma gravação:</p>
 * <ol>
 *   <li>registro novo: {@link #criarEntidade()}; existente:
 *       {@link ServicoCadastro#abrirParaEdicao}, que relê do banco e confere a versão;</li>
 *   <li>{@link #lerFormulario} converte o texto dos campos, registrando os erros numa
 *       {@link Validacao};</li>
 *   <li>o serviço acrescenta as regras do domínio e grava;</li>
 *   <li>com erro de campo, os campos ficam destacados e nada muda na tabela; com conflito de
 *       versão, a tabela é recarregada.</li>
 * </ol>
 *
 * @param <T> tipo da entidade
 */
public abstract class ControladorCrudFx<T extends EntidadeBase> {

    /** Fuso das datas mostradas e digitadas. */
    protected static final ZoneId FUSO = ZoneId.systemDefault();

    /** Tabela de registros. */
    @FXML
    protected TableView<T> tabela;

    @FXML
    private TextField campoBusca;

    @FXML
    private Label contagemBusca;

    @FXML
    private GridPane grade;

    @FXML
    private Label tituloFormulario;

    @FXML
    private Label rotuloStatus;

    @FXML
    private Button botaoExcluir;

    /** Serviço da entidade. */
    protected final ServicoCadastro<T> servico;

    /** Campos do formulário. */
    protected Formulario campos;

    private final String nome;
    private final ObservableList<T> registros = FXCollections.observableArrayList();
    private final List<Function<T, Object>> valoresBusca = new ArrayList<>();
    private T selecionado;
    private FilteredList<T> registrosFiltrados;
    private Label placeholderTabela;

    /**
     * Cria o controller.
     *
     * @param servico serviço da entidade
     * @param nome    nome da entidade no singular, para os títulos (por exemplo "pesquisador")
     */
    protected ControladorCrudFx(ServicoCadastro<T> servico, String nome) {
        this.servico = Objects.requireNonNull(servico, "servico");
        this.nome = Objects.requireNonNull(nome, "nome");
    }

    @FXML
    private void initialize() {
        campos = new Formulario(grade);
        registrosFiltrados = new FilteredList<>(registros);
        SortedList<T> registrosOrdenados = new SortedList<>(registrosFiltrados);
        registrosOrdenados.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(registrosOrdenados);
        tabela.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        placeholderTabela = new Label("Nenhum registro.");
        tabela.setPlaceholder(placeholderTabela);
        campoBusca.textProperty().addListener((obs, antes, agora) -> {
            registrosFiltrados.setPredicate(registro -> correspondeBusca(registro, agora, valoresBusca));
            atualizarPlaceholder();
        });
        campoBusca.setOnKeyPressed(evento -> {
            if (evento.getCode() == KeyCode.ESCAPE) {
                campoBusca.clear();
                evento.consume();
            }
        });
        configurarColunas();
        montarFormulario(campos);
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, antes, agora) -> {
            if (agora != null) {
                mostrar(agora);
            }
        });
        novo();
    }

    /** Relê a tabela e as listas de apoio do banco. A aba chama ao ser aberta. */
    @FXML
    public void recarregar() {
        String id = selecionado == null ? null : selecionado.getId();
        try {
            recarregarApoio();
            registros.setAll(servico.listar());
            atualizarPlaceholder();
        } catch (RuntimeException e) {
            erro(TradutorDeErros.traduzir(e));
            return;
        }
        if (id != null) {
            selecionar(id);
        }
    }

    /** Limpa o formulário para um registro novo. */
    @FXML
    void novo() {
        selecionado = null;
        tabela.getSelectionModel().clearSelection();
        campos.limparErros();
        limparFormulario();
        tituloFormulario.setText("Novo " + nome);
        botaoExcluir.setDisable(true);
        status("", false);
    }

    /** Valida e grava o formulário. */
    @FXML
    void salvar() {
        campos.limparErros();
        Validacao validacao = new Validacao(FUSO);
        try {
            T alvo = selecionado == null ? criarEntidade()
                    : servico.abrirParaEdicao(selecionado.getId(), selecionado.getVersao());
            lerFormulario(alvo, validacao);
            T gravado = gravar(alvo, validacao);
            selecionado = gravado;
            recarregar();
            selecionar(gravado.getId());
            status("Gravado.", false);
        } catch (ValidacaoException e) {
            campos.marcarErros(e.getErros());
            erro("Corrija os campos destacados: " + campos.descrever(e.getErros()));
        } catch (ConflitoDeVersaoException | EntidadeNaoEncontradaException e) {
            recarregar();
            erro(TradutorDeErros.traduzir(e));
        } catch (RuntimeException e) {
            erro(TradutorDeErros.traduzir(e));
        }
    }

    /** Exclui o registro aberto, depois de confirmar. */
    @FXML
    void excluir() {
        if (selecionado == null) {
            return;
        }
        Alert confirmacao = new Alert(Alert.AlertType.CONFIRMATION,
                "Excluir " + nome + " \"" + descrever(selecionado) + "\"?", ButtonType.YES, ButtonType.NO);
        confirmacao.setHeaderText(null);
        if (confirmacao.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
            return;
        }
        try {
            servico.excluir(selecionado.getId());
            novo();
            recarregar();
            status("Excluído.", false);
        } catch (RuntimeException e) {
            erro(TradutorDeErros.traduzir(e));
        }
    }

    /**
     * Grava a entidade. As abas de agregado sobrescrevem para gravar as partes junto.
     *
     * @param alvo      entidade preenchida
     * @param validacao erros de conversão
     * @return a entidade gravada
     */
    protected T gravar(T alvo, Validacao validacao) {
        return servico.salvar(alvo, validacao);
    }

    /** Define as colunas da tabela com {@link #coluna}. */
    protected abstract void configurarColunas();

    /**
     * Cria os campos do formulário.
     *
     * @param campos formulário vazio
     */
    protected abstract void montarFormulario(Formulario campos);

    /**
     * Mostra um registro nos campos.
     *
     * @param registro registro selecionado
     */
    protected abstract void preencherFormulario(T registro);

    /** Esvazia os campos para um registro novo. */
    protected abstract void limparFormulario();

    /**
     * Registro novo, ainda sem id.
     *
     * @return a entidade
     */
    protected abstract T criarEntidade();

    /**
     * Passa os campos para a entidade, registrando os erros de conversão.
     *
     * @param alvo      entidade a preencher
     * @param validacao onde registrar os erros
     */
    protected abstract void lerFormulario(T alvo, Validacao validacao);

    /**
     * Texto curto que identifica o registro.
     *
     * @param registro registro
     * @return por exemplo o nome ou o código
     */
    protected abstract String descrever(T registro);

    /** Relê as listas de outras entidades usadas nos campos de escolha. */
    protected void recarregarApoio() {
    }

    /**
     * Acrescenta uma coluna de texto à tabela.
     *
     * @param titulo título da coluna
     * @param valor  valor de cada linha
     */
    protected void coluna(String titulo, Function<T, Object> valor) {
        valoresBusca.add(valor);
        TableColumn<T, String> coluna = new TableColumn<>(titulo);
        coluna.setCellValueFactory(c -> new ReadOnlyStringWrapper(texto(valor.apply(c.getValue()))));
        tabela.getColumns().add(coluna);
    }

    static <E> boolean correspondeBusca(E registro, String termo, List<Function<E, Object>> valores) {
        String consulta = termo == null ? "" : termo.strip().toLowerCase(Locale.ROOT);
        return consulta.isEmpty() || valores.stream()
                .map(valor -> texto(valor.apply(registro)).toLowerCase(Locale.ROOT))
                .anyMatch(valor -> valor.contains(consulta));
    }

    static String formatarContagemBusca(int total, int encontrados, String termo) {
        if (total == 0) {
            return "Nenhum registro";
        }
        if (termo == null || termo.isBlank()) {
            return "Todos os " + total + " registros";
        }
        return encontrados + " de " + total + " registros";
    }

    @FXML
    void limparBusca() {
        campoBusca.clear();
        campoBusca.requestFocus();
    }

    private void atualizarPlaceholder() {
        if (registros.isEmpty()) {
            placeholderTabela.setText("Nenhum registro.");
        } else if (registrosFiltrados.isEmpty()) {
            placeholderTabela.setText("Nenhum registro corresponde à busca.");
        } else {
            placeholderTabela.setText("Nenhum registro.");
        }
        contagemBusca.setText(formatarContagemBusca(
                registros.size(), registrosFiltrados.size(), campoBusca.getText()));
    }

    /**
     * Texto de um valor para a tabela ou o formulário.
     *
     * @param valor valor, possivelmente nulo
     * @return texto; datas no fuso local e decimais com vírgula
     */
    protected static String texto(Object valor) {
        if (valor == null) {
            return "";
        }
        if (valor instanceof Instant instante) {
            return Conversores.instante(instante, FUSO);
        }
        if (valor instanceof Double numero) {
            return Conversores.decimal(numero);
        }
        if (valor instanceof Boolean marcado) {
            return marcado ? "sim" : "não";
        }
        return valor.toString();
    }

    /**
     * Conteúdo de um campo sem espaços nas pontas, ou {@code null} se vazio.
     *
     * @param campo controle de texto
     * @return o texto
     */
    protected static String lido(TextInputControl campo) {
        String texto = campo.getText();
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private void mostrar(T registro) {
        selecionado = registro;
        campos.limparErros();
        preencherFormulario(registro);
        tituloFormulario.setText("Editando " + nome + ": " + descrever(registro));
        botaoExcluir.setDisable(false);
    }

    private void selecionar(String id) {
        registros.stream().filter(r -> id.equals(r.getId())).findFirst().ifPresentOrElse(
                r -> {
                    if (registrosFiltrados.contains(r)) {
                        tabela.getSelectionModel().select(r);
                        tabela.scrollTo(r);
                    } else {
                        tabela.getSelectionModel().clearSelection();
                    }
                    mostrar(r);
                },
                this::novo);
    }

    private void status(String texto, boolean erro) {
        rotuloStatus.setText(texto);
        rotuloStatus.setStyle(erro ? "-fx-text-fill: #c62828;" : "-fx-text-fill: #2e7d32;");
    }

    private void erro(String texto) {
        status(texto, true);
    }
}
