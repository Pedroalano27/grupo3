package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.servico.ServicoEvento;
import br.ufg.inf.spd.comum.dominio.StatusEvento;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ControladorEvento.class)
@DisplayName("ControladorEvento (@WebMvcTest)")
class ControladorEventoTest {

    private static final String BASE = "/api/eventos";
    private static final Instant DE = Instant.parse("2026-11-01T00:00:00Z");
    private static final Instant ATE = Instant.parse("2026-11-30T23:59:59Z");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ServicoEvento servico;

    @Test
    @DisplayName("GET sem parâmetro lista todos, sem filtro")
    void semParametro() throws Exception {
        when(servico.listar()).thenReturn(List.of());

        mvc.perform(get(BASE)).andExpect(status().isOk());
        verify(servico).listar();
        verify(servico, never()).listarPor(any(), any(), any());
    }

    @Test
    @DisplayName("GET ?status= aceita minúsculas e deixa o período em aberto")
    void soStatus() throws Exception {
        when(servico.listarPor(StatusEvento.ABERTO, null, null)).thenReturn(List.of());

        mvc.perform(get(BASE).param("status", "aberto")).andExpect(status().isOk());
        verify(servico).listarPor(StatusEvento.ABERTO, null, null);
    }

    @Test
    @DisplayName("GET com os três filtros repassa status e período")
    void tresFiltros() throws Exception {
        when(servico.listarPor(StatusEvento.CONFIRMADO, DE, ATE)).thenReturn(List.of());

        mvc.perform(get(BASE).param("status", "CONFIRMADO").param("de", DE.toString()).param("ate", ATE.toString()))
                .andExpect(status().isOk());
        verify(servico).listarPor(StatusEvento.CONFIRMADO, DE, ATE);
    }

    @Test
    @DisplayName("GET só com de filtra a partir do instante")
    void soDe() throws Exception {
        mvc.perform(get(BASE).param("de", DE.toString())).andExpect(status().isOk());
        verify(servico).listarPor(isNull(), any(Instant.class), isNull());
    }

    @Test
    @DisplayName("status fora da enumeração responde 400 com as opções válidas")
    void statusInvalido() throws Exception {
        mvc.perform(get(BASE).param("status", "PENDENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parametro").value("status"))
                .andExpect(jsonPath("$.detail").value(containsString("CONFIRMADO")));
        verifyNoInteractions(servico);
    }

    @Test
    @DisplayName("data fora do ISO-8601 responde 400")
    void dataInvalida() throws Exception {
        mvc.perform(get(BASE).param("de", "01/11/2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parametro").value("de"));
    }

    @Test
    @DisplayName("período invertido responde 400")
    void periodoInvertido() throws Exception {
        mvc.perform(get(BASE).param("de", ATE.toString()).param("ate", DE.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parametro").value("ate"));
        verifyNoInteractions(servico);
    }

    @Test
    @DisplayName("POST com fim antes do início responde 400")
    void fimAntesDoInicio() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"codigo":"AT-2026-0001","classificacao":"BOLIDO",
                         "inicio":"2026-11-30T23:41:12Z","fim":"2026-11-30T23:41:00Z"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.periodoValido").exists());
        verifyNoInteractions(servico);
    }
}
