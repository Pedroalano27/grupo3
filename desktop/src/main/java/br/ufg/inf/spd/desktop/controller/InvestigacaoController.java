package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.comum.dominio.StatusInvestigacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Laudo;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.servico.Conversores;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao.DadosLaudo;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao.Membro;
import br.ufg.inf.spd.desktop.servico.ServicoPesquisador;
import br.ufg.inf.spd.desktop.servico.Validacao;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Aba de investigações: a investigação, a equipe (N:M com papel) e o laudo (1:1) no mesmo
 * formulário, gravados juntos pelo {@link ServicoInvestigacao}.
 */
public class InvestigacaoController extends ControladorCrudFx<Investigacao> {

    private final ServicoInvestigacao investigacoes;
    private final ServicoEvento eventos;
    private final ServicoPesquisador pesquisadores;
    private final Map<String, Evento> eventoPorId = new HashMap<>();
    private final Map<String, Pesquisador> pesquisadorPorId = new HashMap<>();
    private Map<String, String> liderPorInvestigacao = new HashMap<>();
    private Set<String> comLaudo = new HashSet<>();

    private TextField titulo;
    private ComboBox<Evento> evento;
    private ComboBox<StatusInvestigacao> status;
    private TextField abertaEm;
    private final ObservableList<Membro> equipe = FXCollections.observableArrayList();
    private ComboBox<Pesquisador> novoMembro;
    private ComboBox<PapelNaInvestigacao> novoPapel;
    private CheckBox temLaudo;
    private TextArea conclusao;
    private ComboBox<ClassificacaoEvento> classificacaoFinal;
    private TextField confianca;
    private TextField emitidoEm;

    /**
     * Cria o controller.
     *
     * @param servico       serviço do agregado
     * @param eventos       serviço de eventos, para a lista de escolha
     * @param pesquisadores serviço de pesquisadores, para a equipe
     */
    public InvestigacaoController(ServicoInvestigacao servico, ServicoEvento eventos,
                                  ServicoPesquisador pesquisadores) {
        super(servico, "investigação");
        this.investigacoes = servico;
        this.eventos = eventos;
        this.pesquisadores = pesquisadores;
    }

    @Override
    protected void configurarColunas() {
        coluna("Título", Investigacao::getTitulo);
        coluna("Evento", i -> i.getEvento() == null || !eventoPorId.containsKey(i.getEvento().getId()) ? null
                : eventoPorId.get(i.getEvento().getId()).getCodigo());
        coluna("Situação", i -> i.getStatus() == null ? null : i.getStatus().descricao());
        coluna("Aberta em", Investigacao::getAbertaEm);
        coluna("Líder", i -> nomeDe(liderPorInvestigacao.get(i.getId())));
        coluna("Laudo", i -> comLaudo.contains(i.getId()));
    }

