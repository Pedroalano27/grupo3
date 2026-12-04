package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.Raiz;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Tombstones num mapa, para testar as regras sem Redis. */
class TombstonesEmMemoria implements Tombstones {

    private final Map<String, ChaveDeVersao> chaves = new HashMap<>();

    @Override
    public Optional<ChaveDeVersao> buscar(Raiz raiz, String id) {
        return Optional.ofNullable(chaves.get(TombstonesRedis.chave(raiz, id)));
    }

    @Override
    public void registrar(Raiz raiz, ChaveDeVersao chave) {
        chaves.merge(TombstonesRedis.chave(raiz, chave.id()), chave,
                (atual, nova) -> atual.maiorQue(nova) ? atual : nova);
    }
}
