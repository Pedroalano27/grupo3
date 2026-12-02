/**
 * Base dos documentos do MongoDB (ODM com Spring Data MongoDB).
 *
 * <h2>Relacionamentos em MongoDB</h2>
 * <ul>
 *   <li><b>1:1 e 1:N pequenos</b>: documento embutido (campo do tipo de outra classe ou lista),
 *       lido e gravado junto com o documento pai;</li>
 *   <li><b>1:N grandes e N:M</b>: referência por id (lista de UUIDs) ou {@code @DocumentReference},
 *       resolvida em uma segunda consulta.</li>
 * </ul>
 * <p>A escolha entre embutir e referenciar é a principal decisão de modelagem do lado NoSQL e
 * deve ser justificada na Seção 4 da documentação.</p>
 */
package br.ufg.inf.spd.api.persistencia;
