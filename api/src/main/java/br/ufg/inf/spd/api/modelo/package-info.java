/**
 * Documentos do domínio AstroTrace, mapeados com {@code @Document} do Spring Data MongoDB.
 *
 * <p>Cinco coleções, uma por raiz: {@code pesquisadores}, {@code estacoes}, {@code eventos},
 * {@code observacoes} (polimórfica: {@link br.ufg.inf.spd.api.modelo.ObservacaoVisual} e
 * {@link br.ufg.inf.spd.api.modelo.ObservacaoCamera}) e {@code investigacoes}, com
 * {@link br.ufg.inf.spd.api.modelo.Participante} e {@link br.ufg.inf.spd.api.modelo.Laudo}
 * embutidos.</p>
 *
 * <p>Relações:</p>
 * <ul>
 *   <li><b>1:1</b> investigação-laudo: documento embutido;</li>
 *   <li><b>1:N</b> evento-observação, estação-observação e evento-investigação: referência
 *       por id no lado N ({@code eventoId}, {@code estacaoId});</li>
 *   <li><b>N:M</b> pesquisador-investigação: lista embutida {@code participantes} com o id do
 *       pesquisador e o papel.</li>
 * </ul>
 *
 * <p>O MongoDB não verifica referências. Os serviços conferem se os ids apontados existem e
 * recusam remover documentos ainda referenciados, com os métodos {@code exists...} dos
 * repositórios em {@code br.ufg.inf.spd.api.repositorio}.</p>
 */
package br.ufg.inf.spd.api.modelo;
