package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.exemplo.ControladorExemplo;
import br.ufg.inf.spd.api.exemplo.DocumentoExemplo;
import br.ufg.inf.spd.api.exemplo.ServicoExemplo;
import br.ufg.inf.spd.api.servico.RecursoEmUsoException;
import br.ufg.inf.spd.api.servico.RecursoNaoEncontradoException;
import br.ufg.inf.spd.api.servico.ReferenciaInexistenteException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Testa só a camada web (sem MongoDB): rotas, JSON, validação e formato dos erros. */
@WebMvcTest(ControladorExemplo.class)
@DisplayName("ControladorCrud + TratadorDeErros (@WebMvcTest)")
class ControladorCrudTest {

    private static final String BASE = "/api/exemplos";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ServicoExemplo servico;

    private static DocumentoExemplo gravado(String id, String nome) {
        DocumentoExemplo documento = new DocumentoExemplo(nome, 2);
        documento.setId(id);
        documento.setVersao(0L);
        documento.setCriadoEm(Instant.parse("2026-11-25T12:00:00.123Z"));
        documento.setAtualizadoEm(Instant.parse("2026-11-25T12:00:00.123Z"));
        return documento;
    }

    @Test
    @DisplayName("GET / devolve a lista")
    void listar() throws Exception {
        when(servico.listar()).thenReturn(List.of(gravado("a", "Mesa"), gravado("b", "Cadeira")));

        mvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].nome").value("Cadeira"));
    }

    @Test
    @DisplayName("GET / com parâmetro que o recurso não aceita responde 400, sem listar")
    void listarComParametroDesconhecido() throws Exception {
        mvc.perform(get(BASE).param("nomee", "Mesa"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Parâmetro inválido"))
                .andExpect(jsonPath("$.parametro").value("nomee"));
        verify(servico, never()).listar();
    }

    @Test
    @DisplayName("GET /{id} devolve o documento com datas em ISO-8601")
    void buscar() throws Exception {
        when(servico.buscar("a")).thenReturn(gravado("a", "Mesa"));

        mvc.perform(get(BASE + "/a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("a"))
                .andExpect(jsonPath("$.versao").value(0))
                .andExpect(jsonPath("$.criadoEm").value("2026-11-25T12:00:00.123Z"));
    }

    @Test
    @DisplayName("GET /{id} inexistente responde 404 em Problem Details")
    void buscarInexistente() throws Exception {
        when(servico.buscar("x")).thenThrow(new RecursoNaoEncontradoException("Exemplo", "x"));

        mvc.perform(get(BASE + "/x"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"))
                .andExpect(jsonPath("$.recurso").value("Exemplo"))
                .andExpect(jsonPath("$.id").value("x"));
    }

    @Test
    @DisplayName("POST / responde 201 com Location")
    void criar() throws Exception {
        when(servico.criar(any(DocumentoExemplo.class))).thenReturn(gravado("novo-id", "Mesa"));

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Mesa\",\"quantidade\":2}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/exemplos/novo-id"))
                .andExpect(jsonPath("$.id").value("novo-id"));
    }

    @Test
    @DisplayName("POST / com campos inválidos responde 400 listando cada campo")
    void criarInvalido() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"\",\"quantidade\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.erros.nome").exists())
                .andExpect(jsonPath("$.erros.quantidade").exists());
        verify(servico, never()).criar(any());
    }

    @Test
    @DisplayName("POST / com JSON mal formado responde 400")
    void criarJsonMalFormado() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{\"nome\":"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("POST / com id repetido responde 409")
    void criarRepetido() throws Exception {
        when(servico.criar(any(DocumentoExemplo.class))).thenThrow(new DuplicateKeyException("E11000"));

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"a\",\"nome\":\"Mesa\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Recurso já existe"));
    }

    @Test
    @DisplayName("PUT /{id} com versão desatualizada responde 409")
    void atualizarConflito() throws Exception {
        when(servico.atualizar(eq("a"), any(DocumentoExemplo.class)))
                .thenThrow(new OptimisticLockingFailureException("versão"));

        mvc.perform(put(BASE + "/a").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Mesa\",\"versao\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito de versão"));
    }

    @Test
    @DisplayName("PUT /{id} devolve o documento atualizado")
    void atualizar() throws Exception {
        DocumentoExemplo atualizado = gravado("a", "Mesa grande");
        atualizado.setVersao(1L);
        when(servico.atualizar(eq("a"), any(DocumentoExemplo.class))).thenReturn(atualizado);

        mvc.perform(put(BASE + "/a").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Mesa grande\",\"versao\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versao").value(1))
                .andExpect(jsonPath("$.nome").value("Mesa grande"));
    }

    @Test
    @DisplayName("DELETE /{id} responde 204; inexistente responde 404")
    void remover() throws Exception {
        mvc.perform(delete(BASE + "/a")).andExpect(status().isNoContent());
        verify(servico).remover("a");

        doThrow(new RecursoNaoEncontradoException("Exemplo", "x")).when(servico).remover("x");
        mvc.perform(delete(BASE + "/x")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST / com referência a documento inexistente responde 422")
    void criarComReferenciaInexistente() throws Exception {
        when(servico.criar(any(DocumentoExemplo.class)))
                .thenThrow(new ReferenciaInexistenteException("categoriaId", "x"));

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Mesa\",\"quantidade\":2}"))
                .andExpect(status().is(422))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Referência inválida"))
                .andExpect(jsonPath("$.campo").value("categoriaId"))
                .andExpect(jsonPath("$.id").value("x"));
    }

    @Test
    @DisplayName("DELETE /{id} de documento ainda referenciado responde 409")
    void removerEmUso() throws Exception {
        doThrow(new RecursoEmUsoException("Exemplo", "a", "há documentos que apontam para ele"))
                .when(servico).remover("a");

        mvc.perform(delete(BASE + "/a"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Recurso em uso"))
                .andExpect(jsonPath("$.recurso").value("Exemplo"))
                .andExpect(jsonPath("$.id").value("a"));
    }
}
