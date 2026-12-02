package br.ufg.inf.spd.desktop.persistencia;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("EntidadeBase")
class EntidadeBaseTest {

    @Test
    @DisplayName("entidades da mesma classe com o mesmo id são iguais")
    void igualdadePorId() {
        CategoriaTeste a = new CategoriaTeste("A");
        a.setId("x");
        CategoriaTeste b = new CategoriaTeste("B");
        b.setId("x");

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
    }

    @Test
    @DisplayName("classes diferentes com o mesmo id não são iguais")
    void classesDiferentes() {
        CategoriaTeste categoria = new CategoriaTeste("A");
        categoria.setId("x");
        ItemTeste item = new ItemTeste("A", null);
        item.setId("x");

        assertThat(categoria).isNotEqualTo(item);
    }

    @Test
    @DisplayName("entidades sem id só são iguais a si mesmas")
    void semId() {
        CategoriaTeste a = new CategoriaTeste("A");
        CategoriaTeste b = new CategoriaTeste("A");

        assertThat(a).isEqualTo(a).isNotEqualTo(b).isNotEqualTo(null);
    }

    @Test
    @DisplayName("toString mostra a classe, o id e a versão")
    void textoDescritivo() {
        CategoriaTeste a = new CategoriaTeste("A");
        a.setId("x");

        assertThat(a).hasToString("CategoriaTeste[id=x, versao=0]");
    }
}
