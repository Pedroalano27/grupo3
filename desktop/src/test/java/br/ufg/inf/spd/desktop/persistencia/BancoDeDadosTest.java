package br.ufg.inf.spd.desktop.persistencia;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("BancoDeDados")
class BancoDeDadosTest {

    @Test
    @DisplayName("acrescenta foreign_keys=true à URL")
    void acrescentaChavesEstrangeiras() {
        assertThat(BancoDeDados.comChavesEstrangeiras("jdbc:sqlite:a.db"))
                .isEqualTo("jdbc:sqlite:a.db?foreign_keys=true");
        assertThat(BancoDeDados.comChavesEstrangeiras("jdbc:sqlite:a.db?journal_mode=WAL"))
                .isEqualTo("jdbc:sqlite:a.db?journal_mode=WAL&foreign_keys=true");
        assertThat(BancoDeDados.comChavesEstrangeiras("jdbc:sqlite:a.db?foreign_keys=false"))
                .isEqualTo("jdbc:sqlite:a.db?foreign_keys=false");
    }

    @Test
    @DisplayName("diagnóstico mostra chaves estrangeiras ligadas e as tabelas criadas")
    void diagnostico() {
        try (BancoDeDados banco = BancoDeDados.emMemoria()) {
            assertThat(banco.diagnostico().tabelas()).isZero();

            banco.repositorio(CategoriaTeste.class);
            banco.repositorio(ItemTeste.class);
            BancoDeDados.Diagnostico diagnostico = banco.diagnostico();

            assertThat(diagnostico.chavesEstrangeiras()).isTrue();
            assertThat(diagnostico.tabelas()).isEqualTo(2);
            assertThat(diagnostico.versaoSqlite()).matches("\\d+\\.\\d+\\.\\d+.*");
            assertThat(diagnostico.url()).endsWith("foreign_keys=true");
        }
    }

    @Test
    @DisplayName("repositorio devolve sempre a mesma instância para a mesma classe")
    void repositorioEmCache() {
        try (BancoDeDados banco = BancoDeDados.emMemoria()) {
            assertThat(banco.repositorio(CategoriaTeste.class))
                    .isSameAs(banco.repositorio(CategoriaTeste.class));
        }
    }

    @Test
    @DisplayName("dados em arquivo continuam lá depois de fechar e reabrir")
    void persisteEmArquivo(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("teste com espaço.db");
        String id;
        try (BancoDeDados banco = BancoDeDados.emArquivo(arquivo)) {
            id = banco.repositorio(CategoriaTeste.class).inserir(new CategoriaTeste("Casas")).getId();
        }

        try (BancoDeDados banco = BancoDeDados.emArquivo(arquivo)) {
            assertThat(banco.repositorio(CategoriaTeste.class).obter(id).getNome()).isEqualTo("Casas");
        }
    }

    @Test
    @DisplayName("transação confirma tudo quando o bloco termina bem")
    void transacaoConfirma() {
        try (BancoDeDados banco = BancoDeDados.emMemoria()) {
            Repositorio<CategoriaTeste> categorias = banco.repositorio(CategoriaTeste.class);
            Repositorio<ItemTeste> itens = banco.repositorio(ItemTeste.class);

            String nome = banco.emTransacao(() -> {
                CategoriaTeste casas = categorias.inserir(new CategoriaTeste("Casas"));
                itens.inserir(new ItemTeste("Casa 1", casas));
                return casas.getNome();
            });

            assertThat(nome).isEqualTo("Casas");
            assertThat(categorias.contar()).isEqualTo(1);
            assertThat(itens.contar()).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("transação desfaz tudo e relança a exceção original quando o bloco falha")
    void transacaoDesfaz() {
        try (BancoDeDados banco = BancoDeDados.emMemoria()) {
            Repositorio<CategoriaTeste> categorias = banco.repositorio(CategoriaTeste.class);

            assertThatThrownBy(() -> banco.emTransacao(() -> {
                categorias.inserir(new CategoriaTeste("Casas"));
                categorias.inserir(new CategoriaTeste("Casas"));
                return null;
            })).isInstanceOf(PersistenciaException.class).hasMessageContaining("UNIQUE");

            assertThat(categorias.contar()).isZero();
        }
    }

    @Test
    @DisplayName("transação com exceção verificada vira PersistenciaException")
    void transacaoComExcecaoVerificada() {
        try (BancoDeDados banco = BancoDeDados.emMemoria()) {
            assertThatThrownBy(() -> banco.emTransacao(() -> {
                throw new java.io.IOException("disco cheio");
            })).isInstanceOf(PersistenciaException.class).hasMessageContaining("transação desfeita");
        }
    }

    @Test
    @DisplayName("URL inválida gera PersistenciaException")
    void urlInvalida() {
        assertThatThrownBy(() -> new BancoDeDados("jdbc:naoexiste:x"))
                .isInstanceOf(PersistenciaException.class);
    }
}
