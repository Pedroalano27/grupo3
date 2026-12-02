package br.ufg.inf.spd.desktop.persistencia;

import br.ufg.inf.spd.comum.mensagem.OperationType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Repositorio (ORMLite + SQLite em memória)")
class RepositorioTest {

    private static final Instant INICIO = Instant.parse("2026-11-25T12:00:00.123456Z");

    private RelogioDeTeste relogio;
    private BancoDeDados banco;
    private Repositorio<CategoriaTeste> categorias;
    private Repositorio<ItemTeste> itens;

    @BeforeEach
    void abrirBanco() {
        relogio = new RelogioDeTeste(INICIO);
        banco = new BancoDeDados(BancoDeDados.URL_MEMORIA, relogio);
        categorias = banco.repositorio(CategoriaTeste.class);
        itens = banco.repositorio(ItemTeste.class);
    }

    @AfterEach
    void fecharBanco() {
        banco.close();
    }

    @Nested
    @DisplayName("inserir")
    class Inserir {

        @Test
        @DisplayName("gera UUID, datas truncadas em milissegundos e versão 0 (como no MongoDB)")
        void preencheCamposDaBase() {
            CategoriaTeste categoria = categorias.inserir(new CategoriaTeste("Casas"));

            assertThat(UUID.fromString(categoria.getId())).isNotNull();
            assertThat(categoria.getCriadoEm()).isEqualTo(Instant.parse("2026-11-25T12:00:00.123Z"));
            assertThat(categoria.getAtualizadoEm()).isEqualTo(categoria.getCriadoEm());
            assertThat(categoria.getVersao()).isZero();
            assertThat(categorias.obter(categoria.getId()).getVersao()).isZero();
        }

        @Test
        @DisplayName("mantém o id informado (usado pelo integrador)")
        void mantemIdInformado() {
            CategoriaTeste categoria = new CategoriaTeste("Casas");
            categoria.setId("id-vindo-do-mongodb");

            categorias.inserir(categoria);

            assertThat(categorias.obter("id-vindo-do-mongodb").getNome()).isEqualTo("Casas");
        }

        @Test
        @DisplayName("o que foi gravado é o que se lê de volta")
        void gravaELe() {
            CategoriaTeste gravada = categorias.inserir(new CategoriaTeste("Casas"));

            CategoriaTeste lida = categorias.obter(gravada.getId());

            assertThat(lida).isEqualTo(gravada).isNotSameAs(gravada);
            assertThat(lida.getNome()).isEqualTo("Casas");
            assertThat(lida.getCriadoEm()).isEqualTo(gravada.getCriadoEm());
            assertThat(lida.getVersao()).isEqualTo(gravada.getVersao());
        }

        @Test
        @DisplayName("id repetido gera PersistenciaException")
        void idRepetido() {
            CategoriaTeste primeira = categorias.inserir(new CategoriaTeste("Casas"));
            CategoriaTeste repetida = new CategoriaTeste("Apartamentos");
            repetida.setId(primeira.getId());

            assertThatThrownBy(() -> categorias.inserir(repetida))
                    .isInstanceOf(PersistenciaException.class)
                    .hasMessageContaining("CategoriaTeste");
        }

        @Test
        @DisplayName("restrição unique do campo é respeitada")
        void unique() {
            categorias.inserir(new CategoriaTeste("Casas"));

            assertThatThrownBy(() -> categorias.inserir(new CategoriaTeste("Casas")))
                    .isInstanceOf(PersistenciaException.class)
                    .hasMessageContaining("UNIQUE");
        }

        @Test
        @DisplayName("campo canBeNull = false é respeitado")
        void naoNulo() {
            assertThatThrownBy(() -> categorias.inserir(new CategoriaTeste(null)))
                    .isInstanceOf(PersistenciaException.class)
                    .hasMessageContaining("NOT NULL");
        }
    }

    @Nested
    @DisplayName("consultar")
    class Consultar {

        @Test
        @DisplayName("buscarPorId devolve vazio para id inexistente ou nulo")
        void buscarInexistente() {
            assertThat(categorias.buscarPorId("nao-existe")).isEmpty();
            assertThat(categorias.buscarPorId(null)).isEmpty();
        }

        @Test
        @DisplayName("obter lança EntidadeNaoEncontradaException para id inexistente")
        void obterInexistente() {
            assertThatThrownBy(() -> categorias.obter("nao-existe"))
                    .isInstanceOf(EntidadeNaoEncontradaException.class)
                    .hasMessageContaining("nao-existe");
        }

