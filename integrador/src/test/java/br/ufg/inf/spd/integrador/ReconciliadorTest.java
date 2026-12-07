package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.integrador.AplicadorDeOperacoes.Resultado;
import br.ufg.inf.spd.integrador.AplicadorDeOperacoesTest.DestinoEmMemoria;
import br.ufg.inf.spd.integrador.Reconciliador.Item;
import br.ufg.inf.spd.integrador.Reconciliador.Relatorio;
import br.ufg.inf.spd.integrador.destino.Destino;
import br.ufg.inf.spd.integrador.destino.LeitorDeBanco;
import com.mongodb.MongoTimeoutException;
import io.lettuce.core.RedisCommandTimeoutException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** Regras da reconciliação com os dois bancos em memória. */
@DisplayName("Reconciliador: diferenças, ordem, tombstones e falhas")
class ReconciliadorTest {

    /** Lê um destino em memória como se fosse o banco. */
    record LeitorEmMemoria(DestinoEmMemoria destino) implements LeitorDeBanco {
        @Override
        public Source banco() {
            return destino.banco;
        }

        @Override
        public Map<String, ChaveDeVersao> chaves(Raiz raiz) {
            return destino.gravados.values().stream()
                    .filter(dados -> Raiz.dosDados(dados) == raiz)
                    .collect(Collectors.toMap(DadosDeRaiz::id, DadosDeRaiz::chave));
        }

        @Override
        public Optional<DadosDeRaiz> ler(Raiz raiz, String id) {
            return Optional.ofNullable(destino.gravados.get(id)).filter(dados -> Raiz.dosDados(dados) == raiz);
        }
    }

    /** Destino que falha nos ids marcados e repassa o resto. */
    static final class DestinoComFalha implements Destino {
        final DestinoEmMemoria real;
        final Set<String> falhar = new HashSet<>();
        RuntimeException falha = new IllegalStateException("E11000 duplicate key error, index: email_1");

        DestinoComFalha(DestinoEmMemoria real) {
            this.real = real;
        }

        @Override
        public Source banco() {
            return real.banco();
        }

        @Override
        public boolean gravar(DadosDeRaiz dados) {
            if (falhar.contains(dados.id())) {
                throw falha;
            }
            return real.gravar(dados);
        }

        @Override
        public boolean remover(Raiz raiz, ChaveDeVersao chave) {
            return real.remover(raiz, chave);
        }
    }

    private final DestinoEmMemoria sqlite = new DestinoEmMemoria(Source.BD1);
    private final DestinoEmMemoria mongo = new DestinoEmMemoria(Source.BD2);
    private final DestinoComFalha mongoComFalha = new DestinoComFalha(mongo);
    private final TombstonesEmMemoria tombstones = new TombstonesEmMemoria();
    private final Reconciliador reconciliador = new Reconciliador(
            List.of(new LeitorEmMemoria(sqlite), new LeitorEmMemoria(mongo)),
            new AplicadorDeOperacoes(List.of(sqlite, mongoComFalha), tombstones), tombstones);

    private static void gravar(DestinoEmMemoria destino, DadosDeRaiz... dados) {
        for (DadosDeRaiz d : dados) {
            destino.gravados.put(d.id(), d);
        }
    }

    @Test
    @DisplayName("chaves iguais: nada a fazer")
    void iguais() {
        gravar(sqlite, Exemplos.ana(1, Exemplos.ALTERADO), Exemplos.evento());
        gravar(mongo, Exemplos.ana(1, Exemplos.ALTERADO), Exemplos.evento());

        Relatorio relatorio = reconciliador.reconciliar();

        assertThat(relatorio.completa()).isTrue();
        assertThat(relatorio.iguais()).isEqualTo(2);
        assertThat(relatorio.itens()).isEmpty();
        assertThat(sqlite.chamadas).isEmpty();
        assertThat(mongo.chamadas).isEmpty();
    }

