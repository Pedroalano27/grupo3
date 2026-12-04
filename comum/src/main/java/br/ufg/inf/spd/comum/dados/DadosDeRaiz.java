package br.ufg.inf.spd.comum.dados;

import java.time.Instant;

/**
 * Parte comum a todos os payloads de raiz: identidade, versão e datas da origem.
 */
public interface DadosDeRaiz {

    /**
     * UUID da entidade, igual nos dois bancos.
     *
     * @return o id
     */
    String id();

    /**
     * Versão da entidade no banco de origem.
     *
     * @return a versão
     */
    long versao();

    /**
     * Instante da criação na origem.
     *
     * @return o instante, em milissegundos
     */
    Instant criadoEm();

    /**
     * Instante da última alteração na origem.
     *
     * @return o instante, em milissegundos
     */
    Instant atualizadoEm();

    /**
     * Chave usada para comparar esta gravação com a do destino.
     *
     * @return a chave ({@code versao}, {@code atualizadoEm})
     */
    default ChaveDeVersao chave() {
        return new ChaveDeVersao(id(), versao(), atualizadoEm());
    }
}
