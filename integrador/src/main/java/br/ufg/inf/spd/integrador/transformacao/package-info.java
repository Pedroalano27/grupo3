/**
 * Transformadores: do payload plano da mensagem para a entidade ORMLite do desktop (BD1) e
 * para o documento Spring Data da API (BD2), um por raiz de agregado.
 *
 * <p>É aqui que as diferenças entre os modelos são resolvidas: ids viram objetos
 * referenciados no ORMLite, a Observação vira a subclasse certa no MongoDB, latitude e
 * longitude viram ponto GeoJSON, e a Investigação se desdobra em linhas de participação e de
 * laudo no SQLite ou fica com as partes embutidas no MongoDB. O sentido inverso (entidade para
 * payload) fica em quem publica: {@code DadosDoDesktop} e {@code DadosDaApi}.</p>
 */
package br.ufg.inf.spd.integrador.transformacao;
