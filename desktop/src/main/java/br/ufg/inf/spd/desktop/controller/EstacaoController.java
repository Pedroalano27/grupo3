package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.servico.ServicoEstacao;
import br.ufg.inf.spd.desktop.servico.Validacao;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;

import java.util.List;

/** Aba de estações. */
public class EstacaoController extends ControladorCrudFx<Estacao> {

    private TextField codigo;
    private TextField nome;
    private TextField latitude;
    private TextField longitude;
    private TextField altitude;
    private ComboBox<TipoEstacao> tipo;
    private CheckBox ativa;

    /**
     * Cria o controller.
     *
     * @param servico serviço de estações
     */
    public EstacaoController(ServicoEstacao servico) {
        super(servico, "estação");
    }

    @Override
    protected void configurarColunas() {
        coluna("Código", Estacao::getCodigo);
        coluna("Nome", Estacao::getNome);
        coluna("Latitude", Estacao::getLatitude);
        coluna("Longitude", Estacao::getLongitude);
        coluna("Tipo", e -> e.getTipo() == null ? null : e.getTipo().descricao());
        coluna("Ativa", Estacao::isAtiva);
    }

    @Override
    protected void montarFormulario(Formulario f) {
        codigo = f.texto("codigo", "Código", "GO-01");
        nome = f.texto("nome", "Nome");
        latitude = f.texto("latitude", "Latitude", "-16,68");
        longitude = f.texto("longitude", "Longitude", "-49,25");
        altitude = f.texto("altitudeM", "Altitude (m)");
        tipo = f.escolha("tipo", "Tipo", List.of(TipoEstacao.values()), TipoEstacao::descricao);
        ativa = f.marca("ativa", "Em operação");
    }

    @Override
    protected void preencherFormulario(Estacao e) {
        codigo.setText(e.getCodigo());
        nome.setText(e.getNome());
        latitude.setText(texto(e.getLatitude()));
        longitude.setText(texto(e.getLongitude()));
        altitude.setText(texto(e.getAltitudeM()));
        tipo.setValue(e.getTipo());
        ativa.setSelected(e.isAtiva());
    }

    @Override
    protected void limparFormulario() {
        codigo.clear();
        nome.clear();
        latitude.clear();
        longitude.clear();
        altitude.clear();
        tipo.setValue(null);
        ativa.setSelected(true);
    }

    @Override
    protected Estacao criarEntidade() {
        return new Estacao();
    }

    @Override
    protected void lerFormulario(Estacao e, Validacao v) {
        e.setCodigo(lido(codigo));
        e.setNome(lido(nome));
        e.setLatitude(v.decimalObrigatorio("latitude", latitude.getText()));
        e.setLongitude(v.decimalObrigatorio("longitude", longitude.getText()));
        e.setAltitudeM(v.decimal("altitudeM", altitude.getText()));
        e.setTipo(tipo.getValue());
        e.setAtiva(ativa.isSelected());
    }

    @Override
    protected String descrever(Estacao e) {
        return e.getCodigo();
    }
}
