package br.ufg.inf.spd.comum.redis;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RedisConfig")
class RedisConfigTest {

    @Test
    @DisplayName("propriedade de sistema tem prioridade sobre a variável de ambiente")
    void propriedadeTemPrioridade() {
        assertThat(RedisConfig.resolver("redis://prop:1", "redis://env:2")).isEqualTo("redis://prop:1");
    }

    @Test
    @DisplayName("usa a variável de ambiente quando não há propriedade")
    void usaVariavelDeAmbiente() {
        assertThat(RedisConfig.resolver(null, " redis://env:2 ")).isEqualTo("redis://env:2");
        assertThat(RedisConfig.resolver("  ", "redis://env:2")).isEqualTo("redis://env:2");
    }

    @Test
    @DisplayName("sem configuração usa localhost:6379")
    void usaPadrao() {
        assertThat(RedisConfig.resolver(null, null)).isEqualTo(RedisConfig.URI_PADRAO);
        assertThat(RedisConfig.resolver("", "")).isEqualTo("redis://localhost:6379");
    }

    @Test
    @DisplayName("o canal é o mesmo do tutorial")
    void canalDoTutorial() {
        assertThat(RedisConfig.CRUD_CHANNEL).isEqualTo("crud-channel");
    }
}
