package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.InvalidMessageException;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.integrador.destino.Destino;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Aplica cada operação no banco oposto ao de origem: BD1 → MongoDB, BD2 → SQLite.
 *
 * <p>Regras, na ordem:</p>
 * <ol>
 *   <li>{@code entity} precisa ser uma das cinco raízes, e o {@code data}, o payload dela com o
 *       mesmo id de {@code entityId}; senão a mensagem é inválida.</li>
 *   <li>{@code DELETE}: remove no destino se a chave gravada lá for igual ou mais antiga e
 *       registra o tombstone com a chave da remoção.</li>
 *   <li>{@code CREATE} e {@code UPDATE} são tratados igual (gravar se mais novo): se houver um
 *       tombstone e a chave da mensagem não for maior que a dele, a mensagem é descartada; senão
 *       o destino grava se a chave for maior que a dele.</li>
 * </ol>
 * <p>O integrador grava direto no banco, sem passar pelos repositórios do desktop nem pelos
 * eventos da API: por isso a gravação dele não gera uma nova mensagem (sem eco).</p>
 */
public class AplicadorDeOperacoes implements ProcessadorDeOperacao {

    private static final Logger LOG = LoggerFactory.getLogger(AplicadorDeOperacoes.class);

    private final Map<Source, Destino> destinos = new EnumMap<>(Source.class);
    private final Tombstones tombstones;

    /**
     * Cria o aplicador.
     *
     * @param destinos   um destino para cada banco (BD1 e BD2)
     * @param tombstones registro das remoções
     */
    public AplicadorDeOperacoes(List<Destino> destinos, Tombstones tombstones) {
        for (Destino destino : destinos) {
            this.destinos.put(destino.banco(), destino);
        }
        if (this.destinos.size() != Source.values().length) {
            throw new IllegalArgumentException("informe um destino para cada banco");
        }
        this.tombstones = Objects.requireNonNull(tombstones, "tombstones");
    }

    @Override
    public void processar(CrudOperation operacao) {
        aplicar(operacao);
    }

    /**
     * Aplica a operação no banco oposto ao de origem.
     *
     * @param operacao mensagem recebida
     * @return o que aconteceu
     * @throws InvalidMessageException se a entidade ou o payload forem inválidos
     * @throws RuntimeException        se o destino falhar (quem chama decide se tenta de novo)
     */
    public Resultado aplicar(CrudOperation operacao) {
        Raiz raiz = Raiz.daEntidade(operacao.entity());
        Destino destino = destinos.get(operacao.source().oposta());
        Resultado resultado;
        String versao;
        if (operacao.operation() == OperationType.DELETE) {
            ChaveDeVersao chave = Raiz.lerChave(operacao.data());
            exigirMesmoId(operacao, chave.id());
            resultado = destino.remover(raiz, chave) ? Resultado.REMOVIDA : Resultado.REMOCAO_SEM_EFEITO;
            tombstones.registrar(raiz, chave);
            versao = String.valueOf(chave.versao());
        } else {
            DadosDeRaiz dados = raiz.ler(operacao.data());
            exigirMesmoId(operacao, dados.id());
            Optional<ChaveDeVersao> remocao = tombstones.buscar(raiz, dados.id());
            if (remocao.isPresent() && !dados.chave().maiorQue(remocao.get())) {
                resultado = Resultado.DESCARTADA_REMOVIDA;
            } else {
                resultado = destino.gravar(dados) ? Resultado.APLICADA : Resultado.DESCARTADA_DESTINO_MAIS_NOVO;
            }
            versao = String.valueOf(dados.versao());
        }
        LOG.info("{} (versão {}) em {}: {}", operacao.resumo(), versao, destino.banco(), resultado.descricao());
        return resultado;
    }

    private static void exigirMesmoId(CrudOperation operacao, String idDosDados) {
        if (!operacao.entityId().equals(idDosDados)) {
            throw new InvalidMessageException("entityId " + operacao.entityId() + " diferente do id do data: "
                    + idDosDados);
        }
    }

    /** O que aconteceu com uma operação. */
    public enum Resultado {
        /** Gravada no destino. */
        APLICADA("aplicada"),
        /** Removida do destino. */
        REMOVIDA("removida"),
        /** O destino já tinha uma chave maior (ou igual, no MongoDB). */
        DESCARTADA_DESTINO_MAIS_NOVO("descartada, o destino é mais novo"),
        /** A entidade foi removida depois desta gravação. */
        DESCARTADA_REMOVIDA("descartada, a entidade foi removida"),
        /** Nada a remover: não existia ou foi alterada depois. */
        REMOCAO_SEM_EFEITO("nada removido, não existia ou foi alterada depois");

        private final String descricao;

        Resultado(String descricao) {
            this.descricao = descricao;
        }

        /**
         * Texto para o log.
         *
         * @return a descrição
         */
        public String descricao() {
            return descricao;
        }
    }
}
