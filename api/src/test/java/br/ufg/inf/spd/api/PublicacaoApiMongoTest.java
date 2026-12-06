package br.ufg.inf.spd.api;

import br.ufg.inf.spd.api.exemplo.DocumentoExemplo;
import br.ufg.inf.spd.api.exemplo.ServicoExemplo;
import br.ufg.inf.spd.api.integracao.PublicadorApi;
import br.ufg.inf.spd.api.modelo.Evento;
import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Laudo;
import br.ufg.inf.spd.api.modelo.Participante;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import br.ufg.inf.spd.api.servico.RecursoEmUsoException;
import br.ufg.inf.spd.api.servico.ServicoEvento;
import br.ufg.inf.spd.api.servico.ServicoInvestigacao;
import br.ufg.inf.spd.api.servico.ServicoPesquisador;
import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.InvestigacaoDados;
import br.ufg.inf.spd.comum.dados.PesquisadorDados;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Publicação das gravações da API com um MongoDB de verdade: confere que o Spring Data emite
 * o evento depois de {@code insert} e {@code save} e que a remoção sai pelo serviço. O
 * publicador daqui só guarda as mensagens (nada vai ao Redis). Ignorado sem Docker.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Publicação da API + MongoDB real (Testcontainers)")
class PublicacaoApiMongoTest {

    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12Z");
    private static final List<CrudOperation> ENVIADAS = new CopyOnWriteArrayList<>();

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    /** Publicador que só captura; a publicação real fica desligada nos testes. */
    @TestConfiguration
    static class Captura {
        @Bean
        PublicadorApi publicadorApi() {
            return new PublicadorApi(ENVIADAS::add);
        }
    }

    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private ServicoPesquisador pesquisadores;
    @Autowired
    private ServicoEvento eventos;
    @Autowired
    private ServicoInvestigacao investigacoes;
    @Autowired
    private ServicoExemplo exemplos;

    @BeforeEach
    void limpar() {
        List.of("pesquisadores", "eventos", "investigacoes", "exemplos")
                .forEach(colecao -> mongo.getCollection(colecao).deleteMany(new org.bson.Document()));
        ENVIADAS.clear();
    }

    @Test
    @DisplayName("criar publica CREATE (versão 0), atualizar publica UPDATE, remover publica DELETE com a chave")
    void cicloDoPesquisador() {
        Pesquisador ana = pesquisadores.criar(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        ana.setInstituicao("UFG - IF");
        Pesquisador editada = pesquisadores.atualizar(ana.getId(), ana);
        pesquisadores.remover(ana.getId());

        assertThat(ENVIADAS).extracting(CrudOperation::operation)
                .containsExactly(OperationType.CREATE, OperationType.UPDATE, OperationType.DELETE);
        assertThat(ENVIADAS).allSatisfy(op -> {
            assertThat(op.source()).isEqualTo(Source.BD2);
            assertThat(op.entity()).isEqualTo("Pesquisador");
            assertThat(op.entityId()).isEqualTo(ana.getId());
        });
        PesquisadorDados criada = (PesquisadorDados) Raiz.PESQUISADOR.ler(ENVIADAS.get(0).data());
        assertThat(criada.versao()).isZero();
        assertThat(criada.criadoEm()).isNotNull();
        PesquisadorDados alterada = (PesquisadorDados) Raiz.PESQUISADOR.ler(ENVIADAS.get(1).data());
        assertThat(alterada.versao()).isEqualTo(1);
        assertThat(alterada.instituicao()).isEqualTo("UFG - IF");
        assertThat(Raiz.lerChave(ENVIADAS.get(2).data()))
                .isEqualTo(new ChaveDeVersao(ana.getId(), editada.getVersao(), editada.getAtualizadoEm()));
    }

    @Test
    @DisplayName("o laudo gravado pelo subrecurso sai junto com a investigação, num UPDATE")
    void laudoPelaRaiz() {
        Pesquisador ana = pesquisadores.criar(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        Evento evento = eventos.criar(new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, MOMENTO));
        Investigacao investigacao = new Investigacao("Bólido de 30/11", evento.getId(), MOMENTO);
        investigacao.setParticipantes(List.of(new Participante(ana.getId(), PapelNaInvestigacao.LIDER)));
        Investigacao criada = investigacoes.criar(investigacao);
        ENVIADAS.clear();

        investigacoes.gravarLaudo(criada.getId(), new Laudo("Bólido confirmado", ClassificacaoEvento.BOLIDO, 0.9, null));
        investigacoes.removerLaudo(criada.getId());

        assertThat(ENVIADAS).extracting(CrudOperation::entity, CrudOperation::operation).containsExactly(
                org.assertj.core.groups.Tuple.tuple("Investigacao", OperationType.UPDATE),
                org.assertj.core.groups.Tuple.tuple("Investigacao", OperationType.UPDATE));
        InvestigacaoDados comLaudo = (InvestigacaoDados) Raiz.INVESTIGACAO.ler(ENVIADAS.get(0).data());
        assertThat(comLaudo.laudo()).isNotNull();
        assertThat(comLaudo.laudo().confianca()).isEqualTo(0.9);
        assertThat(comLaudo.participantes()).extracting(p -> p.pesquisadorId()).containsExactly(ana.getId());
        InvestigacaoDados semLaudo = (InvestigacaoDados) Raiz.INVESTIGACAO.ler(ENVIADAS.get(1).data());
        assertThat(semLaudo.laudo()).isNull();
        assertThat(semLaudo.versao()).isEqualTo(comLaudo.versao() + 1);
    }

    @Test
    @DisplayName("remoção recusada não publica; documento que não é raiz não publica")
    void semPublicacao() {
        Pesquisador ana = pesquisadores.criar(new Pesquisador("Ana", "ana@ufg.br", "UFG", AreaDePesquisa.METEOROS));
        Evento evento = eventos.criar(new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, MOMENTO));
        Investigacao investigacao = new Investigacao("Bólido de 30/11", evento.getId(), MOMENTO);
        investigacao.setParticipantes(List.of(new Participante(ana.getId(), PapelNaInvestigacao.LIDER)));
        investigacoes.criar(investigacao);
        ENVIADAS.clear();

        assertThatThrownBy(() -> pesquisadores.remover(ana.getId())).isInstanceOf(RecursoEmUsoException.class);
        DocumentoExemplo exemplo = exemplos.criar(new DocumentoExemplo("Mesa", 2));
        exemplos.remover(exemplo.getId());

        assertThat(ENVIADAS).isEmpty();
    }
}
