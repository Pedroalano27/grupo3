package br.ufg.inf.spd.comum.redis;

/**
 * Configuração compartilhada de acesso ao Redis.
 *
 * <p>O endereço é lido, nesta ordem, da propriedade de sistema {@value #PROPRIEDADE}
 * ({@code -Dredis.url=...}), da variável de ambiente {@value #VARIAVEL_AMBIENTE} e, se nenhuma
 * estiver definida, usa {@value #URI_PADRAO}.</p>
 */
public final class RedisConfig {

    /** Canal único de Pub/Sub usado no tutorial do integrador. */
    public static final String CRUD_CHANNEL = "crud-channel";

    /** Endereço usado quando nada é configurado. */
    public static final String URI_PADRAO = "redis://localhost:6379";

    /** Variável de ambiente com o endereço do Redis. */
    public static final String VARIAVEL_AMBIENTE = "REDIS_URL";

    /** Propriedade de sistema com o endereço do Redis (tem prioridade sobre a variável). */
    public static final String PROPRIEDADE = "redis.url";

    private RedisConfig() {
    }

    /**
     * Endereço do Redis configurado para este processo.
     *
     * @return URI no formato {@code redis://host:porta}
     */
    public static String uri() {
        return resolver(System.getProperty(PROPRIEDADE), System.getenv(VARIAVEL_AMBIENTE));
    }

    /**
     * Regra de prioridade de {@link #uri()}, separada para poder ser testada.
     *
     * @param propriedade valor da propriedade de sistema (pode ser nulo)
     * @param ambiente    valor da variável de ambiente (pode ser nulo)
     * @return o primeiro valor preenchido ou {@link #URI_PADRAO}
     */
    static String resolver(String propriedade, String ambiente) {
        if (propriedade != null && !propriedade.isBlank()) {
            return propriedade.trim();
        }
        if (ambiente != null && !ambiente.isBlank()) {
            return ambiente.trim();
        }
        return URI_PADRAO;
    }
}
