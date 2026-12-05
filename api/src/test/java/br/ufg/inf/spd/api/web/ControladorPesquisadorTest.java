package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.servico.RecursoEmUsoException;
import br.ufg.inf.spd.api.servico.ServicoPesquisador;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ControladorPesquisador.class)
@DisplayName("ControladorPesquisador (@WebMvcTest)")
class ControladorPesquisadorTest {

    private static final String BASE = "/api/pesquisadores";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ServicoPesquisador servico;

    private static Pesquisador pesquisador(String nome, String instituicao) {
        Pesquisador pesquisador = new Pesquisador(nome, nome.toLowerCase() + "@exemplo.org", instituicao,
                AreaDePesquisa.METEOROS);
        pesquisador.setId("id-" + nome);
        return pesquisador;
    }

    @Test
    @DisplayName("GET sem parâmetro lista todos")
    void listarTodos() throws Exception {
        when(servico.listar()).thenReturn(List.of(pesquisador("Ana", "UFG"), pesquisador("Rui", "UnB")));

        mvc.perform(get(BASE)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        verify(servico, never()).listarPorInstituicao(any());
    }

    @Test
    @DisplayName("GET ?instituicao= filtra pela instituição, sem espaços nas pontas")
    void listarPorInstituicao() throws Exception {
        when(servico.listarPorInstituicao("UFG")).thenReturn(List.of(pesquisador("Ana", "UFG")));

        mvc.perform(get(BASE).param("instituicao", "  UFG "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].instituicao").value("UFG"));
        verify(servico, never()).listar();
    }

    @Test
    @DisplayName("GET com parâmetro desconhecido responde 400")
    void parametroDesconhecido() throws Exception {
        mvc.perform(get(BASE).param("instituição", "UFG"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parametro").value("instituição"));
    }

    @Test
    @DisplayName("POST com e-mail inválido responde 400 no campo email")
    void emailInvalido() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome":"Ana","email":"ana-sem-arroba","instituicao":"UFG","area":"METEOROS"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.email").exists());
        verify(servico, never()).criar(any());
    }

    @Test
    @DisplayName("DELETE de quem participa de investigação responde 409")
    void removerEmUso() throws Exception {
        doThrow(new RecursoEmUsoException("Pesquisador", "p1", "participa de uma investigação"))
                .when(servico).remover("p1");

        mvc.perform(delete(BASE + "/p1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Recurso em uso"));
    }
}
