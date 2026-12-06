package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.StatusEvento;

import java.time.Instant;

/**
 * Estado de um evento na mensagem de integração.
 *
 * @param id                UUID
 * @param versao            versão na origem
 * @param criadoEm          criação na origem
 * @param atualizadoEm      última alteração na origem
 * @param codigo            código único
 * @param classificacao     classificação
 * @param status            situação
 * @param inicio            início do fenômeno
 * @param fim               fim do fenômeno, opcional
 * @param latitudeEstimada  latitude estimada, opcional
 * @param longitudeEstimada longitude estimada, opcional
 * @param magnitudePico     magnitude de pico, opcional
 */
public record EventoDados(
        String id, long versao, Instant criadoEm, Instant atualizadoEm,
        String codigo, ClassificacaoEvento classificacao, StatusEvento status, Instant inicio, Instant fim,
        Double latitudeEstimada, Double longitudeEstimada, Double magnitudePico) implements DadosDeRaiz {

    /** Valida a identidade e trunca os instantes em milissegundos. */
    public EventoDados {
        Datas.exigirRaiz(id, criadoEm, atualizadoEm);
        criadoEm = Datas.ms(criadoEm);
        atualizadoEm = Datas.ms(atualizadoEm);
        inicio = Datas.ms(inicio);
        fim = Datas.ms(fim);
    }
}
