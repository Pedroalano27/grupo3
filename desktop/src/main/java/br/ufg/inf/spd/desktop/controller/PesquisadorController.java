package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.servico.ServicoPesquisador;
import br.ufg.inf.spd.desktop.servico.Validacao;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;

import java.util.List;

/** Aba de pesquisadores. */
public class PesquisadorController extends ControladorCrudFx<Pesquisador> {

    private TextField nome;
    private TextField email;
    private TextField instituicao;
    private ComboBox<AreaDePesquisa> area;

    /**
     * Cria o controller.
     *
     * @param servico serviço de pesquisadores
     */
    public PesquisadorController(ServicoPesquisador servico) {
        super(servico, "pesquisador");
    }

    @Override
    protected void configurarColunas() {
        coluna("Nome", Pesquisador::getNome);
        coluna("E-mail", Pesquisador::getEmail);
        coluna("Instituição", Pesquisador::getInstituicao);
        coluna("Área", p -> p.getArea() == null ? null : p.getArea().descricao());
    }

    @Override
    protected void montarFormulario(Formulario f) {
        nome = f.texto("nome", "Nome");
        email = f.texto("email", "E-mail", "nome@instituicao.br");
        instituicao = f.texto("instituicao", "Instituição");
        area = f.escolha("area", "Área", List.of(AreaDePesquisa.values()), AreaDePesquisa::descricao);
    }

    @Override
    protected void preencherFormulario(Pesquisador p) {
        nome.setText(p.getNome());
        email.setText(p.getEmail());
        instituicao.setText(p.getInstituicao());
        area.setValue(p.getArea());
    }

    @Override
    protected void limparFormulario() {
        nome.clear();
        email.clear();
        instituicao.clear();
        area.setValue(null);
    }

    @Override
    protected Pesquisador criarEntidade() {
        return new Pesquisador();
    }

    @Override
    protected void lerFormulario(Pesquisador p, Validacao v) {
        p.setNome(lido(nome));
        p.setEmail(lido(email));
        p.setInstituicao(lido(instituicao));
        p.setArea(area.getValue());
    }

    @Override
    protected String descrever(Pesquisador p) {
        return p.getNome();
    }
}
