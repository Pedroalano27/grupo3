package br.ufg.inf.spd.desktop.controller;

import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Monta o formulário de uma aba numa {@link GridPane} de duas colunas (rótulo e campo) e
 * mostra os erros de validação em cada campo.
 *
 * <p>Cada campo é registrado com o mesmo nome usado pela {@link br.ufg.inf.spd.desktop.servico.Validacao}
 * (por exemplo {@code "email"}), para que o erro apareça no controle certo.</p>
 */
public final class Formulario {

    /** Prefixo do id de cada controle: o campo {@code latitude} vira {@code #campo-latitude}. */
    public static final String ID = "campo-";

    private static final String ESTILO_ERRO = "-fx-border-color: #c62828; -fx-border-width: 1.5;";

    private final GridPane grade;
    private final Map<String, Node> campos = new LinkedHashMap<>();
    private final Map<String, Label> mensagensErro = new LinkedHashMap<>();
    private final Map<String, String> rotulos = new HashMap<>();
    private int linha;

    /**
     * Cria o formulário sobre a grade do FXML.
     *
     * @param grade grade vazia
     */
    public Formulario(GridPane grade) {
        this.grade = grade;
    }

    /**
     * Campo de texto.
     *
     * @param campo  nome do campo na validação
     * @param rotulo texto do rótulo
     * @return o controle
     */
    public TextField texto(String campo, String rotulo) {
        TextField controle = new TextField();
        adicionar(campo, rotulo, controle);
        return controle;
    }

    /**
     * Campo de texto com uma dica do formato.
     *
     * @param campo  nome do campo na validação
     * @param rotulo texto do rótulo
     * @param dica   texto mostrado com o campo vazio
     * @return o controle
     */
    public TextField texto(String campo, String rotulo, String dica) {
        TextField controle = texto(campo, rotulo);
        controle.setPromptText(dica);
        return controle;
    }

    /**
     * Texto de várias linhas.
     *
     * @param campo  nome do campo na validação
     * @param rotulo texto do rótulo
     * @param linhas altura em linhas
     * @return o controle
     */
    public TextArea area(String campo, String rotulo, int linhas) {
        TextArea controle = new TextArea();
        controle.setPrefRowCount(linhas);
        controle.setWrapText(true);
        adicionar(campo, rotulo, controle);
        return controle;
    }

    /**
     * Lista de escolha.
     *
     * @param campo     nome do campo na validação
     * @param rotulo    texto do rótulo
     * @param itens     opções; inclua {@code null} para permitir "nenhum"
     * @param descricao texto de cada opção
     * @param <E>       tipo das opções
     * @return o controle
     */
    public <E> ComboBox<E> escolha(String campo, String rotulo, List<E> itens, Function<E, String> descricao) {
        ComboBox<E> controle = new ComboBox<>(FXCollections.observableArrayList(itens));
        controle.setConverter(new StringConverter<>() {
            @Override
            public String toString(E item) {
                return item == null ? "(nenhum)" : descricao.apply(item);
            }

            @Override
            public E fromString(String texto) {
                return null;
            }
        });
        controle.setMaxWidth(Double.MAX_VALUE);
        adicionar(campo, rotulo, controle);
        return controle;
    }

    /**
     * Caixa de marcar.
     *
     * @param campo  nome do campo na validação
     * @param rotulo texto ao lado da caixa
     * @return o controle
     */
    public CheckBox marca(String campo, String rotulo) {
        CheckBox controle = new CheckBox(rotulo);
        controle.setId(ID + campo);
        rotulos.put(campo, rotulo);
        campos.put(campo, controle);
        VBox container = adicionarMensagemErro(campo, controle);
        grade.add(container, 1, linha++);
        GridPane.setHgrow(container, Priority.ALWAYS);
        return controle;
    }

    /**
     * Título de uma seção do formulário.
     *
     * @param titulo texto
     * @return o rótulo criado
     */
    public Label secao(String titulo) {
        Label rotulo = new Label(titulo);
        rotulo.setStyle("-fx-font-weight: bold; -fx-padding: 8 0 0 0;");
        grade.add(rotulo, 0, linha++, 2, 1);
        return rotulo;
    }

