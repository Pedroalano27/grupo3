package br.ufg.inf.spd.api.config;

import br.ufg.inf.spd.api.integracao.PublicadorApi;
import br.ufg.inf.spd.comum.redis.PublicacaoEmSegundoPlano;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Liga a publicação das gravações no Redis ({@link PublicadorApi}).
 *
 * <p>Ligada por padrão; {@code spd.publicar=false} desliga (os testes fazem isso, para não
 * mandar dados de teste ao Redis da máquina). O endereço do Redis vem de {@code REDIS_URL}. A
 * conexão só é aberta na primeira gravação: a API sobe mesmo com o Redis fora do ar.</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "spd.publicar", havingValue = "true", matchIfMissing = true)
public class ConfiguracaoPublicacao {

    /** Construtor usado pelo Spring. */
    public ConfiguracaoPublicacao() {
    }

    /**
     * Fila de publicação numa thread própria; fechada com o contexto.
     *
     * @return a publicação
     */
    @Bean(destroyMethod = "close")
    public PublicacaoEmSegundoPlano publicacaoRedis() {
        return PublicacaoEmSegundoPlano.noRedis();
    }

    /**
     * Ouvinte das gravações das raízes.
     *
     * @param publicacao fila de publicação
     * @return o publicador
     */
    @Bean
    public PublicadorApi publicadorApi(PublicacaoEmSegundoPlano publicacao) {
        return new PublicadorApi(publicacao::publicar);
    }
}
