package br.ufg.inf.spd.comum.mensagem;

import java.time.Instant;
import java.util.Objects;

/**
 * Mensagem publicada no canal {@code crud-channel} do Redis sempre que uma entidade é
 * criada, alterada ou removida em um dos bancos.
 *
 * <p>Os campos {@code entity}, {@code operation}, {@code source}, {@code data} e
 * {@code timestamp} vêm do tutorial do integrador. O campo {@code entityId} foi acrescentado
 * pelo projeto: é o UUID que identifica a mesma entidade nos dois bancos (ver
 * {@code docs/decisoes.md}). Sem ele, um {@code DELETE} não teria como dizer qual
 * documento remover no MongoDB, já que os IDs gerados por cada banco são diferentes.</p>
 *
 * <p>É um {@code record}: imutável, com {@code equals}/{@code hashCode} por valor. O
 * construtor valida os campos, inclusive quando a mensagem é lida do JSON, então uma
 * {@code CrudOperation} existente é sempre válida.</p>
 *
 * @param entity    nome da entidade (por exemplo {@code "Pesquisador"}); obrigatório
 * @param operation tipo da operação; obrigatório
 * @param source    banco onde a operação aconteceu; obrigatório
 * @param entityId  UUID da entidade, igual nos dois bancos; obrigatório
 * @param data      estado da entidade em JSON; obrigatório em {@code CREATE} e {@code UPDATE},
 *                  opcional em {@code DELETE}
 * @param timestamp instante da operação na origem; obrigatório
 */
public record CrudOperation(
        String entity,
        OperationType operation,
        Source source,
        String entityId,
        String data,
        Instant timestamp) {

    /**
     * Valida os campos da mensagem.
     *
     * @throws IllegalArgumentException se algum campo obrigatório estiver ausente ou vazio
     */
    public CrudOperation {
        exigirTexto(entity, "entity");
        exigir(operation, "operation");
        exigir(source, "source");
        exigirTexto(entityId, "entityId");
        exigir(timestamp, "timestamp");
        if (operation != OperationType.DELETE) {
            exigirTexto(data, "data");
        }
    }

    /**
     * Cria a mensagem de uma inserção, com o instante atual.
     *
     * @param entity   nome da entidade
     * @param source   banco de origem
     * @param entityId UUID da entidade
     * @param data     estado da entidade em JSON
     * @return a mensagem
     */
    public static CrudOperation create(String entity, Source source, String entityId, String data) {
        return new CrudOperation(entity, OperationType.CREATE, source, entityId, data, Instant.now());
    }

    /**
     * Cria a mensagem de uma alteração, com o instante atual.
     *
     * @param entity   nome da entidade
     * @param source   banco de origem
     * @param entityId UUID da entidade
     * @param data     novo estado da entidade em JSON
     * @return a mensagem
     */
    public static CrudOperation update(String entity, Source source, String entityId, String data) {
        return new CrudOperation(entity, OperationType.UPDATE, source, entityId, data, Instant.now());
    }

    /**
     * Cria a mensagem de uma remoção, com o instante atual e sem {@code data}.
     *
     * @param entity   nome da entidade
     * @param source   banco de origem
     * @param entityId UUID da entidade removida
     * @return a mensagem
     */
    public static CrudOperation delete(String entity, Source source, String entityId) {
        return new CrudOperation(entity, OperationType.DELETE, source, entityId, null, Instant.now());
    }

    private static void exigir(Object valor, String campo) {
        if (valor == null) {
            throw new IllegalArgumentException("campo obrigatório ausente: " + campo);
        }
    }

    private static void exigirTexto(String valor, String campo) {
        exigir(valor, campo);
        if (valor.isBlank()) {
            throw new IllegalArgumentException("campo obrigatório vazio: " + campo);
        }
    }

    /**
     * Texto curto para logs, sem o conteúdo de {@code data}.
     *
     * @return por exemplo {@code "CREATE Pesquisador 3f2a... (BD1)"}
     */
    public String resumo() {
        return operation + " " + entity + " " + entityId + " (" + source + ")";
    }

    @Override
    public String toString() {
        return "CrudOperation[" + resumo() + ", timestamp=" + timestamp
                + ", data=" + Objects.toString(data, "-") + "]";
    }
}
