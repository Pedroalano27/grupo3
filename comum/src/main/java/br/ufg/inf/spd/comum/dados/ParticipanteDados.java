package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;

/**
 * Participação de um pesquisador numa investigação (a associação N:M com papel).
 *
 * @param id            UUID da participação, igual nos dois bancos
 * @param pesquisadorId UUID do pesquisador
 * @param papel         LIDER ou ANALISTA
 */
public record ParticipanteDados(String id, String pesquisadorId, PapelNaInvestigacao papel) {
}
