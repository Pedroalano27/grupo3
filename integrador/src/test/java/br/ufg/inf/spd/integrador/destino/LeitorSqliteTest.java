package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.desktop.integracao.PublicadorDesktop;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.servico.ServicoEstacao;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao;
import br.ufg.inf.spd.desktop.servico.ServicoObservacao;
import br.ufg.inf.spd.desktop.servico.ServicoPesquisador;
import br.ufg.inf.spd.desktop.servico.Validacao;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** O leitor do SQLite devolve o mesmo payload e a mesma chave que o desktop publica. */
@DisplayName("LeitorSqlite: chaves e payloads iguais aos publicados pelo desktop")
class LeitorSqliteTest {

    @TempDir
    Path pasta;

    private BancoDeDados banco;
    private final List<CrudOperation> publicadas = new ArrayList<>();

    @BeforeEach
    void abrir() {
        banco = BancoDeDados.emArquivo(pasta.resolve("spd-desktop.db"));
        EsquemaDominio.inicializar(banco);
        new PublicadorDesktop(banco, publicadas::add).registrar();
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    @DisplayName("as cinco raízes, inclusive a investigação com equipe e laudo e uma alteração")
    void comoPublicado() {
        ServicoPesquisador pesquisadores = new ServicoPesquisador(banco);
        Pesquisador lia = pesquisadores.salvar(new Pesquisador("Lia", "lia@ufg.br", "UFG - IF", AreaDePesquisa.ATMOSFERA));
        Pesquisador teo = pesquisadores.salvar(new Pesquisador("Teo", "teo@ufg.br", "UFG - IF", AreaDePesquisa.METEOROS));
        Estacao go = new ServicoEstacao(banco).salvar(new Estacao("GO-01", "Goiânia", -16.68, -49.25,
                TipoEstacao.CAMERA_ALL_SKY));
        Evento evento = new ServicoEvento(banco).salvar(new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO,
                Instant.parse("2026-11-30T23:41:00Z")));
        Observacao camera = Observacao.camera(Instant.parse("2026-11-30T23:41:12Z"), -16.68, -49.25, go,
                "https://videos.exemplo.org/go-01.mp4");
        camera.setEvento(evento);
        new ServicoObservacao(banco).salvar(camera);
        new ServicoInvestigacao(banco).salvar(
                new Investigacao("Bólido de 30/11", evento, Instant.parse("2026-12-01T12:00:00Z")),
                List.of(new ServicoInvestigacao.Membro(lia.getId(), PapelNaInvestigacao.LIDER),
                        new ServicoInvestigacao.Membro(teo.getId(), PapelNaInvestigacao.ANALISTA)),
                new ServicoInvestigacao.DadosLaudo("Bólido confirmado", ClassificacaoEvento.BOLIDO, 0.9,
                        Instant.parse("2026-12-02T10:00:00Z")),
                new Validacao());
        teo.setInstituicao("UFG - EMC");
        pesquisadores.salvar(teo);

        Map<String, DadosDeRaiz> ultimas = new LinkedHashMap<>();
        for (CrudOperation operacao : publicadas) {
            ultimas.put(operacao.entityId(), Raiz.daEntidade(operacao.entity()).ler(operacao.data()));
        }
        assertThat(ultimas).hasSize(6);

        LeitorSqlite leitor = new LeitorSqlite(banco);
        for (DadosDeRaiz publicada : ultimas.values()) {
            Raiz raiz = Raiz.dosDados(publicada);
            assertThat(leitor.ler(raiz, publicada.id())).as(raiz.entidade()).contains(publicada);
            assertThat(leitor.chaves(raiz)).as(raiz.entidade()).containsEntry(publicada.id(), publicada.chave());
        }
        assertThat(leitor.chaves(Raiz.PESQUISADOR).get(teo.getId()).versao()).isEqualTo(1);
    }

    @Test
    @DisplayName("entidade removida some das chaves e não é lida")
    void removida() {
        ServicoEstacao estacoes = new ServicoEstacao(banco);
        Estacao temporaria = estacoes.salvar(new Estacao("TMP-01", "Temporária", -16.0, -49.0, TipoEstacao.CAMERA_CAMPO_ESTREITO));
        estacoes.excluir(temporaria.getId());

        LeitorSqlite leitor = new LeitorSqlite(banco);
        assertThat(publicadas).extracting(CrudOperation::operation)
                .containsExactly(OperationType.CREATE, OperationType.DELETE);
        assertThat(leitor.chaves(Raiz.ESTACAO)).isEmpty();
        assertThat(leitor.ler(Raiz.ESTACAO, temporaria.getId())).isEmpty();
    }
}
