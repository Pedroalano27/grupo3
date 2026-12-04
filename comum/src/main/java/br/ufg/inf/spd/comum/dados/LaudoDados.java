package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;

import java.time.Instant;

/**
 * Laudo de uma investigação (a relação 1:1).
 *
 * @param id                 UUID do laudo, igual nos dois bancos
 * @param conclusao          texto da conclusão
 * @param classificacaoFinal classificação final do evento
 * @param confianca          confiança, de 0 a 1
 * @param emitidoEm          instante da emissão
 */
public record LaudoDados(String id, String conclusao, ClassificacaoEvento classificacaoFinal, double confianca,
                         Instant emitidoEm) {

    /** Trunca o instante em milissegundos. */
    public LaudoDados {
        emitidoEm = Datas.ms(emitidoEm);
    }
}
