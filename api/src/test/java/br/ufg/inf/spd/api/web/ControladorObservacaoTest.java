package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.ObservacaoVisual;
import br.ufg.inf.spd.api.servico.ReferenciaInexistenteException;
import br.ufg.inf.spd.api.servico.ServicoObservacao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ControladorObservacao.class)
@DisplayName("ControladorObservacao (@WebMvcTest)")
class ControladorObservacaoTest {

    private static final String BASE = "/api/observacoes";
    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12Z");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ServicoObservacao servico;

    @Test
    @DisplayName("POST com tipo VISUAL cria a subclasse certa")
    void criarVisual() throws Exception {
        ObservacaoVisual gravada = new ObservacaoVisual(MOMENTO, -16.68, -49.25, "astro_go");
        gravada.setId("o1");
        when(servico.criar(any(Observacao.class))).thenReturn(gravada);

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"tipo":"VISUAL","ocorridaEm":"2026-11-30T23:41:12Z","latitude":-16.68,
                         "longitude":-49.25,"observador":"astro_go","cor":"verde"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("VISUAL"));
        ArgumentCaptor<Observacao> recebida = ArgumentCaptor.forClass(Observacao.class);
        verify(servico).criar(recebida.capture());
        assertThat(recebida.getValue()).isInstanceOf(ObservacaoVisual.class);
    }

    @Test
    @DisplayName("POST de câmera com vídeo fora de http/https responde 400 no campo urlVideo")
    void videoSemHttp() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"tipo":"CAMERA","ocorridaEm":"2026-11-30T23:41:12Z","latitude":-16.68,
                         "longitude":-49.25,"estacaoId":"e1","urlVideo":"file:///c:/video.mp4"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.urlVideo").value("deve ser um endereço http ou https"));
        verifyNoInteractions(servico);
    }

    @Test
    @DisplayName("POST de câmera com estação inexistente responde 422")
    void estacaoInexistente() throws Exception {
        when(servico.criar(any(Observacao.class)))
                .thenThrow(new ReferenciaInexistenteException(ObservacaoCamera.CAMPO_ESTACAO_ID, "e9"));

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"tipo":"CAMERA","ocorridaEm":"2026-11-30T23:41:12Z","latitude":-16.68,
                         "longitude":-49.25,"estacaoId":"e9","urlVideo":"https://exemplo.org/v.mp4"}"""))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.campo").value("estacaoId"));
    }

    @Test
    @DisplayName("GET /proximas com o período repassa os cinco valores")
    void proximasComPeriodo() throws Exception {
        Instant de = MOMENTO.minusSeconds(600);
        Instant ate = MOMENTO.plusSeconds(600);
        when(servico.listarProximas(-16.68, -49.25, 150, de, ate)).thenReturn(List.of());

        mvc.perform(get(BASE + "/proximas").param("lat", "-16.68").param("lon", "-49.25").param("raioKm", "150")
                        .param("de", de.toString()).param("ate", ate.toString()))
                .andExpect(status().isOk());
        verify(servico).listarProximas(-16.68, -49.25, 150, de, ate);
    }

    @Test
    @DisplayName("GET /proximas sem período deixa a janela em aberto")
    void proximasSemPeriodo() throws Exception {
        mvc.perform(get(BASE + "/proximas").param("lat", "0").param("lon", "0").param("raioKm", "1"))
                .andExpect(status().isOk());
        verify(servico).listarProximas(0, 0, 1, null, null);
    }

    @Test
    @DisplayName("GET /proximas com raio acima do limite responde 400")
    void raioGrandeDemais() throws Exception {
        mvc.perform(get(BASE + "/proximas").param("lat", "0").param("lon", "0").param("raioKm", "5000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parametro").value("raioKm"));
        verifyNoInteractions(servico);
    }
}