    /**
     * Acrescenta um controle já criado.
     *
     * @param campo  nome do campo na validação
     * @param rotulo texto do rótulo
     * @param no     controle ou painel
     */
    public void adicionar(String campo, String rotulo, Node no) {
        no.setId(ID + campo);
        rotulos.put(campo, rotulo);
        campos.put(campo, no);
        Label etiqueta = new Label(rotulo + ":");
        etiqueta.setMinWidth(Label.USE_PREF_SIZE);
        grade.add(etiqueta, 0, linha);
        VBox container = adicionarMensagemErro(campo, no);
        grade.add(container, 1, linha++);
        GridPane.setHgrow(no, Priority.ALWAYS);
        GridPane.setHgrow(container, Priority.ALWAYS);
    }

    private VBox adicionarMensagemErro(String campo, Node controle) {
        Label mensagem = new Label();
        mensagem.setStyle("-fx-text-fill: #c62828; -fx-font-size: 11px;");
        mensagem.setWrapText(true);
        mensagem.setVisible(false);
        mensagem.setManaged(false);
        mensagensErro.put(campo, mensagem);

        VBox container = new VBox(3, controle, mensagem);
        container.setMaxWidth(Double.MAX_VALUE);

        if (controle instanceof javafx.scene.control.TextInputControl texto) {
            texto.textProperty().addListener((observado, antes, agora) -> limparErro(campo));
        } else if (controle instanceof ComboBox<?> escolha) {
            escolha.valueProperty().addListener((observado, antes, agora) -> limparErro(campo));
        } else if (controle instanceof CheckBox marca) {
            marca.selectedProperty().addListener((observado, antes, agora) -> limparErro(campo));
        }
        return container;
    }

    /**
     * Destaca os campos com erro e põe a mensagem na dica de cada um.
     *
     * @param erros mensagem por campo
     */
    public void marcarErros(Map<String, String> erros) {
        limparErros();
        erros.forEach(this::marcarErro);
    }

    /**
     * Destaca um só campo, sem mexer nos outros. Serve para avisar assim que o usuário sai do
     * campo, antes de salvar.
     *
     * @param campo    nome do campo na validação
     * @param mensagem o que está errado
     */
    public void marcarErro(String campo, String mensagem) {
        Node no = campos.get(campo);
        if (no == null) {
            return;
        }
        no.setStyle(ESTILO_ERRO);
        if (no instanceof Control controle) {
            controle.setTooltip(new Tooltip(mensagem));
        }
        Label mensagemErro = mensagensErro.get(campo);
        if (mensagemErro != null) {
            mensagemErro.setText(mensagem);
            mensagemErro.setVisible(true);
            mensagemErro.setManaged(true);
        }
    }

    /**
     * Resumo do conteúdo dos campos, para saber se o usuário mexeu em algo: dois resumos iguais
     * significam campos iguais.
     *
     * @return o conteúdo de todos os campos, em ordem
     */
    public String instantaneo() {
        return campos.values().stream().map(Formulario::valorDe).collect(Collectors.joining("\u0001"));
    }

    private static String valorDe(Node no) {
        if (no instanceof javafx.scene.control.TextInputControl texto) {
            return texto.getText() == null ? "" : texto.getText();
        }
        if (no instanceof ComboBox<?> escolha) {
            return String.valueOf(escolha.getValue());
        }
        if (no instanceof CheckBox marca) {
            return String.valueOf(marca.isSelected());
        }
        return "";
    }

    /** Tira os destaques de erro. */
    public void limparErros() {
        campos.values().forEach(no -> {
            no.setStyle(null);
            if (no instanceof Control controle) {
                controle.setTooltip(null);
            }
        });
        mensagensErro.values().forEach(mensagem -> {
            mensagem.setText("");
            mensagem.setVisible(false);
            mensagem.setManaged(false);
        });
    }

    private void limparErro(String campo) {
        Node no = campos.get(campo);
        if (no != null) {
            no.setStyle(null);
            if (no instanceof Control controle) {
                controle.setTooltip(null);
            }
        }
        Label mensagem = mensagensErro.get(campo);
        if (mensagem != null) {
            mensagem.setText("");
            mensagem.setVisible(false);
            mensagem.setManaged(false);
        }
    }

    Label mensagemErro(String campo) {
        return mensagensErro.get(campo);
    }

    /**
     * Junta os erros numa frase, com o rótulo de cada campo.
     *
     * @param erros mensagem por campo
     * @return por exemplo {@code "E-mail: e-mail inválido; Área: obrigatório"}
     */
    public String descrever(Map<String, String> erros) {
        return erros.entrySet().stream()
                .map(e -> rotulos.getOrDefault(e.getKey(), e.getKey()) + ": " + e.getValue())
                .collect(Collectors.joining("; "));
    }
}
