package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;

import java.time.Instant;

/**
 * Estado de um pesquisador na mensagem de integração.
 *
 * @param id           UUID
 * @param versao       versão na origem
 * @param criadoEm     criação na origem
 * @param atualizadoEm última alteração na origem
 * @param nome         nome
 * @param email        e-mail, único nos dois bancos
 * @param instituicao  instituição
 * @param area         área de pesquisa
 */
public record PesquisadorDados(
        String id, long versao, Instant criadoEm, Instant atualizadoEm,
        String nome, String email, String instituicao, AreaDePesquisa area) implements DadosDeRaiz {

    /** Valida a identidade e trunca os instantes em milissegundos. */
    public PesquisadorDados {
        Datas.exigirRaiz(id, criadoEm, atualizadoEm);
        criadoEm = Datas.ms(criadoEm);
        atualizadoEm = Datas.ms(atualizadoEm);
    }
}
