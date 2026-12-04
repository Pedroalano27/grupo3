package br.ufg.inf.spd.integrador;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fila de reprocessamento num mapa, com a mesma semântica da versão no Redis. */
class ReprocessamentoEmMemoria implements Reprocessamento {

    record Agendada(int tentativas, Instant quando, String erro) {
    }

    final Map<String, Agendada> fila = new LinkedHashMap<>();
    final List<String> dlq = new ArrayList<>();

    @Override
    public void agendar(String mensagem, int tentativas, Instant quando, String erro) {
        fila.put(mensagem, new Agendada(tentativas, quando, erro));
    }

    @Override
    public List<String> vencidas(Instant agora, int limite) {
        return fila.entrySet().stream()
                .filter(e -> !e.getValue().quando().isAfter(agora))
                .sorted(Comparator.comparing(e -> e.getValue().quando()))
                .limit(limite)
                .map(Map.Entry::getKey)
                .toList();
    }

    @Override
    public int tentativas(String mensagem) {
        Agendada agendada = fila.get(mensagem);
        return agendada == null ? 0 : agendada.tentativas();
    }

    @Override
    public void concluir(String mensagem) {
        fila.remove(mensagem);
    }

    @Override
    public void descartar(String mensagem, int tentativas, String erro) {
        dlq.add(mensagem + " | " + tentativas + " | " + erro);
        fila.remove(mensagem);
    }
}