    @Test
    @DisplayName("o que falta ou está atrasado de um lado vem do outro; a segunda rodada não acha nada")
    void gravacoesPerdidas() {
        gravar(sqlite, Exemplos.ana(1, Exemplos.CRIADO), Exemplos.rui());
        gravar(mongo, Exemplos.ana(2, Exemplos.ALTERADO), Exemplos.evento());

        Relatorio relatorio = reconciliador.reconciliar();

        assertThat(relatorio.itens()).extracting(Item::id, Item::tipo, Item::destino, Item::resultado)
                .containsExactly(
                        tuple(Exemplos.ANA, OperationType.UPDATE, Source.BD1, Resultado.APLICADA),
                        tuple(Exemplos.RUI, OperationType.CREATE, Source.BD2, Resultado.APLICADA),
                        tuple(Exemplos.EVENTO, OperationType.CREATE, Source.BD1, Resultado.APLICADA));
        assertThat(relatorio.para(Source.BD1)).isEqualTo(2);
        assertThat(relatorio.para(Source.BD2)).isEqualTo(1);
        assertThat(sqlite.gravados).isEqualTo(mongo.gravados);
        assertThat(sqlite.gravados.get(Exemplos.ANA)).isEqualTo(Exemplos.ana(2, Exemplos.ALTERADO));

        Relatorio segunda = reconciliador.reconciliar();
        assertThat(segunda.itens()).isEmpty();
        assertThat(segunda.iguais()).isEqualTo(3);
    }

    @Test
    @DisplayName("mesma versão: vence a alteração mais recente")
    void empateNaVersao() {
        gravar(sqlite, Exemplos.ana(1, Exemplos.ALTERADO));
        gravar(mongo, Exemplos.ana(1, Exemplos.CRIADO));

        assertThat(reconciliador.reconciliar().itens()).extracting(Item::destino).containsExactly(Source.BD2);
        assertThat(mongo.gravados.get(Exemplos.ANA)).isEqualTo(Exemplos.ana(1, Exemplos.ALTERADO));
    }

    @Test
    @DisplayName("gravações na ordem das raízes, para as chaves estrangeiras do SQLite já existirem")
    void ordemDasGravacoes() {
        gravar(mongo, Exemplos.investigacao(0, Exemplos.CRIADO), Exemplos.camera(), Exemplos.evento(),
                Exemplos.estacao(), Exemplos.ana(0, Exemplos.CRIADO));

        reconciliador.reconciliar();

        assertThat(sqlite.chamadas).containsExactly("gravar " + Exemplos.ANA, "gravar " + Exemplos.ESTACAO,
                "gravar " + Exemplos.EVENTO, "gravar " + Exemplos.CAMERA, "gravar " + Exemplos.INVESTIGACAO);
    }

    @Test
    @DisplayName("só de um lado com tombstone mais novo: a remoção é aplicada, das filhas para as mães")
    void orfaoRemovido() {
        gravar(mongo, Exemplos.estacao(), Exemplos.evento(), Exemplos.camera());
        tombstones.registrar(Raiz.ESTACAO, Exemplos.estacao().chave());
        tombstones.registrar(Raiz.EVENTO, Exemplos.evento().chave());
        tombstones.registrar(Raiz.OBSERVACAO, Exemplos.camera().chave());

        Relatorio relatorio = reconciliador.reconciliar();

        assertThat(mongo.chamadas).containsExactly("remover " + Exemplos.CAMERA, "remover " + Exemplos.EVENTO,
                "remover " + Exemplos.ESTACAO);
        assertThat(mongo.gravados).isEmpty();
        assertThat(sqlite.gravados).isEmpty();
        assertThat(relatorio.itens()).extracting(Item::tipo, Item::destino, Item::resultado)
                .containsOnly(tuple(OperationType.DELETE, Source.BD2, Resultado.REMOVIDA));
    }

    @Test
    @DisplayName("só de um lado com tombstone mais antigo: foi alterada depois da remoção e é recriada")
    void orfaoMaisNovoQueARemocao() {
        gravar(sqlite, Exemplos.ana(3, Exemplos.ALTERADO));
        tombstones.registrar(Raiz.PESQUISADOR, Exemplos.ana(2, Exemplos.ALTERADO).chave());

        Relatorio relatorio = reconciliador.reconciliar();

        assertThat(relatorio.itens()).extracting(Item::tipo, Item::destino, Item::resultado)
                .containsExactly(tuple(OperationType.CREATE, Source.BD2, Resultado.APLICADA));
        assertThat(mongo.gravados).containsKey(Exemplos.ANA);
    }

