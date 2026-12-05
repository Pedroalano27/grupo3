package br.ufg.inf.spd.api.servico;

import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Laudo;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.ObservacaoVisual;
import br.ufg.inf.spd.api.modelo.Participante;
import br.ufg.inf.spd.api.repositorio.RepositorioEstacao;
import br.ufg.inf.spd.api.repositorio.RepositorioEvento;
import br.ufg.inf.spd.api.repositorio.RepositorioInvestigacao;
import br.ufg.inf.spd.api.repositorio.RepositorioObservacao;
import br.ufg.inf.spd.api.repositorio.RepositorioPesquisador;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoOperations;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Regras de cada serviço do domínio, com os repositórios simulados pelo Mockito. */
@ExtendWith(MockitoExtension.class)
@DisplayName("Serviços do domínio (repositórios simulados)")
class ServicosDominioTest {

    private static final Instant MOMENTO = Instant.parse("2026-11-30T23:41:12Z");

    @Mock
    private RepositorioPesquisador pesquisadores;
    @Mock
    private RepositorioEstacao estacoes;
    @Mock
    private RepositorioEvento eventos;
    @Mock
    private RepositorioObservacao observacoes;
    @Mock
    private RepositorioInvestigacao investigacoes;
    @Mock
    private MongoOperations mongo;

    @Nested
    @DisplayName("ServicoPesquisador")
    class Pesquisadores {

        @Test
        @DisplayName("não remove quem participa de investigação")
        void removerEmUso() {
            ServicoPesquisador servico = new ServicoPesquisador(pesquisadores, investigacoes);
            when(pesquisadores.existsById("p1")).thenReturn(true);
            when(investigacoes.existsByParticipantesPesquisadorId("p1")).thenReturn(true);

            assertThatThrownBy(() -> servico.remover("p1")).isInstanceOf(RecursoEmUsoException.class);
            verify(pesquisadores, never()).deleteById(any());
        }
    }

    @Nested
    @DisplayName("ServicoEstacao")
    class Estacoes {

        @Test
        @DisplayName("não remove estação com observações de câmera")
        void removerEmUso() {
            ServicoEstacao servico = new ServicoEstacao(estacoes, observacoes, mongo);
            when(estacoes.existsById("e1")).thenReturn(true);
            when(observacoes.existsByEstacaoId("e1")).thenReturn(true);

            assertThatThrownBy(() -> servico.remover("e1")).isInstanceOf(RecursoEmUsoException.class);
            verify(estacoes, never()).deleteById(any());
        }

        @Test
        @DisplayName("remove estação sem observações")
        void removerLivre() {
            ServicoEstacao servico = new ServicoEstacao(estacoes, observacoes, mongo);
            when(estacoes.existsById("e1")).thenReturn(true);

            servico.remover("e1");
            verify(estacoes).deleteById("e1");
        }
    }

    @Nested
    @DisplayName("ServicoEvento")
    class Eventos {

        @Test
        @DisplayName("não remove evento com observações")
        void comObservacoes() {
            ServicoEvento servico = new ServicoEvento(eventos, observacoes, investigacoes, mongo);
            when(eventos.existsById("ev1")).thenReturn(true);
            when(observacoes.existsByEventoId("ev1")).thenReturn(true);

            assertThatThrownBy(() -> servico.remover("ev1")).isInstanceOf(RecursoEmUsoException.class)
                    .hasMessageContaining("observações");
        }

        @Test
        @DisplayName("não remove evento com investigações")
        void comInvestigacoes() {
            ServicoEvento servico = new ServicoEvento(eventos, observacoes, investigacoes, mongo);
            when(eventos.existsById("ev1")).thenReturn(true);
            when(investigacoes.existsByEventoId("ev1")).thenReturn(true);

            assertThatThrownBy(() -> servico.remover("ev1")).isInstanceOf(RecursoEmUsoException.class)
                    .hasMessageContaining("investigações");
            verify(eventos, never()).deleteById(any());
        }
    }

    @Nested
    @DisplayName("ServicoObservacao")
    class Observacoes {

        @Test
        @DisplayName("observação visual sem evento não consulta nada")
        void visualSemEvento() {
            ServicoObservacao servico = new ServicoObservacao(observacoes, eventos, estacoes, mongo);
            ObservacaoVisual visual = new ObservacaoVisual(MOMENTO, -16.68, -49.25, "astro_go");
            when(observacoes.insert(visual)).thenReturn(visual);

            servico.criar(visual);
            verify(eventos, never()).existsById(any());
            verify(estacoes, never()).existsById(any());
        }

        @Test
        @DisplayName("evento inexistente responde 422 no campo eventoId")
        void eventoInexistente() {
            ServicoObservacao servico = new ServicoObservacao(observacoes, eventos, estacoes, mongo);
            ObservacaoVisual visual = new ObservacaoVisual(MOMENTO, -16.68, -49.25, "astro_go");
            visual.setEventoId("ev9");

            assertThatThrownBy(() -> servico.criar(visual)).isInstanceOf(ReferenciaInexistenteException.class)
                    .extracting("campo").isEqualTo("eventoId");
            verify(observacoes, never()).insert(any(ObservacaoVisual.class));
        }

        @Test
        @DisplayName("câmera de estação inexistente responde 422 no campo estacaoId")
        void estacaoInexistente() {
            ServicoObservacao servico = new ServicoObservacao(observacoes, eventos, estacoes, mongo);
            ObservacaoCamera camera = new ObservacaoCamera(MOMENTO, -16.68, -49.25, "e9", "https://exemplo.org/v.mp4");

            assertThatThrownBy(() -> servico.criar(camera)).isInstanceOf(ReferenciaInexistenteException.class)
                    .extracting("campo").isEqualTo("estacaoId");
        }
    }