        @Test
        @DisplayName("listarTodos, contar e existe")
        void listarContarExiste() {
            CategoriaTeste casas = categorias.inserir(new CategoriaTeste("Casas"));
            categorias.inserir(new CategoriaTeste("Terrenos"));

            assertThat(categorias.listarTodos()).extracting(CategoriaTeste::getNome)
                    .containsExactlyInAnyOrder("Casas", "Terrenos");
            assertThat(categorias.contar()).isEqualTo(2);
            assertThat(categorias.existe(casas.getId())).isTrue();
            assertThat(categorias.existe("nao-existe")).isFalse();
            assertThat(categorias.existe(null)).isFalse();
        }

        @Test
        @DisplayName("o DAO permite consultas específicas com QueryBuilder")
        void consultaComQueryBuilder() throws Exception {
            categorias.inserir(new CategoriaTeste("Casas"));
            categorias.inserir(new CategoriaTeste("Terrenos"));

            List<CategoriaTeste> resultado = categorias.dao().queryBuilder()
                    .where().like("nome", "Ter%").query();

            assertThat(resultado).extracting(CategoriaTeste::getNome).containsExactly("Terrenos");
        }
    }

    @Nested
    @DisplayName("atualizar")
    class Atualizar {

        @Test
        @DisplayName("grava a alteração, avança atualizadoEm e incrementa a versão")
        void atualiza() {
            CategoriaTeste categoria = categorias.inserir(new CategoriaTeste("Casas"));
            long versaoInicial = categoria.getVersao();
            relogio.avancar(Duration.ofMinutes(5));

            categoria.setNome("Casas e sobrados");
            categorias.atualizar(categoria);

            CategoriaTeste lida = categorias.obter(categoria.getId());
            assertThat(lida.getNome()).isEqualTo("Casas e sobrados");
            assertThat(lida.getVersao()).isEqualTo(versaoInicial + 1);
            assertThat(lida.getCriadoEm()).isEqualTo(Instant.parse("2026-11-25T12:00:00.123Z"));
            assertThat(lida.getAtualizadoEm()).isEqualTo(Instant.parse("2026-11-25T12:05:00.123Z"));
        }

        @Test
        @DisplayName("versão desatualizada gera ConflitoDeVersaoException e não grava")
        void conflitoDeVersao() {
            CategoriaTeste original = categorias.inserir(new CategoriaTeste("Casas"));
            CategoriaTeste copiaA = categorias.obter(original.getId());
            CategoriaTeste copiaB = categorias.obter(original.getId());

            copiaA.setNome("Alterada por A");
            categorias.atualizar(copiaA);

            copiaB.setNome("Alterada por B");
            Instant atualizadoAntes = copiaB.getAtualizadoEm();
            assertThatThrownBy(() -> categorias.atualizar(copiaB))
                    .isInstanceOf(ConflitoDeVersaoException.class);

            assertThat(categorias.obter(original.getId()).getNome()).isEqualTo("Alterada por A");
            assertThat(copiaB.getAtualizadoEm()).isEqualTo(atualizadoAntes);
        }

        @Test
        @DisplayName("entidade que não existe gera EntidadeNaoEncontradaException")
        void inexistente() {
            CategoriaTeste fantasma = new CategoriaTeste("Fantasma");
            fantasma.setId("nao-existe");

            assertThatThrownBy(() -> categorias.atualizar(fantasma))
                    .isInstanceOf(EntidadeNaoEncontradaException.class);
        }