    @Test
    @DisplayName("entidade que some da origem entre a comparação e a leitura é deixada para a próxima rodada")
    void sumiuDuranteARodada() {
        gravar(sqlite, Exemplos.rui());
        LeitorEmMemoria real = new LeitorEmMemoria(sqlite);
        LeitorDeBanco removidaDepois = new LeitorDeBanco() {
            @Override
            public Source banco() {
                return Source.BD1;
            }

            @Override
            public Map<String, ChaveDeVersao> chaves(Raiz raiz) {
                return real.chaves(raiz);
            }

            @Override
            public Optional<DadosDeRaiz> ler(Raiz raiz, String id) {
                return Optional.empty();
            }
        };
        Reconciliador comRemocao = new Reconciliador(List.of(removidaDepois, new LeitorEmMemoria(mongo)),
                new AplicadorDeOperacoes(List.of(sqlite, mongo), tombstones), tombstones);

        Relatorio relatorio = comRemocao.reconciliar();

        assertThat(relatorio.completa()).isTrue();
        assertThat(relatorio.itens()).isEmpty();
        assertThat(mongo.chamadas).isEmpty();
    }

    @Test
    @DisplayName("falha de dado fica no relatório e não para a rodada; volta na rodada seguinte")
    void falhaDeDado() {
        gravar(sqlite, Exemplos.ana(0, Exemplos.CRIADO), Exemplos.rui());
        mongoComFalha.falhar.add(Exemplos.ANA);

        Relatorio relatorio = reconciliador.reconciliar();

        assertThat(relatorio.completa()).isTrue();
        assertThat(relatorio.falhas()).isEqualTo(1);
        assertThat(relatorio.aplicadas()).isEqualTo(1);
        assertThat(relatorio.itens()).filteredOn(i -> i.falha() != null).singleElement()
                .satisfies(i -> assertThat(i.falha()).contains("duplicate key"));
        assertThat(mongo.gravados).containsOnlyKeys(Exemplos.RUI);

        assertThat(reconciliador.reconciliar().falhas()).as("tentada de novo").isEqualTo(1);
    }

    @Test
    @DisplayName("banco fora do ar no meio da rodada: para e deixa o resto para a próxima")
    void bancoForaDoAr() {
        gravar(sqlite, Exemplos.ana(0, Exemplos.CRIADO), Exemplos.rui());
        mongoComFalha.falhar.add(Exemplos.ANA);
        mongoComFalha.falha = new MongoTimeoutException("Timed out while waiting for a server");

        Relatorio relatorio = reconciliador.reconciliar();

        assertThat(relatorio.completa()).isFalse();
        assertThat(relatorio.interrupcao()).contains("Timed out");
        assertThat(relatorio.itens()).isEmpty();
        assertThat(mongo.gravados).as("o Rui fica para a próxima rodada").isEmpty();
    }

    @Test
    @DisplayName("Redis fora do ar (tombstones): a rodada para antes de aplicar")
    void redisForaDoAr() {
        gravar(sqlite, Exemplos.rui());
        Tombstones semRedis = new Tombstones() {
            @Override
            public Optional<ChaveDeVersao> buscar(Raiz raiz, String id) {
                throw new RedisCommandTimeoutException("Command timed out after 5 second(s)");
            }

            @Override
            public void registrar(Raiz raiz, ChaveDeVersao chave) {
                throw new RedisCommandTimeoutException("Command timed out after 5 second(s)");
            }
        };
        Reconciliador semTombstones = new Reconciliador(
                List.of(new LeitorEmMemoria(sqlite), new LeitorEmMemoria(mongo)),
                new AplicadorDeOperacoes(List.of(sqlite, mongo), semRedis), semRedis);

        Relatorio relatorio = semTombstones.reconciliar();

        assertThat(relatorio.completa()).isFalse();
        assertThat(relatorio.interrupcao()).contains("timed out");
        assertThat(mongo.chamadas).isEmpty();
    }
}
