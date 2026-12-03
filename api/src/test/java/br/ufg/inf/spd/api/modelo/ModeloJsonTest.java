package br.ufg.inf.spd.api.modelo;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Formato JSON do domínio, com o {@link JsonMapper} configurado pela aplicação (o mesmo dos
 * controladores). Usa a mesma configuração do {@code ApiApplicationTest}, para reaproveitar o
 * contexto, e não acessa o MongoDB.
 */
@SpringBootTest(properties = "spring.data.mongodb.auto-index-creation=false")
@AutoConfigureMockMvc
@DisplayName("Modelo de domínio em JSON (Jackson da aplicação)")
class ModeloJsonTest {

    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12.250Z");
    private static final String URL = "https://videos.exemplo.org/bolido.mp4";

    @Autowired
    private JsonMapper json;

    @Test
    @DisplayName("observação: tipo vai no JSON, localizacao não, e a leitura cria a subclasse certa")
    void observacaoPolimorfica() {
        ObservacaoCamera camera = new ObservacaoCamera(MOMENTO, -16.68, -49.25, "estacao-1", URL);
        camera.setFps(30.0);

        JsonNode escrito = json.valueToTree(camera);
        Observacao lida = json.readValue(json.writeValueAsString(camera), Observacao.class);

        assertThat(escrito.get("tipo").asString()).isEqualTo("CAMERA");
        assertThat(escrito.has("localizacao")).isFalse();
        assertThat(escrito.get("ocorridaEm").asString()).isEqualTo("2026-11-30T23:41:12.250Z");
        assertThat(lida).isInstanceOf(ObservacaoCamera.class);
        ObservacaoCamera lidaCamera = (ObservacaoCamera) lida;
        assertThat(lidaCamera.getEstacaoId()).isEqualTo("estacao-1");
        assertThat(lidaCamera.getFps()).isEqualTo(30.0);
        assertThat(lidaCamera.getLocalizacao().getX()).isEqualTo(-49.25);
        assertThat(lidaCamera.getLocalizacao().getY()).isEqualTo(-16.68);
    }

    @Test
    @DisplayName("observação: o cliente escolhe o tipo pelo campo tipo; tipo desconhecido é recusado")
    void tipoNoCorpo() {
        String visual = """
                {"tipo": "VISUAL", "ocorridaEm": "2026-11-30T23:41:12.250Z",
                 "latitude": -16.7, "longitude": -49.3, "observador": "astro_ana"}""";

        assertThat(json.readValue(visual, Observacao.class)).isInstanceOf(ObservacaoVisual.class);
        assertThatThrownBy(() -> json.readValue(visual.replace("VISUAL", "RADAR"), Observacao.class))
                .isInstanceOf(JacksonException.class);
    }

    @Test
    @DisplayName("evento: as regras de validação não aparecem como campos no JSON")
    void eventoSemCamposDeValidacao() {
        Evento evento = new Evento("at-2026-0001", ClassificacaoEvento.BOLIDO, MOMENTO);

        JsonNode escrito = json.valueToTree(evento);

        assertThat(escrito.get("codigo").asString()).isEqualTo("AT-2026-0001");
        assertThat(escrito.has("periodoValido")).isFalse();
        assertThat(escrito.has("posicaoEstimadaCompleta")).isFalse();
    }

    @Test
    @DisplayName("investigação: o laudo sai no JSON, mas um laudo enviado no corpo é ignorado")
    void laudoSomenteLeitura() {
        Investigacao investigacao = new Investigacao("Bólido de 30/11", "evento-1", MOMENTO);
        investigacao.setParticipantes(List.of(new Participante("pesquisador-1", PapelNaInvestigacao.LIDER)));
        investigacao.setLaudo(new Laudo("Bólido esporádico.", ClassificacaoEvento.BOLIDO, 0.8, MOMENTO));

        String escrito = json.writeValueAsString(investigacao);
        Investigacao lida = json.readValue(escrito, Investigacao.class);

        assertThat(json.readTree(escrito).get("laudo").get("confianca").asDouble()).isEqualTo(0.8);
        assertThat(lida.getLaudo()).isNull();
        assertThat(lida.getParticipantes()).singleElement()
                .extracting(Participante::getPapel).isEqualTo(PapelNaInvestigacao.LIDER);
    }
}
