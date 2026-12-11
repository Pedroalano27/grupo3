package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.desktop.persistencia.ConflitoDeVersaoException;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.EntidadeNaoEncontradaException;
import br.ufg.inf.spd.desktop.servico.Conversores;
import br.ufg.inf.spd.desktop.servico.ServicoCadastro;
import br.ufg.inf.spd.desktop.servico.TradutorDeErros;
import br.ufg.inf.spd.desktop.servico.Validacao;
import br.ufg.inf.spd.desktop.servico.ValidacaoException;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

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
 * <p>Também cuida de: busca e filtros da tabela ({@link #montarFiltros}, {@link #filtroExtra}),
 * ordenação por coluna, atalhos de teclado e do aviso de alterações não salvas.</p>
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
    private FlowPane barraFiltros;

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
    private String estadoOriginal = "";
    private boolean aplicando;
    private boolean trocaPendente;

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
        campoBusca.textProperty().addListener((obs, antes, agora) -> reaplicarFiltro());
        campoBusca.setOnKeyPressed(evento -> {
            if (evento.getCode() == KeyCode.ESCAPE) {
                campoBusca.clear();
                evento.consume();
            }
        });
        configurarColunas();
        montarFiltros(barraFiltros);
        boolean comFiltros = !barraFiltros.getChildren().isEmpty();
        barraFiltros.setVisible(comFiltros);
        barraFiltros.setManaged(comFiltros);
        montarFormulario(campos);
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, antes, agora) -> {
            if (aplicando || agora == null || agora == selecionado || trocaPendente) {
                return;
            }
            if (!alterado()) {
                mostrar(agora);
                return;
            }
            // O TableView avisa a mudança de seleção mais de uma vez por clique e não aceita que
            // se mexa na seleção no meio do aviso; por isso a pergunta fica para depois dele.
            trocaPendente = true;
            Platform.runLater(this::resolverTroca);
        });
        instalarAtalhos();
        reiniciar();
    }

    /** Relê a tabela e as listas de apoio do banco. A aba chama ao ser aberta. */
    @FXML
    public void recarregar() {
        String id = selecionado == null ? null : selecionado.getId();
        boolean anterior = aplicando;
        aplicando = true;
        try {
            recarregarApoio();
            registros.setAll(servico.listar());
            atualizarPlaceholder();
        } catch (RuntimeException e) {
            erro(TradutorDeErros.traduzir(e));
            return;
        } finally {
            aplicando = anterior;
        }
        if (id != null) {
            selecionar(id);
        }
    }

    /** Limpa o formulário para um registro novo, depois de confirmar se há alterações não salvas. */
    @FXML
    void novo() {
        if (confirmarDescarte()) {
            reiniciar();
        }
    }

    private void reiniciar() {
        selecionado = null;
        aplicando = true;
        try {
            tabela.getSelectionModel().clearSelection();
        } finally {
            aplicando = false;
        }
        campos.limparErros();
        limparFormulario();
        marcarLimpo();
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
        if (!confirmar("Excluir " + nome + " \"" + descrever(selecionado) + "\"?")) {
            return;
        }
        try {
            servico.excluir(selecionado.getId());
            reiniciar();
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
     * Acrescenta à barra acima da tabela os controles de filtro da aba (listas, datas...). A
     * barra só aparece se receber algum controle. Cada controle deve chamar
     * {@link #reaplicarFiltro()} quando mudar e ser zerado em {@link #limparFiltros()}.
     *
     * @param barra barra de filtros, vazia
     */
    protected void montarFiltros(Pane barra) {
    }

    /**
     * Condição dos filtros da aba, somada à busca por texto. É consultada a cada
     * {@link #reaplicarFiltro()}.
     *
     * @return o filtro; por padrão aceita todos os registros
     */
    protected Predicate<T> filtroExtra() {
        return registro -> true;
    }

    /** Volta os controles de {@link #montarFiltros} ao valor "todos". */
    protected void limparFiltros() {
    }

    /** Refaz a lista mostrada com a busca e os filtros atuais. */
    protected final void reaplicarFiltro() {
        String termo = campoBusca.getText();
        Predicate<T> extra = filtroExtra();
        registrosFiltrados.setPredicate(registro -> correspondeBusca(registro, termo, valoresBusca)
                && extra.test(registro));
        atualizarPlaceholder();
    }

    /**
     * Acrescenta uma coluna à tabela. A célula mostra o valor como {@link #texto}, mas a
     * ordenação usa o valor de verdade: datas em ordem cronológica e números em ordem numérica.
     *
     * @param titulo título da coluna
     * @param valor  valor de cada linha
     * @return a coluna, para quem quiser defini-la como ordenação inicial
     */
    protected TableColumn<T, Object> coluna(String titulo, Function<T, Object> valor) {
        valoresBusca.add(valor);
        TableColumn<T, Object> coluna = new TableColumn<>(titulo);
        coluna.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(valor.apply(c.getValue())));
        coluna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Object item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio ? null : texto(item));
            }
        });
        coluna.setComparator(ControladorCrudFx::comparar);
        tabela.getColumns().add(coluna);
        return coluna;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static int comparar(Object a, Object b) {
        if (a == null || b == null) {
            return a == b ? 0 : a == null ? -1 : 1;
        }
        if (a instanceof String x && b instanceof String y) {
            return x.compareToIgnoreCase(y);
        }
        if (a.getClass() == b.getClass() && a instanceof Comparable) {
            return ((Comparable) a).compareTo(b);
        }
        return texto(a).compareToIgnoreCase(texto(b));
    }

    static <E> boolean correspondeBusca(E registro, String termo, List<Function<E, Object>> valores) {
        String consulta = termo == null ? "" : termo.strip().toLowerCase(Locale.ROOT);
        return consulta.isEmpty() || valores.stream()
                .map(valor -> texto(valor.apply(registro)).toLowerCase(Locale.ROOT))
                .anyMatch(valor -> valor.contains(consulta));
    }

    static String formatarContagemBusca(int total, int encontrados) {
        if (total == 0) {
            return "Nenhum registro";
        }
        if (encontrados == total) {
            return "Todos os " + total + " registros";
        }
        return encontrados + " de " + total + " registros";
    }

    /** Zera a busca e os filtros. */
    @FXML
    void limparBusca() {
        campoBusca.clear();
        limparFiltros();
        reaplicarFiltro();
        campoBusca.requestFocus();
    }

    private void atualizarPlaceholder() {
        if (registros.isEmpty()) {
            placeholderTabela.setText("Nenhum registro.");
        } else if (registrosFiltrados.isEmpty()) {
            placeholderTabela.setText("Nenhum registro corresponde à busca ou aos filtros.");
        } else {
            placeholderTabela.setText("Nenhum registro.");
        }
        contagemBusca.setText(formatarContagemBusca(registros.size(), registrosFiltrados.size()));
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
        marcarLimpo();
        tituloFormulario.setText("Editando " + nome + ": " + descrever(registro));
        botaoExcluir.setDisable(false);
    }

    private void selecionar(String id) {
        boolean anterior = aplicando;
        aplicando = true;
        try {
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
                    this::reiniciar);
        } finally {
            aplicando = anterior;
        }
    }

    private void resolverTroca() {
        trocaPendente = false;
        T alvo = tabela.getSelectionModel().getSelectedItem();
        if (alvo == null || alvo == selecionado) {
            return;
        }
        if (confirmarDescarte()) {
            mostrar(alvo);
        } else {
            restaurarSelecao();
        }
    }

    /** Devolve a seleção da tabela ao registro aberto, quando o usuário desiste de trocar. */
    private void restaurarSelecao() {
        aplicando = true;
        try {
            if (selecionado == null) {
                tabela.getSelectionModel().clearSelection();
            } else {
                tabela.getSelectionModel().select(selecionado);
            }
        } finally {
            aplicando = false;
        }
    }

    // ---------- alterações não salvas ----------

    private void marcarLimpo() {
        estadoOriginal = campos.instantaneo();
    }

    /** @return se os campos diferem do que foi mostrado ou gravado por último */
    boolean alterado() {
        return !estadoOriginal.equals(campos.instantaneo());
    }

    /**
     * Pergunta se pode descartar o que está no formulário, quando há alterações não salvas.
     *
     * @return {@code true} se não há alterações ou o usuário aceitou descartá-las
     */
    protected boolean confirmarDescarte() {
        return !alterado() || confirmar("Há alterações não salvas. Descartá-las?");
    }

    /**
     * Pergunta Sim ou Não ao usuário.
     *
     * @param mensagem pergunta
     * @return {@code true} se respondeu Sim
     */
    protected boolean confirmar(String mensagem) {
        Alert confirmacao = new Alert(Alert.AlertType.CONFIRMATION, mensagem, ButtonType.YES, ButtonType.NO);
        confirmacao.setHeaderText(null);
        return confirmacao.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    // ---------- atalhos ----------

    private static final KeyCombination SALVAR = new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination NOVO = new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination BUSCAR = new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN);

    /**
     * Ctrl+S salva, Ctrl+N abre registro novo, Ctrl+F vai para a busca, Esc (no formulário)
     * limpa e Delete (na tabela) exclui.
     */
    private void instalarAtalhos() {
        tabela.addEventFilter(KeyEvent.KEY_PRESSED, evento -> {
            if (evento.getCode() == KeyCode.DELETE && selecionado != null) {
                excluir();
                evento.consume();
            } else {
                atalhoGeral(evento);
            }
        });
        grade.addEventFilter(KeyEvent.KEY_PRESSED, evento -> {
            boolean listaAberta = evento.getTarget() instanceof ComboBoxBase<?> lista && lista.isShowing();
            if (evento.getCode() == KeyCode.ESCAPE && !listaAberta) {
                novo();
                evento.consume();
            } else {
                atalhoGeral(evento);
            }
        });
    }

    private void atalhoGeral(KeyEvent evento) {
        if (SALVAR.match(evento)) {
            salvar();
            evento.consume();
        } else if (NOVO.match(evento)) {
            novo();
            evento.consume();
        } else if (BUSCAR.match(evento)) {
            campoBusca.requestFocus();
            campoBusca.selectAll();
            evento.consume();
        }
    }

    private void status(String texto, boolean erro) {
        rotuloStatus.setText(texto);
        rotuloStatus.setStyle(erro ? "-fx-text-fill: #c62828;" : "-fx-text-fill: #2e7d32;");
    }

    private void erro(String texto) {
        status(texto, true);
    }
}
