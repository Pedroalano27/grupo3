package br.ufg.inf.spd.api;

import br.ufg.inf.spd.api.exemplo.DocumentoExemplo;
import br.ufg.inf.spd.api.exemplo.RepositorioExemplo;
import br.ufg.inf.spd.api.exemplo.ServicoExemplo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes com um MongoDB de verdade, em contêiner Docker (Testcontainers).
 *
 * <p>São ignorados automaticamente quando o Docker não está disponível.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("API + MongoDB real (Testcontainers)")
class MongoIntegracaoTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    @Autowired
    private ServicoExemplo servico;

    @Autowired
    private RepositorioExemplo repositorio;

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void limpar() {
        repositorio.deleteAll();
    }

    @Test
    @DisplayName("criar grava UUID, versão 0 e datas da auditoria")
    void criar() {
        DocumentoExemplo criado = servico.criar(new DocumentoExemplo("Mesa", 2));

        DocumentoExemplo lido = servico.buscar(criado.getId());
        assertThat(UUID.fromString(lido.getId())).isNotNull();
        assertThat(lido.getVersao()).isZero();
        assertThat(lido.getCriadoEm()).isNotNull().isEqualTo(criado.getCriadoEm());
        assertThat(lido.getAtualizadoEm()).isEqualTo(lido.getCriadoEm());
    }

    @Test
    @DisplayName("save direto pelo repositório também recebe UUID (callback)")
    void callbackNoRepositorio() {
        DocumentoExemplo salvo = repositorio.save(new DocumentoExemplo("Cadeira", 4));

        assertThat(UUID.fromString(salvo.getId())).isNotNull();
        assertThat(repositorio.findById(salvo.getId())).isPresent();
    }

    @Test
    @DisplayName("atualizar incrementa a versão e preserva criadoEm")
    void atualizar() throws InterruptedException {
        DocumentoExemplo criado = servico.criar(new DocumentoExemplo("Mesa", 2));
        Thread.sleep(5);

        DocumentoExemplo atualizado = servico.atualizar(criado.getId(), new DocumentoExemplo("Mesa grande", 3));

        DocumentoExemplo lido = servico.buscar(criado.getId());
        assertThat(lido.getVersao()).isEqualTo(1L);
        assertThat(lido.getNome()).isEqualTo("Mesa grande");
        assertThat(lido.getCriadoEm()).isEqualTo(criado.getCriadoEm());
        assertThat(lido.getAtualizadoEm()).isAfter(criado.getCriadoEm()).isEqualTo(atualizado.getAtualizadoEm());
    }

    @Test
    @DisplayName("versão desatualizada gera OptimisticLockingFailureException")
    void conflitoDeVersao() {
        DocumentoExemplo criado = servico.criar(new DocumentoExemplo("Mesa", 2));
        servico.atualizar(criado.getId(), new DocumentoExemplo("Alterada por A", 2));

        DocumentoExemplo deB = new DocumentoExemplo("Alterada por B", 2);
        deB.setVersao(0L);

        assertThatThrownBy(() -> servico.atualizar(criado.getId(), deB))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(servico.buscar(criado.getId()).getNome()).isEqualTo("Alterada por A");
    }

    @Test
    @DisplayName("criar com id repetido gera DuplicateKeyException e não sobrescreve")
    void idRepetido() {
        DocumentoExemplo primeiro = new DocumentoExemplo("Original", 1);
        primeiro.setId("mesmo-id");
        servico.criar(primeiro);

        DocumentoExemplo segundo = new DocumentoExemplo("Intruso", 1);
        segundo.setId("mesmo-id");

        assertThatThrownBy(() -> servico.criar(segundo)).isInstanceOf(DuplicateKeyException.class);
        assertThat(servico.buscar("mesmo-id").getNome()).isEqualTo("Original");
    }

    @Test
    @DisplayName("consulta derivada do nome do método")
    void consultaDerivada() {
        servico.criar(new DocumentoExemplo("Pouco", 1));
        servico.criar(new DocumentoExemplo("Muito", 10));

        assertThat(repositorio.findByQuantidadeGreaterThanEqual(5))
                .extracting(DocumentoExemplo::getNome).containsExactly("Muito");
    }

    @Test
    @DisplayName("ciclo REST completo: POST, GET, PUT, PUT com versão velha, DELETE")
    void cicloRest() throws Exception {
        MvcResult criado = mvc.perform(post("/api/exemplos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Mesa\",\"quantidade\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versao").value(0))
                .andReturn();
        String location = criado.getResponse().getHeader("Location");
        assertThat(location).isNotNull();
        String caminho = location.substring(location.indexOf("/api/"));

        mvc.perform(get(caminho)).andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Mesa"));

        mvc.perform(put(caminho).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Mesa grande\",\"quantidade\":3,\"versao\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versao").value(1));

        mvc.perform(put(caminho).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Atrasada\",\"quantidade\":3,\"versao\":0}"))
                .andExpect(status().isConflict());

        mvc.perform(delete(caminho)).andExpect(status().isNoContent());
        mvc.perform(get(caminho)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("/actuator/health informa o MongoDB no ar")
    void health() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.mongo.status").value("UP"));
    }
}
