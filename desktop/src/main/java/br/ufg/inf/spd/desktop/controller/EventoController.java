package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.servico.Conversores;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.Validacao;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;

import java.util.List;

/** Aba de eventos. */
public class EventoController extends ControladorCrudFx<Evento> {

    private TextField codigo;
    private ComboBox<ClassificacaoEvento> classificacao;
    private ComboBox<StatusEvento> status;
    private TextField inicio;
    private TextField fim;
    private TextField latitude;
    private TextField longitude;
    private TextField magnitude;

    /**
     * Cria o controller.
     *
     * @param servico serviço de eventos
     */
    public EventoController(ServicoEvento servico) {
        super(servico, "evento");
    }

    @Override
    protected void configurarColunas() {
        coluna("Código", Evento::getCodigo);
        coluna("Classificação", e -> e.getClassificacao() == null ? null : e.getClassificacao().descricao());
        coluna("Situação", e -> e.getStatus() == null ? null : e.getStatus().descricao());
        coluna("Início", Evento::getInicio);
        coluna("Fim", Evento::getFim);
    }

    @Override
    protected void montarFormulario(Formulario f) {
        codigo = f.texto("codigo", "Código", "AT-2026-0001");
        classificacao = f.escolha("classificacao", "Classificação", List.of(ClassificacaoEvento.values()),
                ClassificacaoEvento::descricao);
        status = f.escolha("status", "Situação", List.of(StatusEvento.values()), StatusEvento::descricao);
        inicio = f.texto("inicio", "Início", Conversores.FORMATO_DATA_HORA);
        fim = f.texto("fim", "Fim", Conversores.FORMATO_DATA_HORA);
        f.secao("Posição estimada (opcional)");
        latitude = f.texto("latitudeEstimada", "Latitude");
        longitude = f.texto("longitudeEstimada", "Longitude");
        magnitude = f.texto("magnitudePico", "Magnitude de pico");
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
