package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import br.ufg.inf.spd.comum.mensagem.InvalidMessageException;
import br.ufg.inf.spd.integrador.ClassificadorDeFalhas.TipoDeFalha;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Laço do integrador: aplica as operações recebidas e reprocessa as que falharam, tudo numa
 * única thread.
 *
 * <p>Uma thread só garante que duas operações nunca são aplicadas ao mesmo tempo (sem disputa
 * pelo SQLite nem ordem trocada entre mensagens que chegaram em sequência) e tira o trabalho da
 * thread do Lettuce que entrega as mensagens do Pub/Sub.</p>
 *
 * <p>Quando uma operação falha, a {@link ClassificadorDeFalhas classificação} decide:</p>
 * <ul>
 *   <li>{@code DEFINITIVA}: vai direto para a {@code crud-dlq};</li>
 *   <li>{@code TEMPORARIA}: nova tentativa com espera crescente (1 s, 2 s, 4 s ... até 60 s),
 *       no máximo {@value #MAX_TENTATIVAS} tentativas, e depois a {@code crud-dlq};</li>
 *   <li>{@code INDISPONIVEL}: novas tentativas sem limite, com a mesma espera.</li>
 * </ul>
 * <p>A mensagem só sai da fila de reprocessamento depois de aplicada ou descartada. Se uma
 * versão mais nova da mesma entidade chegar antes, a antiga é descartada pela chave de versão
 * quando for reprocessada.</p>
 */
public class Integrador implements ProcessadorDeOperacao, AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(Integrador.class);

    /** Tentativas de uma falha temporária antes da {@code crud-dlq}. */
    public static final int MAX_TENTATIVAS = 8;

    /** Maior espera entre duas tentativas. */
    public static final Duration ESPERA_MAXIMA = Duration.ofSeconds(60);

    /** Intervalo da varredura da fila de reprocessamento. */
    public static final Duration INTERVALO_VARREDURA = Duration.ofSeconds(1);

    private static final int LOTE = 100;

    private final ProcessadorDeOperacao aplicador;
    private final Reprocessamento reprocessamento;
    private final Clock relogio;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(tarefa -> {
        Thread thread = new Thread(tarefa, "integrador");
        thread.setDaemon(false);
        return thread;
    });

    /** Se a última varredura achou a fila fora do ar; só a thread do integrador lê e escreve. */
    private boolean filaForaDoAr;

    private final AtomicLong aplicadas = new AtomicLong();
    private final AtomicLong reagendadas = new AtomicLong();
    private final AtomicLong descartadas = new AtomicLong();

    /**
     * Cria o integrador.
     *
     * @param aplicador       aplica uma operação; lança exceção se falhar
     * @param reprocessamento fila de reprocessamento e de descarte
     * @param relogio         relógio usado para agendar as novas tentativas
     */
    public Integrador(ProcessadorDeOperacao aplicador, Reprocessamento reprocessamento, Clock relogio) {
        this.aplicador = Objects.requireNonNull(aplicador, "aplicador");
        this.reprocessamento = Objects.requireNonNull(reprocessamento, "reprocessamento");
        this.relogio = Objects.requireNonNull(relogio, "relogio");
    }

    /** Começa a varrer a fila de reprocessamento a cada {@link #INTERVALO_VARREDURA}. */
    public void iniciar() {
        long intervalo = INTERVALO_VARREDURA.toMillis();
        executor.scheduleWithFixedDelay(this::reprocessarVencidas, intervalo, intervalo, TimeUnit.MILLISECONDS);
    }

    /**
     * Roda uma tarefa na thread do integrador, entre uma operação e outra: a primeira vez logo
     * que a thread estiver livre e depois a cada {@code intervalo}. Com intervalo zero, roda uma
     * vez só. Uma exceção da tarefa vai para o log e não cancela as próximas execuções.
     *
     * @param nome      nome da tarefa, para o log
     * @param tarefa    tarefa a executar
     * @param intervalo espera entre o fim de uma execução e o início da seguinte
     * @throws IllegalArgumentException se o intervalo for negativo
     */
    public void agendar(String nome, Runnable tarefa, Duration intervalo) {
        Objects.requireNonNull(tarefa, "tarefa");
        if (intervalo.isNegative()) {
            throw new IllegalArgumentException("intervalo negativo: " + intervalo);
        }
        Runnable protegida = () -> {
            try {
                tarefa.run();
            } catch (RuntimeException e) {
                // uma exceção aqui cancelaria as execuções seguintes do scheduleWithFixedDelay
                LOG.error("{} falhou: {}", nome, resumo(e), e);
            }
        };
        if (intervalo.isZero()) {
            executor.execute(protegida);
        } else {
            executor.scheduleWithFixedDelay(protegida, 0, intervalo.toMillis(), TimeUnit.MILLISECONDS);
        }
    }

    /**
     * Recebe uma operação do Pub/Sub e a enfileira na thread do integrador.
     *
     * @param operacao operação recebida
     */
    @Override
    public void processar(CrudOperation operacao) {
        String mensagem = CrudOperationCodec.toJson(operacao);
        executor.execute(() -> tentar(mensagem, operacao, 0, false));
    }

    /**
     * Uma varredura da fila: tenta de novo as mensagens vencidas. Roda na thread do integrador;
     * os testes a chamam direto.
     */
    void reprocessarVencidas() {
        List<String> vencidas;
        try {
            vencidas = reprocessamento.vencidas(relogio.instant(), LOTE);
        } catch (RuntimeException e) {
            // a varredura roda a cada segundo: um aviso por queda, não um por varredura
            if (!filaForaDoAr) {
                LOG.warn("Fila de reprocessamento indisponível: {}. Novo aviso só quando ela voltar", e.getMessage());
                filaForaDoAr = true;
            }
            return;
        }
        if (filaForaDoAr) {
            LOG.info("Fila de reprocessamento disponível de novo");
            filaForaDoAr = false;
        }
        for (String mensagem : vencidas) {
            int anteriores = reprocessamento.tentativas(mensagem);
            CrudOperation operacao;
            try {
                operacao = CrudOperationCodec.fromJson(mensagem);
            } catch (InvalidMessageException e) {
                desistir(mensagem, anteriores, e);
                continue;
            }
            tentar(mensagem, operacao, anteriores, true);
        }
    }

    /**
     * Aplica a operação e, se falhar, reagenda ou descarta. Roda na thread do integrador; os
     * testes a chamam direto.
     *
     * @param mensagem   JSON da operação, que identifica a mensagem na fila
     * @param operacao   a operação
     * @param anteriores tentativas já feitas
     * @param daFila     se veio da fila de reprocessamento
     */
    void tentar(String mensagem, CrudOperation operacao, int anteriores, boolean daFila) {
        try {
            aplicador.processar(operacao);
            aplicadas.incrementAndGet();
            if (daFila) {
                reprocessamento.concluir(mensagem);
                LOG.info("{} aplicada na tentativa {}", operacao.resumo(), anteriores + 1);
            }
        } catch (RuntimeException e) {
            falhou(mensagem, operacao, anteriores + 1, e);
        }
    }

    private void falhou(String mensagem, CrudOperation operacao, int tentativas, RuntimeException erro) {
        TipoDeFalha tipo = ClassificadorDeFalhas.classificar(erro);
        if (tipo == TipoDeFalha.DEFINITIVA || (tipo == TipoDeFalha.TEMPORARIA && tentativas >= MAX_TENTATIVAS)) {
            desistir(mensagem, tentativas, erro);
            return;
        }
        Duration espera = espera(tentativas);
        try {
            reprocessamento.agendar(mensagem, tentativas, relogio.instant().plus(espera), resumo(erro));
            reagendadas.incrementAndGet();
            LOG.warn("{} falhou ({}, tentativa {}): {}. Nova tentativa em {} s",
                    operacao.resumo(), tipo, tentativas, resumo(erro), espera.toSeconds());
        } catch (RuntimeException falhaNaFila) {
            LOG.error("{} perdida: falhou ({}) e a fila de reprocessamento não respondeu ({})",
                    operacao.resumo(), resumo(erro), falhaNaFila.getMessage());
        }
    }

    private void desistir(String mensagem, int tentativas, Throwable erro) {
        try {
            reprocessamento.descartar(mensagem, tentativas, resumo(erro));
            descartadas.incrementAndGet();
            LOG.error("Mensagem enviada para a crud-dlq depois de {} tentativa(s): {} | {}",
                    tentativas, resumo(erro), mensagem);
        } catch (RuntimeException falhaNaFila) {
            LOG.error("Mensagem perdida: {} | erro: {} | a crud-dlq não respondeu: {}",
                    mensagem, resumo(erro), falhaNaFila.getMessage());
        }
    }

    /**
     * Espera antes da tentativa seguinte: 1 s, 2 s, 4 s ... até {@link #ESPERA_MAXIMA}.
     *
     * @param tentativas tentativas já feitas (1 ou mais)
     * @return a espera
     */
    static Duration espera(int tentativas) {
        int expoente = Math.min(Math.max(tentativas - 1, 0), 6);
        Duration espera = Duration.ofSeconds(1L << expoente);
        return espera.compareTo(ESPERA_MAXIMA) > 0 ? ESPERA_MAXIMA : espera;
    }

    private static String resumo(Throwable erro) {
        Throwable raiz = erro;
        while (raiz.getCause() != null && raiz.getCause() != raiz) {
            raiz = raiz.getCause();
        }
        String mensagem = raiz.getMessage() == null ? raiz.getClass().getSimpleName() : raiz.getMessage();
        return raiz == erro ? mensagem : erro.getClass().getSimpleName() + ": " + mensagem;
    }

    /**
     * Operações aplicadas desde a partida (inclusive as que vieram da fila).
     *
     * @return a contagem
     */
    public long getAplicadas() {
        return aplicadas.get();
    }

    /**
     * Vezes em que uma operação foi agendada para nova tentativa.
     *
     * @return a contagem
     */
    public long getReagendadas() {
        return reagendadas.get();
    }

    /**
     * Mensagens enviadas para a {@code crud-dlq}.
     *
     * @return a contagem
     */
    public long getDescartadas() {
        return descartadas.get();
    }

    /** Para a varredura e espera a operação em andamento terminar (até 10 s). */
    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        LOG.info("Integrador parado ({} aplicadas, {} reagendadas, {} na crud-dlq)",
                aplicadas.get(), reagendadas.get(), descartadas.get());
    }
}
