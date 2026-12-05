package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.comum.dominio.TipoObservacao;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.servico.Conversores;
import br.ufg.inf.spd.desktop.servico.ServicoEstacao;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.ServicoObservacao;
import br.ufg.inf.spd.desktop.servico.Validacao;
import br.ufg.inf.spd.desktop.servico.ValidacaoException;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Aba de observações. O tipo (visual ou câmera) é escolhido ao criar e não muda depois; o
 * formulário habilita só os campos daquele tipo, como o {@code CHECK} da tabela exige.
 */
public class ObservacaoController extends ControladorCrudFx<Observacao> {

    private final ServicoEvento eventos;
    private final ServicoEstacao estacoes;
    private final Map<String, Evento> eventoPorId = new HashMap<>();
    private final Map<String, Estacao> estacaoPorId = new HashMap<>();

    private ComboBox<TipoObservacao> tipo;
    private TextField ocorridaEm;
    private TextField latitude;
    private TextField longitude;
    private TextArea descricao;
    private ComboBox<Evento> evento;
    private TextField observador;
    private TextField magnitude;
    private TextField cor;
    private TextField duracao;
    private ComboBox<Estacao> estacao;
    private TextField urlVideo;
    private TextField quadros;
    private TextField fps;
    private List<Node> camposVisual;
    private List<Node> camposCamera;

    /**
     * Cria o controller.
     *
     * @param servico  serviço de observações
     * @param eventos  serviço de eventos, para a lista de escolha
     * @param estacoes serviço de estações, para a lista de escolha
     */
    public ObservacaoController(ServicoObservacao servico, ServicoEvento eventos, ServicoEstacao estacoes) {
        super(servico, "observação");
        this.eventos = eventos;
        this.estacoes = estacoes;
    }

    @Override
    protected void configurarColunas() {
        coluna("Tipo", o -> o.getTipo() == null ? null : o.getTipo().descricao());
        coluna("Ocorrida em", Observacao::getOcorridaEm);
        coluna("Latitude", Observacao::getLatitude);
        coluna("Longitude", Observacao::getLongitude);
        coluna("Origem", o -> o.isVisual() ? o.getObservador() : codigo(estacaoPorId, o.getEstacao()));
        coluna("Evento", o -> codigo(eventoPorId, o.getEvento()));
    }

    @Override
    protected void montarFormulario(Formulario f) {
        tipo = f.escolha("tipo", "Tipo", List.of(TipoObservacao.values()), TipoObservacao::descricao);
        ocorridaEm = f.texto("ocorridaEm", "Ocorrida em", Conversores.FORMATO_DATA_HORA);
        latitude = f.texto("latitude", "Latitude");
        longitude = f.texto("longitude", "Longitude");
        descricao = f.area("descricao", "Descrição", 3);
        evento = f.escolha("evento", "Evento", new ArrayList<>(), Evento::getCodigo);
        f.secao("Visual");
        observador = f.texto("observador", "Apelido do observador");
        magnitude = f.texto("magnitudeEstimada", "Magnitude estimada");
        cor = f.texto("cor", "Cor");
        duracao = f.texto("duracaoSegundos", "Duração (s)");
        f.secao("Câmera");
        estacao = f.escolha("estacao", "Estação", new ArrayList<>(), Estacao::getCodigo);
        urlVideo = f.texto("urlVideo", "URL do vídeo", "https://...");
        quadros = f.texto("quadros", "Quadros");
        fps = f.texto("fps", "FPS");
        camposVisual = List.of(observador, magnitude, cor, duracao);
        camposCamera = List.of(estacao, urlVideo, quadros, fps);
        tipo.valueProperty().addListener((obs, antes, agora) -> habilitarPorTipo(agora));
    }