    @Override
    protected void montarFormulario(Formulario f) {
        titulo = f.texto("titulo", "Título");
        evento = f.escolha("evento", "Evento", new ArrayList<>(), Evento::getCodigo);
        status = f.escolha("status", "Situação", List.of(StatusInvestigacao.values()), StatusInvestigacao::descricao);
        abertaEm = f.texto("abertaEm", "Aberta em", Conversores.FORMATO_DATA_HORA);

        f.secao("Equipe (exatamente um líder)");
        TableView<Membro> tabelaEquipe = new TableView<>(equipe);
        tabelaEquipe.setPrefHeight(130);
        tabelaEquipe.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelaEquipe.setPlaceholder(new Label("Sem membros."));
        TableColumn<Membro, String> colunaNome = new TableColumn<>("Pesquisador");
        colunaNome.setCellValueFactory(c -> new ReadOnlyStringWrapper(nomeDe(c.getValue().pesquisadorId())));
        TableColumn<Membro, String> colunaPapel = new TableColumn<>("Papel");
        colunaPapel.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().papel().descricao()));
        tabelaEquipe.getColumns().add(colunaNome);
        tabelaEquipe.getColumns().add(colunaPapel);

        novoMembro = new ComboBox<>();
        novoMembro.setId("novo-membro");
        novoMembro.setConverter(conversor(Pesquisador::getNome));
        novoMembro.setPromptText("pesquisador");
        novoMembro.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(novoMembro, Priority.ALWAYS);
        novoPapel = new ComboBox<>(FXCollections.observableArrayList(PapelNaInvestigacao.values()));
        novoPapel.setId("novo-papel");
        novoPapel.setConverter(conversor(PapelNaInvestigacao::descricao));
        novoPapel.setValue(PapelNaInvestigacao.ANALISTA);
        Button adicionar = new Button("Adicionar");
        adicionar.setOnAction(e -> adicionarMembro());
        Button remover = new Button("Remover");
        remover.setOnAction(e -> {
            Membro escolhido = tabelaEquipe.getSelectionModel().getSelectedItem();
            if (escolhido != null) {
                equipe.remove(escolhido);
            }
        });
        VBox painelEquipe = new VBox(6, tabelaEquipe, new HBox(6, novoMembro, novoPapel, adicionar, remover));
        f.adicionar("equipe", "Membros", painelEquipe);

        f.secao("Laudo");
        temLaudo = f.marca("temLaudo", "A investigação tem laudo");
        conclusao = f.area("conclusao", "Conclusão", 3);
        classificacaoFinal = f.escolha("classificacaoFinal", "Classificação final",
                List.of(ClassificacaoEvento.values()), ClassificacaoEvento::descricao);
        confianca = f.texto("confianca", "Confiança", "de 0 a 1, por exemplo 0,85");
        emitidoEm = f.texto("emitidoEm", "Emitido em", "vazio: agora");
        temLaudo.selectedProperty().addListener((obs, antes, agora) -> habilitarLaudo(agora));
    }

    @Override
    protected void recarregarApoio() {
        List<Evento> listaEventos = eventos.listar();
        List<Pesquisador> listaPesquisadores = pesquisadores.listar();
        eventoPorId.clear();
        listaEventos.forEach(e -> eventoPorId.put(e.getId(), e));
        pesquisadorPorId.clear();
        listaPesquisadores.forEach(p -> pesquisadorPorId.put(p.getId(), p));
        liderPorInvestigacao = investigacoes.liderPorInvestigacao();
        comLaudo = investigacoes.investigacoesComLaudo();
        Evento escolhido = evento.getValue();
        evento.getItems().setAll(listaEventos);
        evento.setValue(escolhido == null ? null : eventoPorId.get(escolhido.getId()));
        novoMembro.getItems().setAll(listaPesquisadores);
    }

    @Override
    protected void preencherFormulario(Investigacao i) {
        titulo.setText(i.getTitulo());
        evento.setValue(i.getEvento() == null ? null : eventoPorId.get(i.getEvento().getId()));
        status.setValue(i.getStatus());
        abertaEm.setText(texto(i.getAbertaEm()));
        equipe.setAll(investigacoes.equipe(i.getId()).stream()
                .map(p -> new Membro(p.getPesquisador().getId(), p.getPapel())).toList());
        Laudo laudo = investigacoes.laudo(i.getId()).orElse(null);
        temLaudo.setSelected(laudo != null);
        conclusao.setText(laudo == null ? "" : laudo.getConclusao());
        classificacaoFinal.setValue(laudo == null ? null : laudo.getClassificacaoFinal());
        confianca.setText(laudo == null ? "" : texto(laudo.getConfianca()));
        emitidoEm.setText(laudo == null ? "" : texto(laudo.getEmitidoEm()));
        habilitarLaudo(laudo != null);
    }

    @Override
    protected void limparFormulario() {
        titulo.clear();
        evento.setValue(null);
        status.setValue(StatusInvestigacao.EM_ANDAMENTO);
        abertaEm.clear();
        equipe.clear();
        temLaudo.setSelected(false);
        conclusao.clear();
        classificacaoFinal.setValue(null);
        confianca.clear();
        emitidoEm.clear();
        habilitarLaudo(false);
    }

    @Override
    protected Investigacao criarEntidade() {
        return new Investigacao();
    }

    @Override
    protected void lerFormulario(Investigacao i, Validacao v) {
        i.setTitulo(lido(titulo));
        i.setEvento(evento.getValue());
        i.setStatus(status.getValue());
        i.setAbertaEm(v.instante("abertaEm", abertaEm.getText()));
    }

    @Override
    protected Investigacao gravar(Investigacao alvo, Validacao v) {
        DadosLaudo laudo = null;
        if (temLaudo.isSelected()) {
            laudo = new DadosLaudo(lido(conclusao), classificacaoFinal.getValue(),
                    v.decimal("confianca", confianca.getText()), v.instante("emitidoEm", emitidoEm.getText()));
        }
        return investigacoes.salvar(alvo, new ArrayList<>(equipe), laudo, v);
    }

    @Override
    protected String descrever(Investigacao i) {
        return i.getTitulo();
    }

    private void adicionarMembro() {
        Pesquisador pesquisador = novoMembro.getValue();
        PapelNaInvestigacao papel = novoPapel.getValue();
        if (pesquisador == null || papel == null) {
            return;
        }
        equipe.removeIf(m -> m.pesquisadorId().equals(pesquisador.getId()));
        if (papel == PapelNaInvestigacao.LIDER) {
            // um líder só: quem era líder passa a analista
            equipe.replaceAll(m -> m.papel() == PapelNaInvestigacao.LIDER
                    ? new Membro(m.pesquisadorId(), PapelNaInvestigacao.ANALISTA) : m);
        }
        equipe.add(new Membro(pesquisador.getId(), papel));
        novoMembro.setValue(null);
    }

    private void habilitarLaudo(boolean habilitado) {
        conclusao.setDisable(!habilitado);
        classificacaoFinal.setDisable(!habilitado);
        confianca.setDisable(!habilitado);
        emitidoEm.setDisable(!habilitado);
    }

    private String nomeDe(String pesquisadorId) {
        if (pesquisadorId == null) {
            return null;
        }
        Pesquisador p = pesquisadorPorId.get(pesquisadorId);
        return p == null ? pesquisadorId : p.getNome();
    }

    private static <E> javafx.util.StringConverter<E> conversor(java.util.function.Function<E, String> descricao) {
        return new javafx.util.StringConverter<>() {
            @Override
            public String toString(E item) {
                return item == null ? "" : descricao.apply(item);
            }

            @Override
            public E fromString(String texto) {
                return null;
            }
        };
    }
}
