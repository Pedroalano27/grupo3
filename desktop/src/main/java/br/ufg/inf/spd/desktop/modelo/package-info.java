/**
 * Entidades do domínio AstroTrace (o "M" do MVC), mapeadas com anotações do ORMLite.
 *
 * <p>Cada entidade estende {@link br.ufg.inf.spd.desktop.persistencia.EntidadeBase} e é
 * acessada por um {@link br.ufg.inf.spd.desktop.persistencia.Repositorio}. O
 * {@link br.ufg.inf.spd.desktop.modelo.EsquemaDominio} cria as tabelas na ordem das
 * dependências.</p>
 *
 * <p>Relações:</p>
 * <ul>
 *   <li><b>1:1</b> {@code Investigacao}-{@code Laudo}: chave estrangeira {@code UNIQUE} em
 *       {@code laudo};</li>
 *   <li><b>1:N</b> {@code Evento}-{@code Observacao}, {@code Estacao}-{@code Observacao}
 *       (câmera) e {@code Evento}-{@code Investigacao}: chave estrangeira no lado N;</li>
 *   <li><b>N:M</b> {@code Pesquisador}-{@code Investigacao}: classe de associação
 *       {@code Participacao}, com o papel.</li>
 * </ul>
 *
 * <p><b>Restrições no banco.</b> O ORMLite não gera {@code REFERENCES} nem {@code CHECK}, então
 * essas colunas usam {@code columnDefinition}. Atenção: quando há {@code columnDefinition}, o
 * ORMLite escreve só o nome da coluna seguido desse texto e ignora {@code canBeNull},
 * {@code unique} e {@code width} (conferido no ORMLite 6.1). Por isso o {@code NOT NULL} e o
 * {@code UNIQUE} dessas colunas estão dentro do próprio texto.</p>
 */
package br.ufg.inf.spd.desktop.modelo;
