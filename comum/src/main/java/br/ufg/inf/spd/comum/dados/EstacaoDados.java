package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.dominio.TipoEstacao;

import java.time.Instant;

/**
 * Estado de uma estação na mensagem de integração. A posição vai em latitude e longitude; o
 * ponto GeoJSON da API é recalculado no destino.
 *
 * @param id           UUID
 * @param versao       versão na origem
 * @param criadoEm     criação na origem
 * @param atualizadoEm última alteração na origem
 * @param codigo       código único
 * @param nome         nome
 * @param latitude     latitude em graus
 * @param longitude    longitude em graus
 * @param altitudeM    altitude em metros, opcional
 * @param tipo         tipo de câmera
 * @param ativa        se a estação está em operação
 */
public record EstacaoDados(
        String id, long versao, Instant criadoEm, Instant atualizadoEm,
        String codigo, String nome, double latitude, double longitude, Double altitudeM,
        TipoEstacao tipo, boolean ativa) implements DadosDeRaiz {

    /** Valida a identidade e trunca os instantes em milissegundos. */
    public EstacaoDados {
        Datas.exigirRaiz(id, criadoEm, atualizadoEm);
        criadoEm = Datas.ms(criadoEm);
        atualizadoEm = Datas.ms(atualizadoEm);
    }
}
