package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;

import java.util.Comparator;

/**
 * Cadastro de estações: código único em maiúsculas, posição válida e tipo. Não exclui estação
 * com observações de câmera.
 */
public class ServicoEstacao extends ServicoCadastro<Estacao> {

    /**
     * Cria o serviço.
     *
     * @param banco banco aberto
     */
    public ServicoEstacao(BancoDeDados banco) {
        super(banco, Estacao.class);
    }

    @Override
    protected Comparator<Estacao> ordem() {
        return porCampo(Estacao::getCodigo);
    }

    @Override
    protected void validar(Estacao e, Validacao v) {
        v.texto("codigo", e.getCodigo(), 30);
        v.texto("nome", e.getNome(), 150);
        v.faixa("latitude", e.getLatitude(), -90, 90);
        v.faixa("longitude", e.getLongitude(), -180, 180);
        v.obrigatorio("tipo", e.getTipo());
    }

    @Override
    protected void verificarExclusao(String id) {
        long observacoes = contarReferencias(Observacao.class, Observacao.COLUNA_ESTACAO, id);
        if (observacoes > 0) {
            throw new EmUsoException("A estação tem " + observacoes
                    + (observacoes == 1 ? " observação" : " observações") + " de câmera e não pode ser excluída.");
        }
    }
}
