package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.redis.RedisConfig;

import java.util.concurrent.CountDownLatch;

/**
 * Executa o integrador até o processo receber Ctrl+C.
 *
 * <p>O endereço do Redis vem de {@code -Dredis.url}, da variável {@code REDIS_URL} ou do padrão
 * {@code redis://localhost:6379} (ver {@link RedisConfig}).</p>
 */
public final class Main {

    private Main() {
    }

    /**
     * Inicia o integrador.
     *
     * @param args não usados
     * @throws InterruptedException se a thread principal for interrompida
     */
    public static void main(String[] args) throws InterruptedException {
        RedisListenerServer servidor = new RedisListenerServer(new ProcessadorDeLog());
        CountDownLatch encerrar = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            servidor.close();
            encerrar.countDown();
        }, "encerramento-integrador"));

        servidor.start();
        encerrar.await();
    }
}
