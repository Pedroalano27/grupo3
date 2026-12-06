package br.ufg.inf.spd.api.integracao;

import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.modelo.Evento;
import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.mapping.event.AbstractMongoEventListener;
import org.springframework.data.mongodb.core.mapping.event.AfterSaveEvent;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Publica no Redis (origem {@link Source#BD2}) cada gravação das cinco raízes da API:
 * Pesquisador, Estação, Evento, Observação e Investigação.
 *
 * <ul>
 *   <li><b>CREATE e UPDATE</b>: o Spring Data emite {@link AfterSaveEvent} depois de cada
 *       {@code insert} e {@code save}, já com a versão e as datas gravadas. Versão 0 é criação;
 *       acima disso, alteração. O laudo é gravado pela raiz, então sai junto com a
 *       Investigação;</li>
 *   <li><b>DELETE</b>: o evento de remoção do Spring Data só traz o filtro, sem o documento.
 *       Por isso o {@link br.ufg.inf.spd.api.servico.ServicoCrud} lê o documento antes de
 *       apagar e chama {@link #removido}.</li>
 * </ul>
 *
 * <p>Nenhuma falha chega a quem gravou: o documento já está no MongoDB, e o problema vai para
 * o log. Documentos que não são raízes (os de exemplo) são ignorados. O integrador grava no
 * MongoDB por um {@code MongoTemplate} próprio, sem este ouvinte, por isso suas gravações não
 * voltam para o Redis.</p>
 */
public class PublicadorApi extends AbstractMongoEventListener<DocumentoBase> {

    private static final Logger LOG = LoggerFactory.getLogger(PublicadorApi.class);

    private final Consumer<CrudOperation> envio;

    /**
     * Cria o publicador.
     *
     * @param envio recebe cada operação pronta, normalmente
     *              {@link br.ufg.inf.spd.comum.redis.PublicacaoEmSegundoPlano#publicar}
     */
    public PublicadorApi(Consumer<CrudOperation> envio) {
        this.envio = Objects.requireNonNull(envio, "envio");
    }

    @Override
    public void onAfterSave(AfterSaveEvent<DocumentoBase> evento) {
        DocumentoBase documento = evento.getSource();
        Long versao = documento.getVersao();
        publicar(versao == null || versao == 0 ? OperationType.CREATE : OperationType.UPDATE, documento);
    }

    /**
     * Publica a remoção de um documento com o último estado lido antes de apagar.
     *
     * @param ultimoEstado documento como estava gravado
     */
    public void removido(DocumentoBase ultimoEstado) {
        publicar(OperationType.DELETE, ultimoEstado);
    }

    private void publicar(OperationType operacao, DocumentoBase documento) {
        if (!eRaiz(documento)) {
            return;
        }
        try {
            envio.accept(Raiz.operacao(operacao, Source.BD2, DadosDaApi.de(documento)));
        } catch (RuntimeException e) {
            LOG.warn("{} {} de {} não publicada: {}", operacao, documento.getClass().getSimpleName(),
                    documento.getId(), e.getMessage(), e);
        }
    }

    private static boolean eRaiz(DocumentoBase documento) {
        return documento instanceof Pesquisador || documento instanceof Estacao || documento instanceof Evento
                || documento instanceof Observacao || documento instanceof Investigacao;
    }
}
