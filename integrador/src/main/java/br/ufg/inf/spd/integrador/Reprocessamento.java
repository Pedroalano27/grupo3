package br.ufg.inf.spd.integrador;

import java.time.Instant;
import java.util.List;

/**
 * Onde ficam as operações que falharam: agendadas para uma nova tentativa ou, no fim, na fila
 * de descarte ({@code crud-dlq}). As mensagens são guardadas como o JSON publicado.
 */
public interface Reprocessamento {

    /**
     * Agenda (ou reagenda) a mensagem.
     *
     * @param mensagem   JSON da operação
     * @param tentativas tentativas já feitas
     * @param quando     instante da próxima tentativa
     * @param erro       resumo do último erro
     */
    void agendar(String mensagem, int tentativas, Instant quando, String erro);

    /**
     * Mensagens cuja próxima tentativa já venceu, da mais antiga para a mais nova.
     *
     * @param agora  instante atual
     * @param limite quantidade máxima
     * @return os JSON das mensagens
     */
    List<String> vencidas(Instant agora, int limite);

    /**
     * Tentativas já feitas da mensagem.
     *
     * @param mensagem JSON da operação
     * @return a quantidade; zero se a mensagem não estiver agendada
     */
    int tentativas(String mensagem);

    /**
     * Tira a mensagem da fila depois de aplicada.
     *
     * @param mensagem JSON da operação
     */
    void concluir(String mensagem);

    /**
     * Desiste da mensagem: sai da fila e vai para a {@code crud-dlq}, com o erro.
     *
     * @param mensagem   JSON da operação
     * @param tentativas tentativas feitas
     * @param erro       resumo do último erro
     */
    void descartar(String mensagem, int tentativas, String erro);
}
