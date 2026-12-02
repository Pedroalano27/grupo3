/**
 * Camada de persistência da aplicação desktop, com ORMLite sobre SQLite.
 *
 * <ul>
 *   <li>{@link br.ufg.inf.spd.desktop.persistencia.BancoDeDados}: conexão e fábrica de repositórios;</li>
 *   <li>{@link br.ufg.inf.spd.desktop.persistencia.EntidadeBase}: id UUID, datas e versão comuns;</li>
 *   <li>{@link br.ufg.inf.spd.desktop.persistencia.Repositorio}: CRUD genérico com avisos de gravação;</li>
 *   <li>{@link br.ufg.inf.spd.desktop.persistencia.InstantPersister}: suporte a {@link java.time.Instant}.</li>
 * </ul>
 *
 * <h2>Relacionamentos com ORMLite</h2>
 * <ul>
 *   <li><b>1:1 e N:1</b>: campo com {@code @DatabaseField(foreign = true)};</li>
 *   <li><b>1:N</b>: o lado "muitos" tem o campo estrangeiro; o lado "um" pode ter uma
 *       {@code @ForeignCollectionField};</li>
 *   <li><b>N:M</b>: uma entidade de associação com dois campos estrangeiros.</li>
 * </ul>
 *
 * <p>O ORMLite não gera a restrição {@code REFERENCES} no SQLite. Para que o banco recuse ids
 * inexistentes, declare a coluna com {@code columnDefinition}, por exemplo
 * {@code columnDefinition = "VARCHAR(36) NOT NULL REFERENCES categoria(id) ON DELETE RESTRICT"}.
 * Os testes desta camada mostram o padrão.</p>
 */
package br.ufg.inf.spd.desktop.persistencia;
