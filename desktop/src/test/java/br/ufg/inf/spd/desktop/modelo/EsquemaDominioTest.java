package br.ufg.inf.spd.desktop.modelo;

import br.ufg.inf.spd.comum.dominio.AreaDePesquisa;
import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.comum.dominio.TipoEstacao;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import br.ufg.inf.spd.desktop.persistencia.Repositorio;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Confere, num SQLite em memória, que as restrições do domínio estão no banco e não só no
 * código: {@code CHECK}, {@code UNIQUE}, chaves estrangeiras com {@code RESTRICT} e
 * {@code CASCADE}.
 *
 * <p>As mensagens conferidas são as do SQLite ({@code CHECK constraint failed},
 * {@code UNIQUE}, {@code FOREIGN KEY}), nunca o texto da expressão.</p>
 */
@DisplayName("EsquemaDominio (SQLite em memória)")
class EsquemaDominioTest {

    private static final Instant INICIO = Instant.parse("2026-11-30T23:41:12.500Z");
    private static final String CHECK = "CHECK constraint failed";
    private static final String URL = "https://videos.exemplo.org/bolido.mp4";

    private BancoDeDados banco;
    private Repositorio<Pesquisador> pesquisadores;
    private Repositorio<Estacao> estacoes;
    private Repositorio<Evento> eventos;
    private Repositorio<Observacao> observacoes;
    private Repositorio<Investigacao> investigacoes;
    private Repositorio<Participacao> participacoes;
    private Repositorio<Laudo> laudos;

    @BeforeEach
    void abrir() {
        banco = BancoDeDados.emMemoria();
        EsquemaDominio.inicializar(banco);
        pesquisadores = banco.repositorio(Pesquisador.class);
        estacoes = banco.repositorio(Estacao.class);
        eventos = banco.repositorio(Evento.class);
        observacoes = banco.repositorio(Observacao.class);
        investigacoes = banco.repositorio(Investigacao.class);
        participacoes = banco.repositorio(Participacao.class);
        laudos = banco.repositorio(Laudo.class);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    private List<String> nomes(String tipo) throws SQLException {
        return pesquisadores.dao().queryRaw(
                        "SELECT name FROM sqlite_master WHERE type = ? AND name NOT LIKE 'sqlite_%'", tipo)
                .getResults().stream().map(linha -> linha[0]).toList();
    }

    private static void assertRecusa(ThrowingCallable gravacao, String trecho) {
        assertThatThrownBy(gravacao).isInstanceOf(PersistenciaException.class).hasMessageContaining(trecho);
    }

    private Pesquisador pesquisador(String email) {
        return pesquisadores.inserir(new Pesquisador("Ana", email, "UFG", AreaDePesquisa.METEOROS));
    }

    private Estacao estacao() {
        return estacoes.inserir(new Estacao("GO-01", "Goiânia", -16.68, -49.25, TipoEstacao.CAMERA_ALL_SKY));
    }

    private Evento evento() {
        return eventos.inserir(new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, INICIO));
    }

    private Investigacao investigacao() {
        return investigacoes.inserir(new Investigacao("Bólido de 30/11", evento(), INICIO));
    }

    @Test
    @DisplayName("cria as 7 tabelas e todos os índices extras")
    void criaTabelasEIndices() throws SQLException {
        assertThat(nomes("table")).containsExactlyInAnyOrder("pesquisador", "estacao", "evento",
                "observacao", "investigacao", "participacao", "laudo");

        Pattern nomeDoIndice = Pattern.compile("EXISTS (\\w+) ON");
        List<String> esperados = EsquemaDominio.INDICES.stream().map(sql -> {
            Matcher m = nomeDoIndice.matcher(sql);
            assertThat(m.find()).as("nome do índice em %s", sql).isTrue();
            return m.group(1);
        }).toList();
        assertThat(nomes("index")).containsAll(esperados);
    }

    @Test
    @DisplayName("inicializar de novo não falha nem duplica nada")
    void idempotente() throws SQLException {
        int tabelas = nomes("table").size();
        int indices = nomes("index").size();

        EsquemaDominio.inicializar(banco);

        assertThat(nomes("table")).hasSize(tabelas);
        assertThat(nomes("index")).hasSize(indices);
    }

