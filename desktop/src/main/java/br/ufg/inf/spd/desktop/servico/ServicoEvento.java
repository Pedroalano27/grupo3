package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;

import java.util.Comparator;

/**
 * Cadastro de eventos: código digitado e único, classificação, situação, período (o fim não
 * pode ser anterior ao início) e posição estimada com as duas coordenadas ou nenhuma. Não
 * exclui evento com observações ou investigações.
 */
public class ServicoEvento extends ServicoCadastro<Evento> {

    /**
     * Cria o serviço.
     *
     * @param banco banco aberto
     */
    public ServicoEvento(BancoDeDados banco) {
        super(banco, Evento.class);
    }

    @Override
    protected Comparator<Evento> ordem() {
        return ServicoCadastro.<Evento, java.time.Instant>porCampo(Evento::getInicio).reversed();
    }

    @Override
    protected void validar(Evento e, Validacao v) {
        v.texto("codigo", e.getCodigo(), 30);
        v.obrigatorio("classificacao", e.getClassificacao());
        v.obrigatorio("status", e.getStatus());
        v.obrigatorio("inicio", e.getInicio());
        if (e.getInicio() != null && e.getFim() != null && e.getFim().isBefore(e.getInicio())) {
            v.erro("fim", "não pode ser anterior ao início");
        }
        if ((e.getLatitudeEstimada() == null) != (e.getLongitudeEstimada() == null)) {
            v.erro(e.getLatitudeEstimada() == null ? "latitudeEstimada" : "longitudeEstimada",
                    "informe latitude e longitude juntas, ou nenhuma");
        }
        v.faixa("latitudeEstimada", e.getLatitudeEstimada(), -90, 90);
        v.faixa("longitudeEstimada", e.getLongitudeEstimada(), -180, 180);
    }

    @Override
    protected void verificarExclusao(String id) {
        long observacoes = contarReferencias(Observacao.class, Observacao.COLUNA_EVENTO, id);
        if (observacoes > 0) {
            throw new EmUsoException("O evento tem " + observacoes
                    + (observacoes == 1 ? " observação" : " observações") + " e não pode ser excluído.");
        }
        long investigacoes = contarReferencias(Investigacao.class, Investigacao.COLUNA_EVENTO, id);
        if (investigacoes > 0) {
            throw new EmUsoException("O evento tem " + investigacoes
                    + (investigacoes == 1 ? " investigação" : " investigações") + " e não pode ser excluído.");
        }
    }
}
