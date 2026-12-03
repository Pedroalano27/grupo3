package br.ufg.inf.spd.api;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ponto de entrada da API RESTful.
 *
 * <p>Configurações específicas de MongoDB ficam em
 * {@link br.ufg.inf.spd.api.config.ConfiguracaoMongo}, e não aqui, para que os testes de fatia
 * ({@code @WebMvcTest}) possam subir só a camada web sem exigir o MongoDB.</p>
 */
@SpringBootApplication
@OpenAPIDefinition(info = @Info(
        title = "SPD - API",
        version = "0.1.0",
        description = "API RESTful do projeto final de Software para Persistência de Dados "
                + "(Spring Boot + MongoDB). Erros no formato Problem Details (RFC 9457)."))
public class ApiApplication {

    /**
     * Inicia a API.
     *
     * @param args argumentos de linha de comando
     */
    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }
}
