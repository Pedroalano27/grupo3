package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;

import java.util.Comparator;

/**
 * Registro de observações dos dois tipos, numa tabela só.
 *
 * <ul>
 *   <li>comuns: instante, posição válida, descrição de até 2000 caracteres, evento opcional
 *       que precisa existir;</li>
 *   <li>VISUAL: apelido do observador (só um apelido público), duração positiva;</li>
 *   <li>CAMERA: estação que exista, vídeo por http ou https, quadros e fps positivos.</li>
 * </ul>
 *
 * <p>O {@code CHECK} da tabela repete a regra por tipo; esta validação dá a mensagem por
 * campo antes de chegar ao banco.</p>
 */
public class ServicoObservacao extends ServicoCadastro<Observacao> {

    /**
     * Cria o serviço.
     *
     * @param banco banco aberto
     */
    public ServicoObservacao(BancoDeDados banco) {
        super(banco, Observacao.class);
    }

    @Override
    protected Comparator<Observacao> ordem() {
        return ServicoCadastro.<Observacao, java.time.Instant>porCampo(Observacao::getOcorridaEm).reversed();
    }

    @Override
    protected void validar(Observacao o, Validacao v) {
        v.obrigatorio("ocorridaEm", o.getOcorridaEm());
        v.faixa("latitude", o.getLatitude(), -90, 90);
        v.faixa("longitude", o.getLongitude(), -180, 180);
        v.tamanho("descricao", o.getDescricao(), 2000);
        Evento evento = o.getEvento();
        if (evento != null && !banco.repositorio(Evento.class).existe(evento.getId())) {
            v.erro("evento", "evento não encontrado");
        }
        if (o.isVisual()) {
            v.texto("observador", o.getObservador(), 60);
            v.tamanho("cor", o.getCor(), 30);
            v.positivo("duracaoSegundos", o.getDuracaoSegundos());
        } else {
            Estacao estacao = o.getEstacao();
            if (estacao == null) {
                v.erro("estacao", "obrigatório");
            } else if (!banco.repositorio(Estacao.class).existe(estacao.getId())) {
                v.erro("estacao", "estação não encontrada");
            }
            v.enderecoWeb("urlVideo", o.getUrlVideo(), 500);
            v.positivo("quadros", o.getQuadros());
            v.positivo("fps", o.getFps());
        }
    }
}
