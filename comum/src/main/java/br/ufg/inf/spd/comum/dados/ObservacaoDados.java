package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.dominio.TipoObservacao;

import java.time.Instant;

/**
 * Estado de uma observação na mensagem de integração: uma estrutura só para os dois tipos,
 * como a tabela única do SQLite. Os campos do outro tipo vão nulos.
 *
 * @param id                UUID
 * @param versao            versão na origem
 * @param criadoEm          criação na origem
 * @param atualizadoEm      última alteração na origem
 * @param tipo              VISUAL ou CAMERA
 * @param ocorridaEm        instante do fenômeno
 * @param latitude          latitude em graus
 * @param longitude         longitude em graus
 * @param descricao         descrição, opcional
 * @param eventoId          evento associado, opcional
 * @param observador        apelido do observador (VISUAL)
 * @param magnitudeEstimada magnitude estimada (VISUAL), opcional
 * @param cor               cor (VISUAL), opcional
 * @param duracaoSegundos   duração em segundos (VISUAL), opcional
 * @param estacaoId         estação que gravou (CAMERA)
 * @param urlVideo          endereço do vídeo (CAMERA)
 * @param quadros           quantidade de quadros (CAMERA), opcional
 * @param fps               quadros por segundo (CAMERA), opcional
 */
public record ObservacaoDados(
        String id, long versao, Instant criadoEm, Instant atualizadoEm,
        TipoObservacao tipo, Instant ocorridaEm, double latitude, double longitude, String descricao,
        String eventoId,
        String observador, Double magnitudeEstimada, String cor, Double duracaoSegundos,
        String estacaoId, String urlVideo, Integer quadros, Double fps) implements DadosDeRaiz {

    /** Valida a identidade e trunca os instantes em milissegundos. */
    public ObservacaoDados {
        Datas.exigirRaiz(id, criadoEm, atualizadoEm);
        criadoEm = Datas.ms(criadoEm);
        atualizadoEm = Datas.ms(atualizadoEm);
        ocorridaEm = Datas.ms(ocorridaEm);
    }
}
