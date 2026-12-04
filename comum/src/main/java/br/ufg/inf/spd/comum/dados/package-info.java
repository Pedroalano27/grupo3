/**
 * Estado das entidades que viaja no campo {@code data} da
 * {@link br.ufg.inf.spd.comum.mensagem.CrudOperation}: um {@code record} plano por raiz de
 * agregado (Pesquisador, Estação, Evento, Observação e Investigação).
 *
 * <p>Os nomes de campo são os da API e as referências vão como ids ({@code eventoId},
 * {@code estacaoId}, {@code pesquisadorId}). Todo payload traz {@code id}, {@code versao},
 * {@code criadoEm} e {@code atualizadoEm}, que o integrador usa para decidir se a operação é
 * mais nova que o que o destino já tem ({@link br.ufg.inf.spd.comum.dados.ChaveDeVersao}). Os
 * instantes são truncados em milissegundos, a precisão que o SQLite e o MongoDB guardam, para
 * que a mesma gravação tenha a mesma chave dos dois lados.</p>
 */
package br.ufg.inf.spd.comum.dados;
