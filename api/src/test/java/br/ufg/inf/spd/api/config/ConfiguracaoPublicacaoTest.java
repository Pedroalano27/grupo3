package br.ufg.inf.spd.api.config;

import br.ufg.inf.spd.api.integracao.PublicadorApi;
import br.ufg.inf.spd.api.servico.ServicoEstacao;
import br.ufg.inf.spd.api.servico.ServicoPesquisador;
import br.ufg.inf.spd.comum.redis.PublicacaoEmSegundoPlano;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Com a publicação ligada (o padrão fora dos testes), o contexto sobe sem Redis e sem
 * MongoDB: a conexão com o Redis só é aberta na primeira gravação.
 */
@SpringBootTest(properties = {"spd.publicar=true", "spring.data.mongodb.auto-index-creation=false"})
@DisplayName("ConfiguracaoPublicacao (contexto completo, sem Redis)")
class ConfiguracaoPublicacaoTest {

    @Autowired
    private ApplicationContext contexto;
    @Autowired
    private ServicoPesquisador pesquisadores;
    @Autowired
    private ServicoEstacao estacoes;

    @Test
    @DisplayName("o publicador existe e chega aos serviços para publicar as remoções")
    void publicadorLigado() {
        PublicadorApi publicador = contexto.getBean(PublicadorApi.class);

        assertThat(contexto.getBeansOfType(PublicacaoEmSegundoPlano.class)).hasSize(1);
        assertThat(ReflectionTestUtils.getField(pesquisadores, "publicador")).isSameAs(publicador);
        assertThat(ReflectionTestUtils.getField(estacoes, "publicador")).isSameAs(publicador);
    }
}
