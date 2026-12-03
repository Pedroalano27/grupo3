package br.ufg.inf.spd.desktop.persistencia;

import com.j256.ormlite.field.FieldType;
import com.j256.ormlite.field.SqlType;
import com.j256.ormlite.field.types.StringType;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Persister do ORMLite para {@link Instant}, que o ORMLite 6.1 não suporta nativamente.
 *
 * <p>Grava como texto ISO-8601 em UTC com milissegundos e largura fixa
 * ({@code 2026-11-25T23:10:00.123Z}). O formato fixo mantém a ordenação alfabética igual à
 * cronológica, então {@code ORDER BY criado_em} funciona direto no SQLite, e o texto continua
 * legível em qualquer visualizador de banco. A precisão de milissegundos é a mesma do tipo
 * {@code Date} do MongoDB, o que evita diferenças ao comparar os dois bancos.</p>
 *
 * <p>Uso: {@code @DatabaseField(persisterClass = InstantPersister.class)}.</p>
 */
public final class InstantPersister extends StringType {

    private static final InstantPersister INSTANCIA = new InstantPersister();

    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private InstantPersister() {
        super(SqlType.STRING, new Class<?>[] {Instant.class});
    }

    /**
     * Instância única, procurada pelo ORMLite por reflexão.
     *
     * @return o persister
     */
    public static InstantPersister getSingleton() {
        return INSTANCIA;
    }

    /**
     * Converte um instante para o texto gravado no banco.
     *
     * @param instante valor a converter (pode ser nulo)
     * @return texto no formato {@code uuuu-MM-dd'T'HH:mm:ss.SSS'Z'}, ou nulo
     */
    public static String formatar(Instant instante) {
        return instante == null ? null : FORMATO.format(instante);
    }

    /**
     * Converte o texto gravado no banco para um instante. Aceita qualquer ISO-8601 em UTC,
     * com ou sem fração de segundo.
     *
     * @param texto valor lido (pode ser nulo)
     * @return o instante, ou nulo
     * @throws DateTimeParseException se o texto não for uma data ISO-8601
     */
    public static Instant interpretar(String texto) {
        return texto == null ? null : Instant.parse(texto);
    }

    @Override
    public Object javaToSqlArg(FieldType fieldType, Object javaObject) {
        return formatar((Instant) javaObject);
    }

    @Override
    public Object sqlArgToJava(FieldType fieldType, Object sqlArg, int columnPos) throws SQLException {
        try {
            return interpretar((String) sqlArg);
        } catch (DateTimeParseException e) {
            throw new SQLException("valor de data inválido na coluna " + fieldType.getColumnName()
                    + ": " + sqlArg, e);
        }
    }

    @Override
    public boolean isValidForVersion() {
        return false;
    }
}