    @Nested
    @DisplayName("ServicoInvestigacao")
    class Investigacoes {

        private ServicoInvestigacao servico() {
            return new ServicoInvestigacao(investigacoes, eventos, pesquisadores);
        }

        private Investigacao gravada() {
            Investigacao investigacao = new Investigacao("Bólido de 30/11", "ev1", MOMENTO);
            investigacao.setId("i1");
            investigacao.setVersao(3L);
            investigacao.setCriadoEm(MOMENTO);
            Participante lider = new Participante("p1", PapelNaInvestigacao.LIDER);
            lider.setId("part-1");
            Participante analista = new Participante("p2", PapelNaInvestigacao.ANALISTA);
            analista.setId("part-2");
            investigacao.setParticipantes(List.of(lider, analista));
            Laudo laudo = new Laudo("Bólido", ClassificacaoEvento.BOLIDO, 0.8, MOMENTO);
            laudo.setId("laudo-1");
            investigacao.setLaudo(laudo);
            return investigacao;
        }

        @Test
        @DisplayName("evento inexistente responde 422")
        void eventoInexistente() {
            Investigacao nova = new Investigacao("Bólido", "ev9", MOMENTO);
            nova.setParticipantes(List.of(new Participante("p1", PapelNaInvestigacao.LIDER)));

            assertThatThrownBy(() -> servico().criar(nova)).isInstanceOf(ReferenciaInexistenteException.class)
                    .extracting("campo").isEqualTo("eventoId");
        }

        @Test
        @DisplayName("pesquisador inexistente responde 422 apontando a posição na lista")
        void pesquisadorInexistente() {
            Investigacao nova = new Investigacao("Bólido", "ev1", MOMENTO);
            nova.setParticipantes(List.of(new Participante("p1", PapelNaInvestigacao.LIDER),
                    new Participante("p9", PapelNaInvestigacao.ANALISTA)));
            when(eventos.existsById("ev1")).thenReturn(true);
            when(pesquisadores.existsById("p1")).thenReturn(true);

            assertThatThrownBy(() -> servico().criar(nova)).isInstanceOf(ReferenciaInexistenteException.class)
                    .extracting("campo").isEqualTo("participantes[1].pesquisadorId");
        }

        @Test
        @DisplayName("PUT preserva o laudo e o id de quem já participava")
        void atualizarPreservaLaudoEIds() {
            when(investigacoes.findById("i1")).thenReturn(Optional.of(gravada()));
            when(eventos.existsById("ev1")).thenReturn(true);
            when(pesquisadores.existsById(any())).thenReturn(true);
            when(investigacoes.save(any(Investigacao.class))).thenAnswer(chamada -> chamada.getArgument(0));
            Investigacao corpo = new Investigacao("Bólido de 30/11 (revisto)", "ev1", MOMENTO);
            corpo.setParticipantes(new ArrayList<>(List.of(new Participante("p2", PapelNaInvestigacao.LIDER),
                    new Participante("p3", PapelNaInvestigacao.ANALISTA))));

            Investigacao salva = servico().atualizar("i1", corpo);

            assertThat(salva.getLaudo()).isNotNull().extracting(Laudo::getId).isEqualTo("laudo-1");
            assertThat(salva.getParticipantes()).extracting(Participante::getId).containsExactly("part-2", null);
            assertThat(salva.getVersao()).isEqualTo(3L);
        }

        @Test
        @DisplayName("gravar laudo mantém o id e a data do laudo anterior")
        void gravarLaudoSubstitui() {
            when(investigacoes.findById("i1")).thenReturn(Optional.of(gravada()));
            when(investigacoes.save(any(Investigacao.class))).thenAnswer(chamada -> chamada.getArgument(0));
            Laudo novo = new Laudo("Reentrada de detrito", ClassificacaoEvento.REENTRADA, 0.95, null);
            novo.setId("tentativa-de-trocar-o-id");

            Laudo salvo = servico().gravarLaudo("i1", novo);

            assertThat(salvo.getId()).isEqualTo("laudo-1");
            assertThat(salvo.getEmitidoEm()).isEqualTo(MOMENTO);
            assertThat(salvo.getClassificacaoFinal()).isEqualTo(ClassificacaoEvento.REENTRADA);
        }

        @Test
        @DisplayName("primeiro laudo recebe a data atual e o id fica para a gravação")
        void primeiroLaudo() {
            Investigacao semLaudo = gravada();
            semLaudo.setLaudo(null);
            when(investigacoes.findById("i1")).thenReturn(Optional.of(semLaudo));
            when(investigacoes.save(any(Investigacao.class))).thenAnswer(chamada -> chamada.getArgument(0));

            Laudo salvo = servico().gravarLaudo("i1", new Laudo("Bólido", ClassificacaoEvento.BOLIDO, 0.7, null));

            assertThat(salvo.getId()).isNull();
            assertThat(salvo.getEmitidoEm()).isNotNull();
        }

        @Test
        @DisplayName("remover laudo inexistente responde 404 sem gravar")
        void removerLaudoInexistente() {
            Investigacao semLaudo = gravada();
            semLaudo.setLaudo(null);
            when(investigacoes.findById("i1")).thenReturn(Optional.of(semLaudo));

            assertThatThrownBy(() -> servico().removerLaudo("i1")).isInstanceOf(RecursoNaoEncontradoException.class);
            verify(investigacoes, never()).save(any(Investigacao.class));
        }
    }
}
