package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.exemplo.DocumentoExemplo;
import br.ufg.inf.spd.api.exemplo.RepositorioExemplo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ServicoCrud (repositório simulado com Mockito)")
class ServicoCrudTest {

    private static final Instant CRIACAO = Instant.parse("2026-11-01T10:00:00Z");

    @Mock
    private RepositorioExemplo repositorio;

    private ServicoCrud<DocumentoExemplo> servico;

    @BeforeEach
    void criarServico() {
        servico = new ServicoCrud<>(repositorio, "Exemplo");
    }

    private static DocumentoExemplo gravado(String id, long versao) {
        DocumentoExemplo documento = new DocumentoExemplo("Mesa", 2);
        documento.setId(id);
        documento.setVersao(versao);
        documento.setCriadoEm(CRIACAO);
        documento.setAtualizadoEm(CRIACAO);
        return documento;
    }

    @Test
    @DisplayName("criar usa insert e descarta versão e datas enviadas pelo cliente")
    void criarUsaInsert() {
        DocumentoExemplo novo = new DocumentoExemplo("Mesa", 2);
        novo.setVersao(7L);
        novo.setCriadoEm(Instant.EPOCH);
        novo.setAtualizadoEm(Instant.EPOCH);
        when(repositorio.insert(any(DocumentoExemplo.class))).thenAnswer(i -> i.getArgument(0));

        servico.criar(novo);

        ArgumentCaptor<DocumentoExemplo> enviado = ArgumentCaptor.forClass(DocumentoExemplo.class);
        verify(repositorio).insert(enviado.capture());
        verify(repositorio, never()).save(any());
        assertThat(enviado.getValue().getVersao()).isNull();
        assertThat(enviado.getValue().getCriadoEm()).isNull();
        assertThat(enviado.getValue().getAtualizadoEm()).isNull();
    }

    @Test
    @DisplayName("criar mantém o id informado (caso do integrador)")
    void criarMantemId() {
        DocumentoExemplo novo = new DocumentoExemplo("Mesa", 2);
        novo.setId("uuid-do-sqlite");
        when(repositorio.insert(any(DocumentoExemplo.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servico.criar(novo).getId()).isEqualTo("uuid-do-sqlite");
    }

    @Test
    @DisplayName("buscar devolve o documento existente")
    void buscarExistente() {
        when(repositorio.findById("a")).thenReturn(Optional.of(gravado("a", 0)));

        assertThat(servico.buscar("a").getNome()).isEqualTo("Mesa");
    }

    @Test
    @DisplayName("buscar lança RecursoNaoEncontradoException para id inexistente")
    void buscarInexistente() {
        when(repositorio.findById("x")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico.buscar("x"))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Exemplo não encontrado(a): x")
                .satisfies(e -> {
                    RecursoNaoEncontradoException erro = (RecursoNaoEncontradoException) e;
                    assertThat(erro.getRecurso()).isEqualTo("Exemplo");
                    assertThat(erro.getId()).isEqualTo("x");
                });
    }

    @Test
    @DisplayName("atualizar preserva criadoEm e usa a versão atual quando o cliente não envia")
    void atualizarPreservaCriacao() {
        when(repositorio.findById("a")).thenReturn(Optional.of(gravado("a", 3)));
        when(repositorio.save(any(DocumentoExemplo.class))).thenAnswer(i -> i.getArgument(0));
        DocumentoExemplo corpo = new DocumentoExemplo("Mesa grande", 5);

        DocumentoExemplo resultado = servico.atualizar("a", corpo);

        assertThat(resultado.getId()).isEqualTo("a");
        assertThat(resultado.getCriadoEm()).isEqualTo(CRIACAO);
        assertThat(resultado.getVersao()).isEqualTo(3L);
        assertThat(resultado.getNome()).isEqualTo("Mesa grande");
    }

    @Test
    @DisplayName("atualizar mantém a versão enviada pelo cliente, para o controle otimista")
    void atualizarMantemVersaoDoCliente() {
        when(repositorio.findById("a")).thenReturn(Optional.of(gravado("a", 3)));
        when(repositorio.save(any(DocumentoExemplo.class))).thenAnswer(i -> i.getArgument(0));
        DocumentoExemplo corpo = new DocumentoExemplo("Mesa grande", 5);
        corpo.setVersao(1L);

        assertThat(servico.atualizar("a", corpo).getVersao()).isEqualTo(1L);
    }

    @Test
    @DisplayName("atualizar documento inexistente lança RecursoNaoEncontradoException")
    void atualizarInexistente() {
        when(repositorio.findById("x")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico.atualizar("x", new DocumentoExemplo("Mesa", 1)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    @DisplayName("remover apaga o documento existente")
    void removerExistente() {
        when(repositorio.existsById("a")).thenReturn(true);

        servico.remover("a");

        verify(repositorio).deleteById("a");
    }

    @Test
    @DisplayName("remover documento inexistente lança RecursoNaoEncontradoException")
    void removerInexistente() {
        when(repositorio.existsById("x")).thenReturn(false);

        assertThatThrownBy(() -> servico.remover("x")).isInstanceOf(RecursoNaoEncontradoException.class);
        verify(repositorio, never()).deleteById(any());
    }

    @Test
    @DisplayName("listar e contar delegam ao repositório")
    void listarEContar() {
        when(repositorio.findAll()).thenReturn(List.of(gravado("a", 0), gravado("b", 0)));
        when(repositorio.count()).thenReturn(2L);

        assertThat(servico.listar()).hasSize(2);
        assertThat(servico.contar()).isEqualTo(2L);
        assertThat(servico.nomeRecurso()).isEqualTo("Exemplo");
    }
}
