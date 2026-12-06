package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.exemplo.DocumentoExemplo;
import br.ufg.inf.spd.api.exemplo.RepositorioExemplo;
import br.ufg.inf.spd.api.integracao.PublicadorApi;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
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

    @Test
    @DisplayName("criar: se validarReferencias recusar, nada é gravado")
    void criarComReferenciaInvalida() {
        ServicoCrud<DocumentoExemplo> comRegra = new ServicoCrud<>(repositorio, "Exemplo") {
            @Override
            protected void validarReferencias(DocumentoExemplo documento) {
                throw new ReferenciaInexistenteException("categoriaId", "x");
            }
        };

        assertThatThrownBy(() -> comRegra.criar(new DocumentoExemplo("Mesa", 2)))
                .isInstanceOf(ReferenciaInexistenteException.class);
        verify(repositorio, never()).insert(any(DocumentoExemplo.class));
    }

    @Test
    @DisplayName("atualizar: prepararAtualizacao recebe o documento gravado, depois validarReferencias, depois save")
    void atualizarChamaGanchosEmOrdem() {
        DocumentoExemplo atual = gravado("a", 3);
        List<String> chamadas = new ArrayList<>();
        ServicoCrud<DocumentoExemplo> comGanchos = new ServicoCrud<>(repositorio, "Exemplo") {
            @Override
            protected void prepararAtualizacao(DocumentoExemplo gravado, DocumentoExemplo novo) {
                assertThat(gravado).isSameAs(atual);
                assertThat(novo.getId()).isEqualTo("a");
                chamadas.add("preparar");
            }

            @Override
            protected void validarReferencias(DocumentoExemplo documento) {
                chamadas.add("validar");
            }
        };
        when(repositorio.findById("a")).thenReturn(Optional.of(atual));
        when(repositorio.save(any(DocumentoExemplo.class))).thenAnswer(i -> {
            chamadas.add("save");
            return i.getArgument(0);
        });

        comGanchos.atualizar("a", new DocumentoExemplo("Mesa grande", 5));

        assertThat(chamadas).containsExactly("preparar", "validar", "save");
    }

    @Test
    @DisplayName("remover: se verificarRemocao recusar, nada é apagado; id inexistente nem chega a ela")
    void removerEmUso() {
        List<String> verificados = new ArrayList<>();
        ServicoCrud<DocumentoExemplo> comRegra = new ServicoCrud<>(repositorio, "Exemplo") {
            @Override
            protected void verificarRemocao(String id) {
                verificados.add(id);
                throw new RecursoEmUsoException("Exemplo", id, "há documentos que apontam para ele");
            }
        };
        when(repositorio.existsById("a")).thenReturn(true);
        when(repositorio.existsById("x")).thenReturn(false);

        assertThatThrownBy(() -> comRegra.remover("a")).isInstanceOf(RecursoEmUsoException.class);
        assertThatThrownBy(() -> comRegra.remover("x")).isInstanceOf(RecursoNaoEncontradoException.class);
        verify(repositorio, never()).deleteById(any());
        assertThat(verificados).containsExactly("a");
    }

    @Test
    @DisplayName("remover com publicador: lê o último estado antes de apagar e publica o DELETE")
    void removerPublica() {
        RepositorioPesquisador pesquisadores = mock(RepositorioPesquisador.class);
        ServicoCrud<Pesquisador> comPublicacao = new ServicoCrud<>(pesquisadores, "Pesquisador");
        List<CrudOperation> enviadas = new ArrayList<>();
        comPublicacao.setPublicador(new PublicadorApi(enviadas::add));
        Pesquisador ana = new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS);
        ana.setId("p1");
        ana.setVersao(2L);
        ana.setCriadoEm(CRIACAO);
        ana.setAtualizadoEm(CRIACAO.plusSeconds(60));
        when(pesquisadores.existsById("p1")).thenReturn(true);
        when(pesquisadores.findById("p1")).thenReturn(Optional.of(ana));

        comPublicacao.remover("p1");

        InOrder ordem = inOrder(pesquisadores);
        ordem.verify(pesquisadores).findById("p1");
        ordem.verify(pesquisadores).deleteById("p1");
        assertThat(enviadas).singleElement().satisfies(op -> {
            assertThat(op.operation()).isEqualTo(OperationType.DELETE);
            assertThat(Raiz.lerChave(op.data())).isEqualTo(new ChaveDeVersao("p1", 2, CRIACAO.plusSeconds(60)));
        });
    }
}
