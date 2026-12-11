package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import br.ufg.inf.spd.comum.mensagem.InvalidMessageException;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.integrador.AplicadorDeOperacoes.Resultado;
import br.ufg.inf.spd.integrador.destino.Destino;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras do aplicador com destinos em memória: direção, versão e tombstones. */
@DisplayName("AplicadorDeOperacoes: direção, versão e tombstones")
class AplicadorDeOperacoesTest {

    /** Destino em memória com a mesma regra de chave do SQLite (no empate, aplica). */
    static final class DestinoEmMemoria implements Destino {
        final Source banco;
        final Map<String, DadosDeRaiz> gravados = new HashMap<>();
        final List<String> chamadas = new ArrayList<>();

        DestinoEmMemoria(Source banco) {
            this.banco = banco;
        }

        @Override
        public Source banco() {
            return banco;
        }

        @Override
        public boolean gravar(DadosDeRaiz dados) {
            chamadas.add("gravar " + dados.id());
            DadosDeRaiz atual = gravados.get(dados.id());
            if (atual != null && atual.chave().maiorQue(dados.chave())) {
                return false;
            }
            gravados.put(dados.id(), dados);
            return true;
        }

        @Override
        public boolean remover(Raiz raiz, ChaveDeVersao chave) {
            chamadas.add("remover " + chave.id());
            DadosDeRaiz atual = gravados.get(chave.id());
            if (atual == null || atual.chave().maiorQue(chave)) {
                return false;
            }
            gravados.remove(chave.id());
            return true;
        }
    }

    private final DestinoEmMemoria sqlite = new DestinoEmMemoria(Source.BD1);
    private final DestinoEmMemoria mongo = new DestinoEmMemoria(Source.BD2);
    private final AplicadorDeOperacoes aplicador =
            new AplicadorDeOperacoes(List.of(sqlite, mongo), new TombstonesEmMemoria());

    private static CrudOperation op(OperationType tipo, Source origem, DadosDeRaiz dados) {
        return Raiz.operacao(tipo, origem, dados);
    }

    @Test
    @DisplayName("o que vem do BD1 vai para o MongoDB, e o do BD2 para o SQLite")
    void direcao() {
        aplicador.aplicar(op(OperationType.CREATE, Source.BD1, Exemplos.rui()));
        aplicador.aplicar(op(OperationType.CREATE, Source.BD2, Exemplos.evento()));

        assertThat(mongo.gravados).containsOnlyKeys(Exemplos.RUI);
        assertThat(sqlite.gravados).containsOnlyKeys(Exemplos.EVENTO);
    }

    @Test
    @DisplayName("reaplicar a mesma mensagem não muda nada; uma mais antiga é descartada")
    void idempotencia() {
        PesquisadorDados v2 = Exemplos.ana(2, Exemplos.ALTERADO);
        assertThat(aplicador.aplicar(op(OperationType.UPDATE, Source.BD1, v2))).isEqualTo(Resultado.APLICADA);
        assertThat(aplicador.aplicar(op(OperationType.UPDATE, Source.BD1, v2))).isEqualTo(Resultado.APLICADA);
        assertThat(aplicador.aplicar(op(OperationType.UPDATE, Source.BD1, Exemplos.ana(1, Exemplos.ALTERADO))))
                .isEqualTo(Resultado.DESCARTADA_DESTINO_MAIS_NOVO);
        assertThat(mongo.gravados.get(Exemplos.ANA)).isEqualTo(v2);
    }

    @Test
    @DisplayName("depois do DELETE, uma gravação atrasada é descartada; uma mais nova passa por cima")
    void tombstone() {
        aplicador.aplicar(op(OperationType.CREATE, Source.BD2, Exemplos.ana(0, Exemplos.CRIADO)));
        assertThat(aplicador.aplicar(op(OperationType.DELETE, Source.BD2, Exemplos.ana(1, Exemplos.ALTERADO))))
                .isEqualTo(Resultado.REMOVIDA);

        assertThat(aplicador.aplicar(op(OperationType.UPDATE, Source.BD2, Exemplos.ana(1, Exemplos.CRIADO))))
                .isEqualTo(Resultado.DESCARTADA_REMOVIDA);
        assertThat(sqlite.gravados).isEmpty();

        Instant depois = Exemplos.ALTERADO.plusSeconds(60);
        assertThat(aplicador.aplicar(op(OperationType.UPDATE, Source.BD2, Exemplos.ana(2, depois))))
                .isEqualTo(Resultado.APLICADA);
    }

    @Test
    @DisplayName("DELETE de algo que o destino não tem só registra o tombstone")
    void remocaoSemEfeito() {
        assertThat(aplicador.aplicar(op(OperationType.DELETE, Source.BD1, Exemplos.rui())))
                .isEqualTo(Resultado.REMOCAO_SEM_EFEITO);
        assertThat(aplicador.aplicar(op(OperationType.CREATE, Source.BD1, Exemplos.rui())))
                .isEqualTo(Resultado.DESCARTADA_REMOVIDA);
    }

    @Test
    @DisplayName("entidade desconhecida, DELETE sem data e entityId diferente do id do data são inválidos")
    void invalidas() {
        String data = CrudOperationCodec.dataToJson(Exemplos.rui());
        assertThatThrownBy(() -> aplicador.aplicar(CrudOperation.create("Laudo", Source.BD1, "x", data)))
                .isInstanceOf(InvalidMessageException.class);
        assertThatThrownBy(() -> aplicador.aplicar(CrudOperation.delete("Pesquisador", Source.BD1, Exemplos.RUI)))
                .isInstanceOf(InvalidMessageException.class);
        assertThatThrownBy(() -> aplicador.aplicar(CrudOperation.update("Pesquisador", Source.BD1, "outro", data)))
                .isInstanceOf(InvalidMessageException.class);
        assertThat(mongo.chamadas).isEmpty();
    }
}
