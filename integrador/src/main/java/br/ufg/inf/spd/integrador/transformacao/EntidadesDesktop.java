package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;

import java.util.List;
import java.util.Objects;

/**
 * Resultado da transformação para o SQLite: a linha da raiz e as linhas das partes do
 * agregado (participações e laudo, só na Investigação), na ordem de inserção.
 *
 * @param raiz   entidade raiz, com o id da origem
 * @param partes partes do agregado; vazia nas demais raízes
 */
public record EntidadesDesktop(EntidadeBase raiz, List<EntidadeBase> partes) {

    /** Exige a raiz e copia as partes. */
    public EntidadesDesktop {
        Objects.requireNonNull(raiz, "raiz");
        partes = partes == null ? List.of() : List.copyOf(partes);
    }

    /**
     * Agregado sem partes.
     *
     * @param raiz entidade raiz
     * @return o resultado
     */
    public static EntidadesDesktop so(EntidadeBase raiz) {
        return new EntidadesDesktop(raiz, List.of());
    }
}
