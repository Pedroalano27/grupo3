package br.ufg.inf.spd.comum.mensagem;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.time.Instant;
import java.util.Objects;

/**
 * Converte {@link CrudOperation} para JSON e de volta, com Gson (a mesma biblioteca do
 * tutorial do integrador).
 *
 * <p>Formato produzido:</p>
 * <pre>{@code
 * {"entity":"Pesquisador","operation":"CREATE","source":"BD1",
 *  "entityId":"3f2a...","data":"{\"titulo\":\"Casa\"}","timestamp":"2026-11-25T23:10:00.123Z"}
 * }</pre>
 *
 * <p>O {@code timestamp} vai como texto ISO-8601 em UTC. O Gson não sabe serializar
 * {@link Instant} sozinho no Java 17 (o acesso por reflexão a {@code java.time} é bloqueado),
 * por isso há um adaptador próprio.</p>
 *
 * <p>Os métodos {@link #dataToJson(Object)} e {@link #dataFromJson(String, Class)} usam a
 * mesma configuração para o conteúdo do campo {@code data}, garantindo que datas tenham o
 * mesmo formato no envelope e na entidade.</p>
 */
public final class CrudOperationCodec {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(Instant.class, new InstantAdapter().nullSafe())
            .disableHtmlEscaping()
            .create();

    private CrudOperationCodec() {
    }

    /**
     * Serializa a operação para o JSON publicado no Redis.
     *
     * @param operation operação a serializar
     * @return JSON em uma linha
     */
    public static String toJson(CrudOperation operation) {
        Objects.requireNonNull(operation, "operation");
        return GSON.toJson(operation);
    }

    /**
     * Lê uma operação recebida do Redis.
     *
     * @param json texto recebido
     * @return a operação, já validada
     * @throws InvalidMessageException se o texto não for uma operação válida
     */
    public static CrudOperation fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new InvalidMessageException("mensagem vazia");
        }
        CrudOperation operation;
        try {
            operation = GSON.fromJson(json, CrudOperation.class);
        } catch (RuntimeException e) {
            throw new InvalidMessageException("mensagem inválida: " + causaRaiz(e).getMessage(), e);
        }
        if (operation == null) {
            throw new InvalidMessageException("mensagem vazia: " + json);
        }
        return operation;
    }

    /**
     * Serializa o estado de uma entidade para o campo {@code data}.
     *
     * @param entidade objeto a serializar
     * @return JSON da entidade
     */
    public static String dataToJson(Object entidade) {
        Objects.requireNonNull(entidade, "entidade");
        return GSON.toJson(entidade);
    }

    /**
     * Lê o campo {@code data} de volta para um objeto.
     *
     * @param data   JSON da entidade
     * @param classe classe de destino
     * @param <T>    tipo de destino
     * @return o objeto lido
     * @throws InvalidMessageException se o JSON não puder ser convertido
     */
    public static <T> T dataFromJson(String data, Class<T> classe) {
        try {
            return GSON.fromJson(data, classe);
        } catch (RuntimeException e) {
            throw new InvalidMessageException("data inválido para " + classe.getSimpleName()
                    + ": " + causaRaiz(e).getMessage(), e);
        }
    }

    private static Throwable causaRaiz(Throwable erro) {
        Throwable atual = erro;
        while (atual.getCause() != null && atual.getCause() != atual) {
            atual = atual.getCause();
        }
        return atual;
    }

    /** Grava {@link Instant} como texto ISO-8601 (por exemplo {@code 2026-11-25T23:10:00Z}). */
    private static final class InstantAdapter extends TypeAdapter<Instant> {

        @Override
        public void write(JsonWriter out, Instant value) throws IOException {
            out.value(value.toString());
        }

        @Override
        public Instant read(JsonReader in) throws IOException {
            return Instant.parse(in.nextString());
        }
    }
}