    @Override
    protected void recarregarApoio() {
        List<Evento> listaEventos = eventos.listar();
        List<Estacao> listaEstacoes = estacoes.listar();
        eventoPorId.clear();
        listaEventos.forEach(e -> eventoPorId.put(e.getId(), e));
        estacaoPorId.clear();
        listaEstacoes.forEach(e -> estacaoPorId.put(e.getId(), e));
        Evento eventoEscolhido = evento.getValue();
        Estacao estacaoEscolhida = estacao.getValue();
        List<Evento> opcoesEvento = new ArrayList<>();
        opcoesEvento.add(null);
        opcoesEvento.addAll(listaEventos);
        evento.getItems().setAll(opcoesEvento);
        estacao.getItems().setAll(listaEstacoes);
        evento.setValue(eventoEscolhido == null ? null : eventoPorId.get(eventoEscolhido.getId()));
        estacao.setValue(estacaoEscolhida == null ? null : estacaoPorId.get(estacaoEscolhida.getId()));
    }

    @Override
    protected void preencherFormulario(Observacao o) {
        tipo.setValue(o.getTipo());
        tipo.setDisable(true);
        ocorridaEm.setText(texto(o.getOcorridaEm()));
        latitude.setText(texto(o.getLatitude()));
        longitude.setText(texto(o.getLongitude()));
        descricao.setText(o.getDescricao());
        evento.setValue(o.getEvento() == null ? null : eventoPorId.get(o.getEvento().getId()));
        observador.setText(o.getObservador());
        magnitude.setText(texto(o.getMagnitudeEstimada()));
        cor.setText(o.getCor());
        duracao.setText(texto(o.getDuracaoSegundos()));
        estacao.setValue(o.getEstacao() == null ? null : estacaoPorId.get(o.getEstacao().getId()));
        urlVideo.setText(o.getUrlVideo());
        quadros.setText(o.getQuadros() == null ? "" : o.getQuadros().toString());
        fps.setText(texto(o.getFps()));
    }

    @Override
    protected void limparFormulario() {
        tipo.setDisable(false);
        tipo.setValue(TipoObservacao.VISUAL);
        ocorridaEm.clear();
        latitude.clear();
        longitude.clear();
        descricao.clear();
        evento.setValue(null);
        observador.clear();
        magnitude.clear();
        cor.clear();
        duracao.clear();
        estacao.setValue(null);
        urlVideo.clear();
        quadros.clear();
        fps.clear();
    }

    @Override
    protected Observacao criarEntidade() {
        if (tipo.getValue() == null) {
            throw new ValidacaoException(Map.of("tipo", "obrigatório"));
        }
        return Observacao.doTipo(tipo.getValue());
    }

    @Override
    protected void lerFormulario(Observacao o, Validacao v) {
        o.setOcorridaEm(v.instante("ocorridaEm", ocorridaEm.getText()));
        o.setLatitude(v.decimalObrigatorio("latitude", latitude.getText()));
        o.setLongitude(v.decimalObrigatorio("longitude", longitude.getText()));
        o.setDescricao(lido(descricao));
        o.setEvento(evento.getValue());
        if (o.isVisual()) {
            o.setObservador(lido(observador));
            o.setMagnitudeEstimada(v.decimal("magnitudeEstimada", magnitude.getText()));
            o.setCor(lido(cor));
            o.setDuracaoSegundos(v.decimal("duracaoSegundos", duracao.getText()));
        } else {
            o.setEstacao(estacao.getValue());
            o.setUrlVideo(lido(urlVideo));
            o.setQuadros(v.inteiro("quadros", quadros.getText()));
            o.setFps(v.decimal("fps", fps.getText()));
        }
    }

    @Override
    protected String descrever(Observacao o) {
        return (o.getTipo() == null ? "" : o.getTipo().descricao() + " de ") + texto(o.getOcorridaEm());
    }

    private void habilitarPorTipo(TipoObservacao escolhido) {
        camposVisual.forEach(n -> n.setDisable(escolhido != TipoObservacao.VISUAL));
        camposCamera.forEach(n -> n.setDisable(escolhido != TipoObservacao.CAMERA));
    }

    private static String codigo(Map<String, ? extends EntidadeBase> porId, EntidadeBase referencia) {
        if (referencia == null) {
            return null;
        }
        EntidadeBase achada = porId.get(referencia.getId());
        if (achada instanceof Evento e) {
            return e.getCodigo();
        }
        if (achada instanceof Estacao e) {
            return e.getCodigo();
        }
        return referencia.getId();
    }
}
