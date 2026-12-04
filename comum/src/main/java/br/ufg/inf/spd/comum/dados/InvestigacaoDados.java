package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.dominio.StatusInvestigacao;

import java.time.Instant;
import java.util.List;

/**
 * Estado de uma investigação na mensagem de integração: o agregado inteiro, com a equipe e o
 * laudo. A versão e as datas são as da raiz; as partes não viajam sozinhas.
 *
 * @param id            UUID
 * @param versao        versão da raiz na origem
 * @param criadoEm      criação na origem
 * @param atualizadoEm  última alteração na origem
 * @param titulo        título
 * @param eventoId      evento investigado
 * @param status        situação
 * @param abertaEm      abertura
 * @param participantes equipe; nunca {@code null}
 * @param laudo         laudo, ou {@code null} se ainda não houver
 */
public record InvestigacaoDados(
        String id, long versao, Instant criadoEm, Instant atualizadoEm,
        String titulo, String eventoId, StatusInvestigacao status, Instant abertaEm,
        List<ParticipanteDados> participantes, LaudoDados laudo) implements DadosDeRaiz {

    /** Valida a identidade, trunca os instantes em milissegundos e copia a equipe. */
    public InvestigacaoDados {
        Datas.exigirRaiz(id, criadoEm, atualizadoEm);
        criadoEm = Datas.ms(criadoEm);
        atualizadoEm = Datas.ms(atualizadoEm);
        abertaEm = Datas.ms(abertaEm);
        participantes = participantes == null ? List.of() : List.copyOf(participantes);
    }
}
