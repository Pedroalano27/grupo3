/**
 * Integrador de entidades: middleware que escuta o Redis e replica as operações entre o SQLite
 * (aplicação desktop) e o MongoDB (API).
 *
 * <p>{@link br.ufg.inf.spd.integrador.RedisListenerServer} assina o canal, valida as mensagens
 * e as entrega ao {@link br.ufg.inf.spd.integrador.Integrador}, que trabalha numa thread só. O
 * {@link br.ufg.inf.spd.integrador.AplicadorDeOperacoes} converte cada operação com os
 * transformadores (pacote {@code transformacao}) e a grava no banco de destino (pacote
 * {@code destino}) só se ela for mais nova. As falhas passageiras voltam pela fila
 * {@code crud-retry}, e as definitivas vão para a {@code crud-dlq}. A
 * {@link br.ufg.inf.spd.integrador.Main} monta tudo.</p>
 */
package br.ufg.inf.spd.integrador;
