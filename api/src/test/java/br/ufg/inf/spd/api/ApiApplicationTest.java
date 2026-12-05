package br.ufg.inf.spd.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sobe o contexto completo sem acessar o MongoDB (o driver só conecta na primeira consulta;
 * a criação automática de índices fica desligada aqui, senão a partida tentaria conectar),
 * para conferir a configuração e a documentação OpenAPI.
 */
@SpringBootTest(properties = "spring.data.mongodb.auto-index-creation=false")
@AutoConfigureMockMvc
@DisplayName("ApiApplication (contexto completo, sem MongoDB)")
class ApiApplicationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("a especificação OpenAPI lista os endpoints do ControladorCrud")
    void openApi() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("SPD - API"))
                .andExpect(jsonPath("$.paths['/api/exemplos']").exists())
                .andExpect(jsonPath("$.paths['/api/exemplos/{id}']").exists());
    }

    @Test
    @DisplayName("a especificação OpenAPI mostra as consultas próprias e o subrecurso do laudo")
    void openApiDoDominio() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/eventos'].get.parameters[*].name",
                        containsInAnyOrder("status", "de", "ate")))
                .andExpect(jsonPath("$.paths['/api/pesquisadores'].get.parameters[*].name",
                        containsInAnyOrder("instituicao")))
                .andExpect(jsonPath("$.paths['/api/investigacoes'].get.parameters[*].name",
                        containsInAnyOrder("pesquisadorId")))
                .andExpect(jsonPath("$.paths['/api/estacoes/proximas'].get.parameters[*].name",
                        containsInAnyOrder("lat", "lon", "raioKm")))
                .andExpect(jsonPath("$.paths['/api/observacoes/proximas'].get.parameters[*].name",
                        containsInAnyOrder("lat", "lon", "raioKm", "de", "ate")))
                .andExpect(jsonPath("$.paths['/api/investigacoes/{id}/laudo'].put").exists())
                .andExpect(jsonPath("$.paths['/api/investigacoes/{id}/laudo'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/observacoes'].get.parameters").doesNotExist());
    }

    @Test
    @DisplayName("a Swagger UI está publicada")
    void swaggerUi() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
    }
}
