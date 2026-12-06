package br.ufg.inf.spd.desktop.integracao;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.InvestigacaoDados;
import br.ufg.inf.spd.comum.dados.ObservacaoDados;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Laudo;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.servico.ServicoEstacao;
import br.ufg.inf.spd.desktop.servico.ServicoEvento;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao.DadosLaudo;
import br.ufg.inf.spd.desktop.servico.ServicoInvestigacao.Membro;
import br.ufg.inf.spd.desktop.servico.ServicoObservacao;
import br.ufg.inf.spd.desktop.servico.ServicoPesquisador;
import br.ufg.inf.spd.desktop.servico.Validacao;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao.ANALISTA;
import static br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao.LIDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Publicação das gravações do desktop: uma mensagem por raiz, só depois do commit. */
@DisplayName("PublicadorDesktop (SQLite em memória, envio capturado)")
class PublicadorDesktopTest {

    private static final Instant MOMENTO = Instant.parse("2026-12-01T10:00:00Z");

    private BancoDeDados banco;
    private final List<CrudOperation> enviadas = new ArrayList<>();
    private ServicoPesquisador pesquisadores;
    private ServicoInvestigacao investigacoes;
    private Evento evento;
    private Pesquisador ana;
    private Pesquisador rui;

    @BeforeEach
    void abrir() {
        banco = BancoDeDados.emMemoria();
        EsquemaDominio.inicializar(banco);
        new PublicadorDesktop(banco, enviadas::add).registrar();
        pesquisadores = new ServicoPesquisador(banco);
        investigacoes = new ServicoInvestigacao(banco);
        evento = new ServicoEvento(banco).salvar(new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, MOMENTO));
        ana = pesquisadores.salvar(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        rui = pesquisadores.salvar(new Pesquisador("Rui", "rui@ufg.br", "UFG", AreaDePesquisa.METEOROS));
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    @DisplayName("cada cadastro fora de transação publica na hora, com origem BD1 e o estado gravado")
    void cadastroSimples() {
        assertThat(enviadas).extracting(CrudOperation::entity)
                .containsExactly("Evento", "Pesquisador", "Pesquisador");
        enviadas.clear();

        Pesquisador editada = pesquisadores.abrirParaEdicao(ana.getId(), ana.getVersao());
        editada.setInstituicao("UFG - IF");
        pesquisadores.salvar(editada);

        assertThat(enviadas).hasSize(1);
        CrudOperation op = enviadas.get(0);
        assertThat(op.operation()).isEqualTo(OperationType.UPDATE);
        assertThat(op.source()).isEqualTo(Source.BD1);
        assertThat(op.entityId()).isEqualTo(ana.getId());
        PesquisadorDados dados = (PesquisadorDados) Raiz.PESQUISADOR.ler(op.data());
        assertThat(dados.instituicao()).isEqualTo("UFG - IF");
        assertThat(dados.versao()).isEqualTo(ana.getVersao() + 1);
    }

    @Test
    @DisplayName("investigação com equipe e laudo gera uma mensagem só, com o agregado inteiro")
    void agregadoInvestigacao() {
        enviadas.clear();

        Investigacao criada = investigacoes.salvar(new Investigacao("Bólido de 30/11", evento, MOMENTO),
                List.of(new Membro(ana.getId(), LIDER), new Membro(rui.getId(), ANALISTA)),
                new DadosLaudo("Bólido confirmado", ClassificacaoEvento.BOLIDO, 0.9, null), new Validacao());

        assertThat(enviadas).hasSize(1);
        CrudOperation op = enviadas.get(0);
        assertThat(op.entity()).isEqualTo("Investigacao");
        assertThat(op.operation()).isEqualTo(OperationType.CREATE);
        InvestigacaoDados dados = (InvestigacaoDados) Raiz.INVESTIGACAO.ler(op.data());
        assertThat(dados.eventoId()).isEqualTo(evento.getId());
        assertThat(dados.participantes()).extracting(p -> p.pesquisadorId())
                .containsExactlyInAnyOrder(ana.getId(), rui.getId());
        assertThat(dados.laudo()).isNotNull();
        assertThat(dados.laudo().confianca()).isEqualTo(0.9);

        enviadas.clear();
        Investigacao aberta = investigacoes.abrirParaEdicao(criada.getId(), criada.getVersao());
        investigacoes.salvar(aberta, List.of(new Membro(ana.getId(), ANALISTA), new Membro(rui.getId(), LIDER)),
                null, new Validacao());

        assertThat(enviadas).hasSize(1);
        InvestigacaoDados editada = (InvestigacaoDados) Raiz.INVESTIGACAO.ler(enviadas.get(0).data());
        assertThat(editada.versao()).isEqualTo(criada.getVersao() + 1);
        assertThat(editada.laudo()).as("o laudo removido não vai na mensagem").isNull();
        assertThat(editada.participantes()).filteredOn(p -> p.papel() == LIDER)
                .extracting(p -> p.pesquisadorId()).containsExactly(rui.getId());
    }

    @Test
    @DisplayName("transação desfeita não publica nada")
    void rollbackNaoPublica() throws SQLException {
        Investigacao criada = investigacoes.salvar(new Investigacao("Bólido de 30/11", evento, MOMENTO),
                List.of(new Membro(ana.getId(), LIDER)), null, new Validacao());
        banco.repositorio(Laudo.class).dao().executeRaw(
                "CREATE TRIGGER falha_laudo BEFORE INSERT ON laudo BEGIN SELECT RAISE(ABORT, 'falha simulada'); END");
        enviadas.clear();

        Investigacao aberta = investigacoes.abrirParaEdicao(criada.getId(), criada.getVersao());
        assertThatThrownBy(() -> investigacoes.salvar(aberta, List.of(new Membro(ana.getId(), LIDER)),
                new DadosLaudo("Bólido", ClassificacaoEvento.BOLIDO, 0.8, null), new Validacao()))
                .isInstanceOf(RuntimeException.class);

        assertThat(enviadas).isEmpty();
    }

    @Test
    @DisplayName("exclusão publica DELETE com a chave de versão do último estado")
    void exclusao() {
        Investigacao criada = investigacoes.salvar(new Investigacao("Bólido de 30/11", evento, MOMENTO),
                List.of(new Membro(ana.getId(), LIDER)),
                new DadosLaudo("Bólido", ClassificacaoEvento.BOLIDO, 0.8, null), new Validacao());
        enviadas.clear();

        investigacoes.excluir(criada.getId());

        assertThat(enviadas).hasSize(1);
        CrudOperation op = enviadas.get(0);
        assertThat(op.operation()).isEqualTo(OperationType.DELETE);
        assertThat(op.entityId()).isEqualTo(criada.getId());
        assertThat(Raiz.lerChave(op.data()))
                .isEqualTo(new ChaveDeVersao(criada.getId(), criada.getVersao(), criada.getAtualizadoEm()));
    }

    @Test
    @DisplayName("observação de câmera leva os ids da estação e do evento")
    void observacaoDeCamera() {
        Estacao goiania = new ServicoEstacao(banco)
                .salvar(new Estacao("GO-01", "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY));
        enviadas.clear();
        Observacao camera = Observacao.camera(MOMENTO, -16.68, -49.25, goiania, "https://exemplo.org/v.mp4");
        camera.setEvento(evento);

        new ServicoObservacao(banco).salvar(camera);

        assertThat(enviadas).hasSize(1);
        ObservacaoDados dados = (ObservacaoDados) Raiz.OBSERVACAO.ler(enviadas.get(0).data());
        assertThat(dados.estacaoId()).isEqualTo(goiania.getId());
        assertThat(dados.eventoId()).isEqualTo(evento.getId());
        assertThat(dados.urlVideo()).isEqualTo("https://exemplo.org/v.mp4");
    }
}