    @Test
    @DisplayName("sem o EsquemaDominio, gravar a tabela filha falha: a tabela mãe não existe")
    void soAFilhaFalha() {
        try (BancoDeDados soInvestigacao = BancoDeDados.emMemoria()) {
            Repositorio<Investigacao> repositorio = soInvestigacao.repositorio(Investigacao.class);
            Evento naoGravado = new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, INICIO);
            naoGravado.setId(UUID.randomUUID().toString());

            assertRecusa(() -> repositorio.inserir(new Investigacao("Órfã", naoGravado, INICIO)),
                    "no such table");
        }
    }

    @Test
    @DisplayName("NOT NULL escrito dentro do columnDefinition vale: investigação sem evento é recusada")
    void notNullNoColumnDefinition() {
        assertRecusa(() -> investigacoes.inserir(new Investigacao("Sem evento", null, INICIO)), "NOT NULL");
    }

    @Test
    @DisplayName("e-mail é único depois de normalizado")
    void emailUnico() {
        pesquisador("ana@ufg.br");

        assertRecusa(() -> pesquisador("  ANA@UFG.BR "), "UNIQUE");
    }

    @Test
    @DisplayName("latitude da estação fora de -90..90 é recusada")
    void latitudeDaEstacao() {
        assertRecusa(() -> estacoes.inserir(
                new Estacao("GO-02", "Polo", 91, -49.25, TipoEstacao.CAMERA_ALL_SKY)), CHECK);
    }

    @Test
    @DisplayName("evento: fim antes do início é recusado, comparando milissegundos")
    void periodoDoEvento() {
        Evento valido = new Evento("AT-2026-0001", ClassificacaoEvento.BOLIDO, INICIO);
        valido.setFim(Instant.parse("2026-11-30T23:41:13Z"));
        eventos.inserir(valido);

        Evento invertido = new Evento("AT-2026-0002", ClassificacaoEvento.BOLIDO, INICIO);
        invertido.setFim(Instant.parse("2026-11-30T23:41:12Z"));

        assertRecusa(() -> eventos.inserir(invertido), CHECK);
    }

    @Test
    @DisplayName("evento: posição estimada exige latitude e longitude juntas")
    void posicaoEstimadaDoEvento() {
        Evento soLatitude = new Evento("AT-2026-0003", ClassificacaoEvento.METEORO, INICIO);
        soLatitude.setLatitudeEstimada(-16.0);

        assertRecusa(() -> eventos.inserir(soLatitude), CHECK);
    }

    @Test
    @DisplayName("observação: os dois tipos válidos são gravados")
    void observacoesValidas() {
        Observacao visual = Observacao.visual(INICIO, -16.7, -49.3, "astro_ana");
        visual.setCor("verde");
        visual.setDuracaoSegundos(2.5);
        visual.setEvento(evento());
        Observacao camera = Observacao.camera(INICIO, -16.68, -49.25, estacao(), URL);
        camera.setQuadros(120);
        camera.setFps(30.0);

        observacoes.inserir(visual);
        observacoes.inserir(camera);

        assertThat(observacoes.contar()).isEqualTo(2);
        assertThat(observacoes.obter(camera.getId()).isCamera()).isTrue();
    }

    @Test
    @DisplayName("observação: campos do outro tipo, URL sem http(s) ou falta do vídeo são recusados")
    void observacoesInvalidas() {
        Estacao estacao = estacao();

        Observacao visualComVideo = Observacao.visual(INICIO, -16.7, -49.3, "astro_ana");
        visualComVideo.setUrlVideo(URL);
        assertRecusa(() -> observacoes.inserir(visualComVideo), CHECK);

        Observacao cameraComObservador = Observacao.camera(INICIO, -16.68, -49.25, estacao, URL);
        cameraComObservador.setObservador("astro_ana");
        assertRecusa(() -> observacoes.inserir(cameraComObservador), CHECK);

        Observacao cameraSemVideo = Observacao.camera(INICIO, -16.68, -49.25, estacao, URL);
        cameraSemVideo.setUrlVideo(null);
        assertRecusa(() -> observacoes.inserir(cameraSemVideo), CHECK);

        Observacao cameraFtp = Observacao.camera(INICIO, -16.68, -49.25, estacao, "ftp://videos/b.mp4");
        assertRecusa(() -> observacoes.inserir(cameraFtp), CHECK);

        assertThat(observacoes.contar()).isZero();
    }

    @Test
    @DisplayName("participação: o mesmo pesquisador duas vezes é recusado")
    void participacaoRepetida() {
        Investigacao investigacao = investigacao();
        Pesquisador ana = pesquisador("ana@ufg.br");
        participacoes.inserir(new Participacao(investigacao, ana, PapelNaInvestigacao.LIDER));

        assertRecusa(() -> participacoes.inserir(
                new Participacao(investigacao, ana, PapelNaInvestigacao.ANALISTA)), "UNIQUE");
    }

    @Test
    @DisplayName("participação: um segundo LÍDER é recusado; vários analistas são aceitos")
    void umSoLider() {
        Investigacao investigacao = investigacao();
        participacoes.inserir(new Participacao(investigacao, pesquisador("a@ufg.br"), PapelNaInvestigacao.LIDER));
        participacoes.inserir(new Participacao(investigacao, pesquisador("b@ufg.br"), PapelNaInvestigacao.ANALISTA));
        participacoes.inserir(new Participacao(investigacao, pesquisador("c@ufg.br"), PapelNaInvestigacao.ANALISTA));
        Pesquisador outro = pesquisador("d@ufg.br");

        assertRecusa(() -> participacoes.inserir(
                new Participacao(investigacao, outro, PapelNaInvestigacao.LIDER)), "UNIQUE");
        assertThat(participacoes.contar()).isEqualTo(3);
    }

    @Test
    @DisplayName("laudo: confiança fora de 0..1 e segundo laudo da mesma investigação são recusados")
    void laudo() {
        Investigacao investigacao = investigacao();
        assertRecusa(() -> laudos.inserir(
                new Laudo(investigacao, "Exagerado.", ClassificacaoEvento.BOLIDO, 1.5, INICIO)), CHECK);

        laudos.inserir(new Laudo(investigacao, "Bólido esporádico.", ClassificacaoEvento.BOLIDO, 0.8, INICIO));

        assertRecusa(() -> laudos.inserir(
                new Laudo(investigacao, "Outro laudo.", ClassificacaoEvento.METEORO, 0.5, INICIO)), "UNIQUE");
    }

    @Test
    @DisplayName("RESTRICT entre agregados: estação, evento e pesquisador em uso não são apagados")
    void restrictEntreAgregados() {
        Estacao estacao = estacao();
        observacoes.inserir(Observacao.camera(INICIO, -16.68, -49.25, estacao, URL));
        Evento comRelato = eventos.inserir(new Evento("AT-2026-0009", ClassificacaoEvento.METEORO, INICIO));
        Observacao relato = Observacao.visual(INICIO, -16.7, -49.3, "astro_ana");
        relato.setEvento(comRelato);
        observacoes.inserir(relato);
        Investigacao investigacao = investigacao();
        Pesquisador ana = pesquisador("ana@ufg.br");
        participacoes.inserir(new Participacao(investigacao, ana, PapelNaInvestigacao.LIDER));

        assertRecusa(() -> estacoes.remover(estacao.getId()), "FOREIGN KEY");
        assertRecusa(() -> eventos.remover(comRelato.getId()), "FOREIGN KEY");
        assertRecusa(() -> eventos.remover(investigacao.getEvento().getId()), "FOREIGN KEY");
        assertRecusa(() -> pesquisadores.remover(ana.getId()), "FOREIGN KEY");
        assertThat(estacoes.existe(estacao.getId())).isTrue();
        assertThat(pesquisadores.existe(ana.getId())).isTrue();
    }

    @Test
    @DisplayName("CASCADE dentro do agregado: apagar a investigação leva o laudo e as participações")
    void cascadeNoAgregado() {
        Investigacao investigacao = investigacao();
        Pesquisador ana = pesquisador("ana@ufg.br");
        participacoes.inserir(new Participacao(investigacao, ana, PapelNaInvestigacao.LIDER));
        laudos.inserir(new Laudo(investigacao, "Bólido esporádico.", ClassificacaoEvento.BOLIDO, 0.8, INICIO));

        assertThat(investigacoes.remover(investigacao.getId())).isTrue();

        assertThat(participacoes.contar()).isZero();
        assertThat(laudos.contar()).isZero();
        assertThat(pesquisadores.existe(ana.getId())).isTrue();
    }
}
