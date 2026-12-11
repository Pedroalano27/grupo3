package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.servico.Conversores;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.Validacao;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.util.StringConverter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Aba de eventos. A tabela mostra o período, a magnitude e a posição, começa pelos eventos mais
 * recentes e pode ser filtrada por classificação, situação e período de início.
 */
public class EventoController extends ControladorCrudFx<Evento> {

    private TextField codigo;
    private ComboBox<ClassificacaoEvento> classificacao;
    private ComboBox<StatusEvento> status;
    private TextField inicio;
    private TextField fim;
    private TextField latitude;
    private TextField longitude;
    private TextField magnitude;

    private ComboBox<ClassificacaoEvento> filtroClassificacao;
    private ComboBox<StatusEvento> filtroStatus;
    private DatePicker filtroInicioDe;
    private DatePicker filtroInicioAte;

    /**
     * Cria o controller.
     *
     * @param servico serviço de eventos
     */
    public EventoController(ServicoEvento servico) {
        super(servico, "evento");
    }

    // ---------- tabela e filtros ----------

    @Override
    protected void configurarColunas() {
        coluna("Código", Evento::getCodigo);
        coluna("Classificação", e -> e.getClassificacao() == null ? null : e.getClassificacao().descricao());
        coluna("Situação", e -> e.getStatus() == null ? null : e.getStatus().descricao());
        TableColumn<Evento, Object> colunaInicio = coluna("Início", Evento::getInicio);
        coluna("Fim", Evento::getFim);
        coluna("Magnitude", Evento::getMagnitudePico);
        coluna("Posição", EventoController::posicao);

        colunaInicio.setSortType(TableColumn.SortType.DESCENDING);
        tabela.getSortOrder().add(colunaInicio);
    }

    @Override
    protected void montarFiltros(Pane barra) {
        filtroClassificacao = filtroDeEscolha("Todas as classificações",
                List.of(ClassificacaoEvento.values()), ClassificacaoEvento::descricao);
        filtroStatus = filtroDeEscolha("Todas as situações", List.of(StatusEvento.values()), StatusEvento::descricao);
        filtroInicioDe = filtroDeData("Início a partir de");
        filtroInicioAte = filtroDeData("Início até");
        barra.getChildren().addAll(filtroClassificacao, filtroStatus, filtroInicioDe, filtroInicioAte);
    }

    @Override
    protected Predicate<Evento> filtroExtra() {
        if (filtroClassificacao == null || filtroInicioAte == null) {
            return evento -> true;
        }
        return filtro(filtroClassificacao.getValue(), filtroStatus.getValue(),
                filtroInicioDe.getValue(), filtroInicioAte.getValue(), FUSO);
    }

    @Override
    protected void limparFiltros() {
        filtroClassificacao.setValue(null);
        filtroStatus.setValue(null);
        filtroInicioDe.setValue(null);
        filtroInicioAte.setValue(null);
    }

    /**
     * Condição dos filtros da aba; cada critério em branco aceita tudo.
     *
     * @param classificacao classificação exigida, ou {@code null}
     * @param situacao      situação exigida, ou {@code null}
     * @param de            primeiro dia do início aceito, ou {@code null}
     * @param ate           último dia do início aceito, ou {@code null}
     * @param fuso          fuso para achar o dia do início
     * @return o filtro
     */
    static Predicate<Evento> filtro(ClassificacaoEvento classificacao, StatusEvento situacao,
                                    LocalDate de, LocalDate ate, ZoneId fuso) {
        return evento -> (classificacao == null || classificacao == evento.getClassificacao())
                && (situacao == null || situacao == evento.getStatus())
                && noPeriodo(evento.getInicio(), de, ate, fuso);
    }

    static boolean noPeriodo(Instant inicio, LocalDate de, LocalDate ate, ZoneId fuso) {
        if (de == null && ate == null) {
            return true;
        }
        if (inicio == null) {
            return false;
        }
        LocalDate dia = inicio.atZone(fuso).toLocalDate();
        return (de == null || !dia.isBefore(de)) && (ate == null || !dia.isAfter(ate));
    }

