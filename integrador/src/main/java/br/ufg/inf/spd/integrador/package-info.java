/**
 * Integrador de entidades: middleware que escuta o Redis e replica as operações entre o SQLite
 * (aplicação desktop) e o MongoDB (API).
 *
 * <p>Etapa 1: {@link br.ufg.inf.spd.integrador.RedisListenerServer} assina o canal, valida as
 * mensagens e as entrega a um {@link br.ufg.inf.spd.integrador.ProcessadorDeOperacao}, que por
 * enquanto só registra no log. Etapa 2: transformadores, gravação nos bancos, descarte de eco e
 * fila de reprocessamento.</p>
 */
package br.ufg.inf.spd.integrador;
