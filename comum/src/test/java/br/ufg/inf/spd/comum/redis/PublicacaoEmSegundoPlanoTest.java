package br.ufg.inf.spd.comum.redis;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.Source;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@DisplayName("PublicacaoEmSegundoPlano (publicador simulado)")
class PublicacaoEmSegundoPlanoTest {

    private static CrudOperation op(String id) {
        return CrudOperation.update("Pesquisador", Source.BD1, id, "{\"id\":\"" + id + "\"}");
    }

    /** Publicador que guarda o que recebeu e registra se foi fechado. */
    static final class Simulado implements Publisher {
        final List<String> recebidas;
        boolean fechado;

        Simulado(List<String> recebidas) {
            this.recebidas = recebidas;
        }

        @Override
        public long publishOperation(CrudOperation operation) {
            recebidas.add(operation.entityId());
            return 1;
        }

        @Override
        public void close() {
            fechado = true;
        }
    }

    @Test
    @DisplayName("publica em ordem, numa thread própria, e só conecta no primeiro envio")
    void emOrdem() {
        List<String> recebidas = new CopyOnWriteArrayList<>();
        AtomicInteger conexoes = new AtomicInteger();
        PublicacaoEmSegundoPlano publicacao = new PublicacaoEmSegundoPlano(() -> {
            conexoes.incrementAndGet();
            return new Simulado(recebidas);
        });
        assertThat(conexoes).hasValue(0);

        for (int i = 1; i <= 5; i++) {
            publicacao.publicar(op("id-" + i));
        }
        publicacao.close();

        assertThat(recebidas).containsExactly("id-1", "id-2", "id-3", "id-4", "id-5");
        assertThat(conexoes).hasValue(1);
    }

    @Test
    @DisplayName("com o Redis fora do ar, a operação é perdida sem exceção e a próxima tenta conectar de novo")
    void redisForaDoAr() {
        List<String> recebidas = new CopyOnWriteArrayList<>();
        AtomicInteger tentativas = new AtomicInteger();
        PublicacaoEmSegundoPlano publicacao = new PublicacaoEmSegundoPlano(() -> {
            if (tentativas.incrementAndGet() == 1) {
                throw new IllegalStateException("Connection refused");
            }
            return new Simulado(recebidas);
        });

        assertThatCode(() -> {
            publicacao.publicar(op("perdida"));
            publicacao.publicar(op("entregue"));
        }).doesNotThrowAnyException();
        publicacao.close();

        assertThat(recebidas).containsExactly("entregue");
        assertThat(tentativas).hasValue(2);
    }

    @Test
    @DisplayName("depois de encerrada, publicar não lança exceção")
    void depoisDeEncerrada() {
        PublicacaoEmSegundoPlano publicacao = new PublicacaoEmSegundoPlano(() -> new Simulado(new CopyOnWriteArrayList<>()));
        publicacao.close();

        assertThatCode(() -> publicacao.publicar(op("tarde"))).doesNotThrowAnyException();
    }
}
