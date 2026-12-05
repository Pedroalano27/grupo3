package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.desktop.modelo.Participacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;

import java.util.Comparator;

/**
 * Cadastro de pesquisadores: nome, e-mail (único, em minúsculas), instituição e área. Não
 * exclui quem participa de alguma investigação.
 */
public class ServicoPesquisador extends ServicoCadastro<Pesquisador> {

    /**
     * Cria o serviço.
     *
     * @param banco banco aberto
     */
    public ServicoPesquisador(BancoDeDados banco) {
        super(banco, Pesquisador.class);
    }

    @Override
    protected Comparator<Pesquisador> ordem() {
        return porCampo(Pesquisador::getNome);
    }

    @Override
    protected void validar(Pesquisador p, Validacao v) {
        v.texto("nome", p.getNome(), 150);
        v.email("email", p.getEmail());
        v.texto("instituicao", p.getInstituicao(), 150);
        v.obrigatorio("area", p.getArea());
    }

    @Override
    protected void verificarExclusao(String id) {
        long participacoes = contarReferencias(Participacao.class, Participacao.COLUNA_PESQUISADOR, id);
        if (participacoes > 0) {
            throw new EmUsoException("O pesquisador participa de " + participacoes
                    + (participacoes == 1 ? " investigação" : " investigações") + " e não pode ser excluído.");
        }
    }
}
