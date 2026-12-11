package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.Source;

import java.util.Map;
import java.util.Optional;

/**
 * Leitura de um dos bancos para a reconciliação: as chaves de versão de todas as entidades de
 * uma raiz e o payload de uma delas, no mesmo formato que a origem publicaria.
 */
public interface LeitorDeBanco {

    /**
     * Banco lido.
     *
     * @return {@code BD1} (SQLite) ou {@code BD2} (MongoDB)
     */
    Source banco();

    /**
     * Chave de versão de cada entidade gravada da raiz.
     *
     * @param raiz raiz
     * @return id → chave ({@code versao}, {@code atualizadoEm})
     */
    Map<String, ChaveDeVersao> chaves(Raiz raiz);

    /**
     * Payload da entidade, como a origem o publicaria.
     *
     * @param raiz raiz
     * @param id   UUID da entidade
     * @return o payload, ou vazio se a entidade não existe (mais)
     */
    Optional<DadosDeRaiz> ler(Raiz raiz, String id);
}
