/**
 * Enumerações do domínio AstroTrace, compartilhadas pela aplicação desktop, pela API e pelo
 * integrador.
 *
 * <p>Ficam no módulo {@code comum} para que os dois bancos gravem exatamente os mesmos
 * valores: o integrador da etapa 2 copia esses campos de um banco para o outro sem
 * tradução. Os dois bancos guardam o nome da constante ({@code BOLIDO}), nunca a posição,
 * então reordenar as constantes não corrompe dados.</p>
 *
 * <p>Diferente do pacote {@code mensagem}, que usa os nomes em inglês do tutorial do
 * professor, este pacote usa os nomes do domínio, em português.</p>
 */
package br.ufg.inf.spd.comum.dominio;
