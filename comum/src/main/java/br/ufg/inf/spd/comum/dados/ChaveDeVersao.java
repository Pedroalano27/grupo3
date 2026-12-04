package br.ufg.inf.spd.comum.dados;

import java.time.Instant;
import java.util.Objects;

/**
 * Chave de comparação entre duas gravações da mesma entidade: primeiro a {@code versao}, e no
 * empate o {@code atualizadoEm}.
 *
 * <p>Também lê o {@code data} de um {@code DELETE}: o JSON de qualquer payload tem estes três
 * campos, e os demais são ignorados.</p>
 *
 * @param id           UUID da entidade
 * @param versao       versão na origem
 * @param atualizadoEm instante da última alteração na origem, em milissegundos
 */
public record ChaveDeVersao(String id, long versao, Instant atualizadoEm) {

    /**
     * Valida a chave e trunca o instante em milissegundos.
     *
     * @throws IllegalArgumentException se o id faltar
     * @throws NullPointerException     se o instante faltar
     */
    public ChaveDeVersao {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id obrigatório");
        }
        atualizadoEm = Datas.ms(Objects.requireNonNull(atualizadoEm, "atualizadoEm"));
    }

    /**
     * Diz se esta chave é estritamente maior que a outra.
     *
     * @param outra chave comparada
     * @return {@code true} se a versão for maior, ou igual com {@code atualizadoEm} posterior
     */
    public boolean maiorQue(ChaveDeVersao outra) {
        Objects.requireNonNull(outra, "outra");
        if (versao != outra.versao) {
            return versao > outra.versao;
        }
        return atualizadoEm.isAfter(outra.atualizadoEm);
    }
}
