package br.ufg.inf.spd.api.persistencia;

import java.util.function.Supplier;

/**
 * Documento que embute partes com identidade própria, como os participantes e o laudo de uma
 * investigação.
 *
 * <p>No SQLite essas partes são linhas de outras tabelas, cada uma com o seu UUID. Para que a
 * sincronização da etapa 2 atualize a mesma linha, em vez de apagar e inserir outra, cada
 * parte embutida guarda esse UUID. O {@link GeradorDeId} chama {@link #completarIdsDasPartes}
 * antes de toda gravação, então nenhuma parte chega ao MongoDB sem id.</p>
 */
public interface AgregadoComPartes {

    /**
     * Preenche o id das partes embutidas que ainda não têm um.
     *
     * @param novoId fornecedor de UUIDs novos
     */
    void completarIdsDasPartes(Supplier<String> novoId);
}
