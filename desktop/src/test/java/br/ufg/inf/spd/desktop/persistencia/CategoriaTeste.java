package br.ufg.inf.spd.desktop.persistencia;

import com.j256.ormlite.dao.ForeignCollection;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.field.ForeignCollectionField;
import com.j256.ormlite.table.DatabaseTable;

/** Entidade usada só nos testes: o lado "um" de uma relação 1:N. */
@DatabaseTable(tableName = "categoria_teste")
public class CategoriaTeste extends EntidadeBase {

    @DatabaseField(canBeNull = false, unique = true)
    private String nome;

    @ForeignCollectionField(eager = false, columnName = "itens")
    private ForeignCollection<ItemTeste> itens;

    CategoriaTeste() {
    }

    CategoriaTeste(String nome) {
        this.nome = nome;
    }

    String getNome() {
        return nome;
    }

    void setNome(String nome) {
        this.nome = nome;
    }

    ForeignCollection<ItemTeste> getItens() {
        return itens;
    }
}