    private <E> ComboBox<E> filtroDeEscolha(String todas, List<E> itens, Function<E, String> descricao) {
        List<E> opcoes = new ArrayList<>();
        opcoes.add(null);
        opcoes.addAll(itens);
        ComboBox<E> lista = new ComboBox<>();
        lista.getItems().addAll(opcoes);
        lista.setPromptText(todas);
        lista.setConverter(new StringConverter<>() {
            @Override
            public String toString(E item) {
                return item == null ? todas : descricao.apply(item);
            }

            @Override
            public E fromString(String texto) {
                return null;
            }
        });
        lista.valueProperty().addListener((obs, antes, agora) -> reaplicarFiltro());
        return lista;
    }

    private DatePicker filtroDeData(String dica) {
        DatePicker data = new DatePicker();
        data.setPromptText(dica);
        data.setPrefWidth(150);
        data.valueProperty().addListener((obs, antes, agora) -> reaplicarFiltro());
        return data;
    }

    private static String posicao(Evento e) {
        if (e.getLatitudeEstimada() == null || e.getLongitudeEstimada() == null) {
            return null;
        }
        return texto(e.getLatitudeEstimada()) + "; " + texto(e.getLongitudeEstimada());
    }

    // ---------- formulário ----------

    @Override
    protected void montarFormulario(Formulario f) {
        montarIdentificacao(f);
        montarPeriodo(f);
        montarPosicao(f);
    }

    private void montarIdentificacao(Formulario f) {
        codigo = f.texto("codigo", "Código", "AT-2026-0001");
        classificacao = f.escolha("classificacao", "Classificação", List.of(ClassificacaoEvento.values()),
                ClassificacaoEvento::descricao);
        status = f.escolha("status", "Situação", List.of(StatusEvento.values()), StatusEvento::descricao);
    }

    private void montarPeriodo(Formulario f) {
        f.secao("Período");
        inicio = f.texto("inicio", "Início", Conversores.FORMATO_DATA_HORA);
        fim = f.texto("fim", "Fim", Conversores.FORMATO_DATA_HORA);
        Mascaras.dataHora(inicio, FUSO);
        Mascaras.dataHora(fim, FUSO);
        Mascaras.periodo(f, "fim", inicio, fim, FUSO);
    }

    private void montarPosicao(Formulario f) {
        f.secao("Posição estimada (opcional)");
        latitude = f.texto("latitudeEstimada", "Latitude", "-90 a 90");
        longitude = f.texto("longitudeEstimada", "Longitude", "-180 a 180");
        magnitude = f.texto("magnitudePico", "Magnitude de pico");
        Mascaras.decimal(f, "latitudeEstimada", latitude, -90, 90);
        Mascaras.decimal(f, "longitudeEstimada", longitude, -180, 180);
        Mascaras.decimal(magnitude);
    }

    @Override
    protected void preencherFormulario(Evento e) {
        codigo.setText(e.getCodigo());
        classificacao.setValue(e.getClassificacao());
        status.setValue(e.getStatus());
        inicio.setText(texto(e.getInicio()));
        fim.setText(texto(e.getFim()));
        latitude.setText(texto(e.getLatitudeEstimada()));
        longitude.setText(texto(e.getLongitudeEstimada()));
        magnitude.setText(texto(e.getMagnitudePico()));
    }

    @Override
    protected void limparFormulario() {
        codigo.clear();
        classificacao.setValue(null);
        status.setValue(StatusEvento.ABERTO);
        inicio.clear();
        fim.clear();
        latitude.clear();
        longitude.clear();
        magnitude.clear();
    }

    @Override
    protected Evento criarEntidade() {
        return new Evento();
    }

    @Override
    protected void lerFormulario(Evento e, Validacao v) {
        e.setCodigo(lido(codigo));
        e.setClassificacao(classificacao.getValue());
        e.setStatus(status.getValue());
        e.setInicio(v.instante("inicio", inicio.getText()));
        e.setFim(v.instante("fim", fim.getText()));
        e.setLatitudeEstimada(v.decimal("latitudeEstimada", latitude.getText()));
        e.setLongitudeEstimada(v.decimal("longitudeEstimada", longitude.getText()));
        e.setMagnitudePico(v.decimal("magnitudePico", magnitude.getText()));
    }

    @Override
    protected String descrever(Evento e) {
        return e.getCodigo();
    }
}
