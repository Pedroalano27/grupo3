package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;

import java.util.function.Supplier;

/** Referências do ORMLite montadas só com o id: basta para gravar a chave estrangeira. */
final class Referencias {

    private Referencias() {
    }

    static <T extends EntidadeBase> T porId(String id, Supplier<T> nova) {
        if (id == null) {
            return null;
        }
        T referencia = nova.get();
        referencia.setId(id);
        return referencia;
    }
}