        @Test
        @DisplayName("entidade sem id gera IllegalArgumentException")
        void semId() {
            assertThatThrownBy(() -> categorias.atualizar(new CategoriaTeste("Nova")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("inserir");
        }
    }

    @Nested
    @DisplayName("remover")
    class Remover {

        @Test
        @DisplayName("remove e devolve true; segunda remoção devolve false")
        void remove() {
            CategoriaTeste categoria = categorias.inserir(new CategoriaTeste("Casas"));

            assertThat(categorias.remover(categoria.getId())).isTrue();
            assertThat(categorias.existe(categoria.getId())).isFalse();
            assertThat(categorias.remover(categoria.getId())).isFalse();
        }
    }

    @Nested
    @DisplayName("relação 1:N com chave estrangeira")
    class Relacao1N {

        @Test
        @DisplayName("itens aparecem na ForeignCollection da categoria")
        void colecaoEstrangeira() {
            CategoriaTeste casas = categorias.inserir(new CategoriaTeste("Casas"));
            itens.inserir(new ItemTeste("Casa 1", casas));
            itens.inserir(new ItemTeste("Casa 2", casas));

            CategoriaTeste lida = categorias.obter(casas.getId());

            assertThat(lida.getItens()).extracting(ItemTeste::getNome)
                    .containsExactlyInAnyOrder("Casa 1", "Casa 2");
        }

        @Test
        @DisplayName("o item lido traz o id da categoria")
        void itemTrazCategoria() {
            CategoriaTeste casas = categorias.inserir(new CategoriaTeste("Casas"));
            ItemTeste item = itens.inserir(new ItemTeste("Casa 1", casas));

            assertThat(itens.obter(item.getId()).getCategoria().getId()).isEqualTo(casas.getId());
        }

        @Test
        @DisplayName("o banco recusa item com categoria inexistente")
        void recusaCategoriaInexistente() {
            CategoriaTeste naoGravada = new CategoriaTeste("Fantasma");
            naoGravada.setId("nao-existe");

            assertThatThrownBy(() -> itens.inserir(new ItemTeste("Órfão", naoGravada)))
                    .isInstanceOf(PersistenciaException.class)
                    .hasMessageContaining("FOREIGN KEY");
        }

        @Test
        @DisplayName("o banco recusa remover categoria que ainda tem itens")
        void recusaRemoverCategoriaReferenciada() {
            CategoriaTeste casas = categorias.inserir(new CategoriaTeste("Casas"));
            itens.inserir(new ItemTeste("Casa 1", casas));

            assertThatThrownBy(() -> categorias.remover(casas.getId()))
                    .isInstanceOf(PersistenciaException.class)
                    .hasMessageContaining("FOREIGN KEY");
            assertThat(categorias.existe(casas.getId())).isTrue();
        }
    }

    @Nested
    @DisplayName("ouvintes")
    class Ouvintes {

        @Test
        @DisplayName("recebem CREATE, UPDATE e DELETE na ordem")
        void recebemOperacoes() {
            List<String> avisos = new ArrayList<>();
            categorias.adicionarOuvinte((operacao, entidade) -> avisos.add(operacao + " " + entidade.getNome()));

            CategoriaTeste categoria = categorias.inserir(new CategoriaTeste("Casas"));
            categoria.setNome("Sobrados");
            categorias.atualizar(categoria);
            categorias.remover(categoria.getId());

            assertThat(avisos).containsExactly("CREATE Casas", "UPDATE Sobrados", "DELETE Sobrados");
        }

        @Test
        @DisplayName("não são avisados quando a gravação falha")
        void naoAvisaFalha() {
            List<OperationType> avisos = new ArrayList<>();
            categorias.inserir(new CategoriaTeste("Casas"));
            categorias.adicionarOuvinte((operacao, entidade) -> avisos.add(operacao));

            assertThatThrownBy(() -> categorias.inserir(new CategoriaTeste("Casas")))
                    .isInstanceOf(PersistenciaException.class);
            assertThat(categorias.remover("nao-existe")).isFalse();

            assertThat(avisos).isEmpty();
        }

        @Test
        @DisplayName("um ouvinte com erro não impede a gravação nem os demais ouvintes")
        void ouvinteComErro() {
            List<OperationType> avisos = new ArrayList<>();
            categorias.adicionarOuvinte((operacao, entidade) -> {
                throw new IllegalStateException("Redis fora do ar");
            });
            categorias.adicionarOuvinte((operacao, entidade) -> avisos.add(operacao));

            CategoriaTeste categoria = categorias.inserir(new CategoriaTeste("Casas"));

            assertThat(categorias.existe(categoria.getId())).isTrue();
            assertThat(avisos).containsExactly(OperationType.CREATE);
        }

        @Test
        @DisplayName("ouvinte removido deixa de ser avisado")
        void removerOuvinte() {
            List<OperationType> avisos = new ArrayList<>();
            OuvintePersistencia<CategoriaTeste> ouvinte = (operacao, entidade) -> avisos.add(operacao);
            categorias.adicionarOuvinte(ouvinte);
            categorias.removerOuvinte(ouvinte);

            categorias.inserir(new CategoriaTeste("Casas"));

            assertThat(avisos).isEmpty();
        }
    }
}
