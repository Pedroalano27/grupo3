package br.ufg.inf.spd.desktop.persistencia;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/**
 * Entidade usada só nos testes: o lado "muitos" de uma relação 1:N, com a restrição
 * {@code REFERENCES} declarada em {@code columnDefinition}.
 */
@DatabaseTable(tableName = "item_teste")
public class ItemTeste extends EntidadeBase {

    @DatabaseField(canBeNull = false)
    private String nome;

    @DatabaseField(foreign = true, columnName = "categoria_id",
            columnDefinition = "VARCHAR(36) NOT NULL REFERENCES categoria_teste(id) ON DELETE RESTRICT")
    private CategoriaTeste categoria;

    ItemTeste() {
    }

    ItemTeste(String nome, CategoriaTeste categoria) {
        this.nome = nome;
        this.categoria = categoria;
    }

    String getNome() {
        return nome;
    }

    void setNome(String nome) {
        this.nome = nome;
    }

    CategoriaTeste getCategoria() {
        return categoria;
    }
}
