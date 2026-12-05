package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.servico.ServicoEstacao;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ControladorEstacao.class)
@DisplayName("ControladorEstacao (@WebMvcTest)")
class ControladorEstacaoTest {

    private static final String PROXIMAS = "/api/estacoes/proximas";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ServicoEstacao servico;

    @Test
    @DisplayName("GET /proximas repassa centro e raio")
    void proximas() throws Exception {
        Estacao estacao = new Estacao("go-01", "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY);
        when(servico.listarProximas(-16.68, -49.25, 50)).thenReturn(List.of(estacao));

        mvc.perform(get(PROXIMAS).param("lat", "-16.68").param("lon", "-49.25").param("raioKm", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].codigo").value("GO-01"))
                .andExpect(jsonPath("$[0].localizacao").doesNotExist());
        verify(servico).listarProximas(-16.68, -49.25, 50);
    }

    @Test
    @DisplayName("GET /proximas sem o raio responde 400 apontando o parâmetro")
    void semRaio() throws Exception {
        mvc.perform(get(PROXIMAS).param("lat", "-16.68").param("lon", "-49.25"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Parâmetro inválido"))
                .andExpect(jsonPath("$.parametro").value("raioKm"));
        verifyNoInteractions(servico);
    }

    @Test
    @DisplayName("GET /proximas com latitude fora de -90..90 responde 400")
    void latitudeForaDaFaixa() throws Exception {
        mvc.perform(get(PROXIMAS).param("lat", "91").param("lon", "-49.25").param("raioKm", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parametro").value("lat"));
    }

    @Test
    @DisplayName("GET /proximas com número mal escrito responde 400")
    void numeroInvalido() throws Exception {
        mvc.perform(get(PROXIMAS).param("lat", "-16,68").param("lon", "-49.25").param("raioKm", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parametro").value("lat"));
    }

    @Test
    @DisplayName("POST com longitude fora da faixa responde 400 no campo")
    void longitudeInvalida() throws Exception {
        mvc.perform(post("/api/estacoes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"codigo":"GO-01","nome":"Goiânia","latitude":-16.68,"longitude":-190,
                         "tipo":"CAMERA_ALL_SKY"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.longitude").exists());
        verifyNoInteractions(servico);
    }
}
