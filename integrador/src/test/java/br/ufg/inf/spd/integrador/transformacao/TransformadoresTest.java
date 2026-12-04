package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.api.integracao.DadosDaApi;
import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.ObservacaoVisual;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.InvestigacaoDados;
import br.ufg.inf.spd.desktop.integracao.DadosDoDesktop;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao;
import br.ufg.inf.spd.integrador.Exemplos;
import br.ufg.inf.spd.integrador.destino.DestinoSqlite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ida e volta pelos transformadores: payload → banco de destino → payload montado por quem
 * publica naquele lado. Se os dois payloads forem iguais, nenhum campo se perdeu nem mudou de
 * precisão na transformação.
 */
@DisplayName("Transformadores: payload → desktop/API → payload")
class TransformadoresTest {

    private final Transformadores transformadores = new Transformadores();
    private BancoDeDados banco;

    @BeforeEach
    void abrir() {
        banco = BancoDeDados.emMemoria();
        EsquemaDominio.inicializar(banco);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    private List<DadosDeRaiz> todos() {
        return List.of(Exemplos.ana(3, Exemplos.ALTERADO), Exemplos.rui(), Exemplos.estacao(), Exemplos.evento(),
                Exemplos.camera(), Exemplos.visual(), Exemplos.investigacao(5, Exemplos.ALTERADO));
    }

    @Test
    @DisplayName("API: cada raiz volta igual, com id, versão e datas da origem")
    void idaEVoltaPelaApi() {
        for (DadosDeRaiz dados : todos()) {
            assertThat(DadosDaApi.de(transformadores.paraApi(dados))).as(dados.id()).isEqualTo(dados);
        }
    }

    @Test
    @DisplayName("API: a observação vira a subclasse do tipo e a estação ganha o ponto GeoJSON")
    void modeloDaApi() {
        assertThat(transformadores.paraApi(Exemplos.camera())).isInstanceOf(ObservacaoCamera.class);
        assertThat(transformadores.paraApi(Exemplos.visual())).isInstanceOf(ObservacaoVisual.class);
        Estacao estacao = (Estacao) transformadores.paraApi(Exemplos.estacao());
        assertThat(estacao.getLocalizacao().getX()).isEqualTo(-49.25);
        assertThat(estacao.getLocalizacao().getY()).isEqualTo(-16.68);
    }

    @Test
    @DisplayName("SQLite: gravar pelo integrador e reler pelo desktop devolve o mesmo payload")
    void idaEVoltaPeloSqlite() {
        DestinoSqlite destino = new DestinoSqlite(banco, transformadores);
        todos().forEach(destino::gravar);

        assertThat(DadosDoDesktop.de(banco.repositorio(Pesquisador.class).obter(Exemplos.ANA)))
                .isEqualTo(Exemplos.ana(3, Exemplos.ALTERADO));
        assertThat(DadosDoDesktop.de(banco.repositorio(br.ufg.inf.spd.desktop.modelo.Estacao.class)
                .obter(Exemplos.ESTACAO))).isEqualTo(Exemplos.estacao());
        assertThat(DadosDoDesktop.de(banco.repositorio(Evento.class).obter(Exemplos.EVENTO)))
                .isEqualTo(Exemplos.evento());
        assertThat(DadosDoDesktop.de(banco.repositorio(Observacao.class).obter(Exemplos.CAMERA)))
                .isEqualTo(Exemplos.camera());
        assertThat(DadosDoDesktop.de(banco.repositorio(Observacao.class).obter(Exemplos.VISUAL)))
                .isEqualTo(Exemplos.visual());

        ServicoInvestigacao servico = new ServicoInvestigacao(banco, Clock.systemUTC());
        Investigacao investigacao = banco.repositorio(Investigacao.class).obter(Exemplos.INVESTIGACAO);
        InvestigacaoDados relida = DadosDoDesktop.de(investigacao, servico.equipe(Exemplos.INVESTIGACAO),
                servico.laudo(Exemplos.INVESTIGACAO).orElse(null));
        assertThat(ordenada(relida)).isEqualTo(ordenada(Exemplos.investigacao(5, Exemplos.ALTERADO)));
    }

    private static InvestigacaoDados ordenada(InvestigacaoDados d) {
        return new InvestigacaoDados(d.id(), d.versao(), d.criadoEm(), d.atualizadoEm(), d.titulo(), d.eventoId(),
                d.status(), d.abertaEm(),
                d.participantes().stream().sorted(Comparator.comparing(p -> p.id())).toList(), d.laudo());
    }
}
