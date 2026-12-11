package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.comum.dominio.StatusInvestigacao;
import br.ufg.inf.spd.comum.dominio.TipoObservacao;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import br.ufg.inf.spd.comum.mensagem.InvalidMessageException;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Payloads das raízes (campo data)")
class DadosTest {

    private static final Instant CRIADO = Instant.parse("2026-12-01T10:00:00.123456Z");
    private static final Instant ALTERADO = Instant.parse("2026-12-02T11:30:00.987654321Z");

    private static InvestigacaoDados investigacao() {
        return new InvestigacaoDados("inv-1", 3, CRIADO, ALTERADO, "Bólido de 30/11", "evt-1",
                StatusInvestigacao.EM_ANDAMENTO, CRIADO,
                List.of(new ParticipanteDados("p-1", "ana", PapelNaInvestigacao.LIDER),
                        new ParticipanteDados("p-2", "rui", PapelNaInvestigacao.ANALISTA)),
                new LaudoDados("l-1", "Bólido confirmado", ClassificacaoEvento.BOLIDO, 0.9, ALTERADO));
    }

    @Test
    @DisplayName("os instantes são truncados em milissegundos, inclusive os de domínio e os do laudo")
    void truncaEmMilissegundos() {
        InvestigacaoDados dados = investigacao();

        assertThat(dados.criadoEm()).isEqualTo(Instant.parse("2026-12-01T10:00:00.123Z"));
        assertThat(dados.atualizadoEm()).isEqualTo(Instant.parse("2026-12-02T11:30:00.987Z"));
        assertThat(dados.abertaEm()).isEqualTo(Instant.parse("2026-12-01T10:00:00.123Z"));
        assertThat(dados.laudo().emitidoEm()).isEqualTo(Instant.parse("2026-12-02T11:30:00.987Z"));
    }

    @Test
    @DisplayName("ida e volta pelo JSON preserva o agregado, com a equipe e o laudo")
    void idaEVoltaDoAgregado() {
        InvestigacaoDados dados = investigacao();

        DadosDeRaiz lido = Raiz.INVESTIGACAO.ler(CrudOperationCodec.dataToJson(dados));

        assertThat(lido).isEqualTo(dados);
    }

    @Test
    @DisplayName("observação: os campos do outro tipo viajam nulos e voltam nulos")
    void observacaoDeUmTipo() {
        ObservacaoDados visual = new ObservacaoDados("obs-1", 0, CRIADO, CRIADO, TipoObservacao.VISUAL, CRIADO,
                -16.7, -49.3, null, null, "astro_go", 2.5, "verde", 1.2, null, null, null, null);

        String json = CrudOperationCodec.dataToJson(visual);

        assertThat(json).doesNotContain("estacaoId").contains("\"tipo\":\"VISUAL\"");
        assertThat(Raiz.OBSERVACAO.ler(json)).isEqualTo(visual);
    }

    @Test
    @DisplayName("a mensagem leva o nome da entidade, o id e o payload; a chave sai de qualquer payload")
    void montarMensagem() {
        PesquisadorDados ana = new PesquisadorDados("ana", 2, CRIADO, ALTERADO, "Ana", "ana@ufg.br", "UFG",
                AreaDePesquisa.METEOROS);

        CrudOperation op = Raiz.operacao(OperationType.DELETE, Source.BD1, ana);

        assertThat(op.entity()).isEqualTo("Pesquisador");
        assertThat(op.entityId()).isEqualTo("ana");
        assertThat(Raiz.daEntidade(op.entity())).isEqualTo(Raiz.PESQUISADOR);
        assertThat(Raiz.lerChave(op.data())).isEqualTo(ana.chave())
                .isEqualTo(new ChaveDeVersao("ana", 2, Instant.parse("2026-12-02T11:30:00.987Z")));
    }

    @Test
    @DisplayName("chave: a versão decide; no empate, o atualizadoEm; chave igual não é maior")
    void compararChaves() {
        ChaveDeVersao base = new ChaveDeVersao("x", 2, ALTERADO);

        assertThat(new ChaveDeVersao("x", 3, CRIADO).maiorQue(base)).isTrue();
        assertThat(new ChaveDeVersao("x", 1, ALTERADO.plusSeconds(60)).maiorQue(base)).isFalse();
        assertThat(new ChaveDeVersao("x", 2, ALTERADO.plusMillis(1)).maiorQue(base)).isTrue();
        assertThat(new ChaveDeVersao("x", 2, ALTERADO).maiorQue(base)).isFalse();
    }

    @Test
    @DisplayName("entidade desconhecida, data ausente e payload sem id viram mensagem inválida")
    void mensagensInvalidas() {
        assertThatThrownBy(() -> Raiz.daEntidade("Participacao")).isInstanceOf(InvalidMessageException.class);
        assertThatThrownBy(() -> Raiz.lerChave(null)).isInstanceOf(InvalidMessageException.class);
        assertThatThrownBy(() -> Raiz.PESQUISADOR.ler("{\"versao\":1,\"criadoEm\":\"2026-12-01T10:00:00Z\"}"))
                .isInstanceOf(InvalidMessageException.class);
        assertThatThrownBy(() -> Raiz.PESQUISADOR.ler("[1,2]")).isInstanceOf(InvalidMessageException.class);
    }
}
