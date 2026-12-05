package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Laudo;
import br.ufg.inf.spd.api.servico.RecursoNaoEncontradoException;
import br.ufg.inf.spd.api.servico.ServicoInvestigacao;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ControladorInvestigacao.class)
@DisplayName("ControladorInvestigacao (@WebMvcTest)")
class ControladorInvestigacaoTest {

    private static final String BASE = "/api/investigacoes";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ServicoInvestigacao servico;

    private static String investigacao(String participantes) {
        return """
                {"titulo":"Bólido de 30/11","eventoId":"ev1","abertaEm":"2026-12-01T10:00:00Z",
                 "participantes":%s}""".formatted(participantes);
    }

    @Test
    @DisplayName("POST sem líder responde 400 no campo liderUnico")
    void semLider() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(investigacao("[{\"pesquisadorId\":\"p1\",\"papel\":\"ANALISTA\"}]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.liderUnico").exists());
        verifyNoInteractions(servico);
    }

    @Test
    @DisplayName("POST com dois líderes responde 400")
    void doisLideres() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(investigacao("""
                        [{"pesquisadorId":"p1","papel":"LIDER"},{"pesquisadorId":"p2","papel":"LIDER"}]""")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.liderUnico").exists());
    }

    @Test
    @DisplayName("POST com o mesmo pesquisador duas vezes responde 400")
    void pesquisadorRepetido() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(investigacao("""
                        [{"pesquisadorId":"p1","papel":"LIDER"},{"pesquisadorId":"p1","papel":"ANALISTA"}]""")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.participantesSemRepeticao").exists());
    }

    @Test
    @DisplayName("POST ignora um laudo no corpo: ele só entra pelo subrecurso")
    void laudoNoCorpoEIgnorado() throws Exception {
        Investigacao gravada = new Investigacao("Bólido de 30/11", "ev1", Instant.parse("2026-12-01T10:00:00Z"));
        gravada.setId("i1");
        when(servico.criar(any(Investigacao.class))).thenReturn(gravada);

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"titulo":"Bólido de 30/11","eventoId":"ev1","abertaEm":"2026-12-01T10:00:00Z",
                         "participantes":[{"pesquisadorId":"p1","papel":"LIDER"}],
                         "laudo":{"conclusao":"forjado","classificacaoFinal":"BOLIDO","confianca":1}}"""))
                .andExpect(status().isCreated());
        ArgumentCaptor<Investigacao> recebida = ArgumentCaptor.forClass(Investigacao.class);
        verify(servico).criar(recebida.capture());
        assertThat(recebida.getValue().getLaudo()).isNull();
    }

    @Test
    @DisplayName("GET ?pesquisadorId= lista as investigações do pesquisador")
    void porPesquisador() throws Exception {
        when(servico.listarPorPesquisador("p1")).thenReturn(List.of());

        mvc.perform(get(BASE).param("pesquisadorId", "p1")).andExpect(status().isOk());
        verify(servico).listarPorPesquisador("p1");
        verify(servico, never()).listar();
    }

    @Test
    @DisplayName("GET /{id}/laudo sem laudo responde 404")
    void laudoInexistente() throws Exception {
        when(servico.buscarLaudo("i1")).thenThrow(new RecursoNaoEncontradoException("Laudo", "i1"));

        mvc.perform(get(BASE + "/i1/laudo"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.recurso").value("Laudo"));
    }

    @Test
    @DisplayName("PUT /{id}/laudo grava e devolve o laudo")
    void gravarLaudo() throws Exception {
        Laudo gravado = new Laudo("Bólido confirmado", ClassificacaoEvento.BOLIDO, 0.9,
                Instant.parse("2026-12-02T10:00:00Z"));
        gravado.setId("l1");
        when(servico.gravarLaudo(eq("i1"), any(Laudo.class))).thenReturn(gravado);

        mvc.perform(put(BASE + "/i1/laudo").contentType(MediaType.APPLICATION_JSON).content("""
                        {"conclusao":"Bólido confirmado","classificacaoFinal":"BOLIDO","confianca":0.9}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("l1"))
                .andExpect(jsonPath("$.confianca").value(0.9));
    }

    @Test
    @DisplayName("PUT /{id}/laudo com confiança acima de 1 responde 400")
    void confiancaForaDaFaixa() throws Exception {
        mvc.perform(put(BASE + "/i1/laudo").contentType(MediaType.APPLICATION_JSON).content("""
                        {"conclusao":"Bólido","classificacaoFinal":"BOLIDO","confianca":1.5}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.confianca").exists());
        verifyNoInteractions(servico);
    }

    @Test
    @DisplayName("DELETE /{id}/laudo responde 204; sem laudo, 404")
    void removerLaudo() throws Exception {
        mvc.perform(delete(BASE + "/i1/laudo")).andExpect(status().isNoContent());
        verify(servico).removerLaudo("i1");

        doThrow(new RecursoNaoEncontradoException("Laudo", "i2")).when(servico).removerLaudo("i2");
        mvc.perform(delete(BASE + "/i2/laudo")).andExpect(status().isNotFound());
    }
}
