package br.ufg.inf.spd.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Configuração do Spring Data MongoDB.
 *
 * <p>Liga a auditoria, que preenche {@code @CreatedDate} e {@code @LastModifiedDate} em
 * {@link br.ufg.inf.spd.api.persistencia.DocumentoBase}. As datas são truncadas em
 * milissegundos, que é a precisão do tipo {@code Date} do BSON: assim o objeto devolvido pelo
 * {@code save} tem exatamente o valor que será lido depois, e o formato coincide com o do
 * SQLite na aplicação desktop.</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableMongoAuditing(dateTimeProviderRef = "relogioDaAuditoria")
public class ConfiguracaoMongo {

    /** Construtor usado pelo Spring. */
    public ConfiguracaoMongo() {
    }

    /**
     * Fonte das datas da auditoria.
     *
     * @return instante atual truncado em milissegundos
     */
    @Bean
    public DateTimeProvider relogioDaAuditoria() {
        return () -> Optional.of(Instant.now().truncatedTo(ChronoUnit.MILLIS));
    }
}
