package br.ufg.inf.spd.comum.dados;

import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import br.ufg.inf.spd.comum.mensagem.InvalidMessageException;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;

import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;

/**
 * As cinco raízes de agregado que viram mensagem, com o nome usado no campo {@code entity} e o
 * payload de cada uma. Participação e Laudo não aparecem: viajam dentro da Investigação.
 */
public enum Raiz {

    /** Pesquisador. */
    PESQUISADOR("Pesquisador", PesquisadorDados.class),
    /** Estação. */
    ESTACAO("Estacao", EstacaoDados.class),
    /** Evento. */
    EVENTO("Evento", EventoDados.class),
    /** Observação (visual ou de câmera). */
    OBSERVACAO("Observacao", ObservacaoDados.class),
    /** Investigação, com a equipe e o laudo. */
    INVESTIGACAO("Investigacao", InvestigacaoDados.class);

    private final String entidade;
    private final Class<? extends DadosDeRaiz> classeDosDados;

    Raiz(String entidade, Class<? extends DadosDeRaiz> classeDosDados) {
        this.entidade = entidade;
        this.classeDosDados = classeDosDados;
    }

    /**
     * Nome da entidade no campo {@code entity}, igual ao nome da classe no desktop e na API.
     *
     * @return o nome, por exemplo {@code "Estacao"}
     */
    public String entidade() {
        return entidade;
    }

    /**
     * Classe do payload desta raiz.
     *
     * @return a classe
     */
    public Class<? extends DadosDeRaiz> classeDosDados() {
        return classeDosDados;
    }

    /**
     * Encontra a raiz pelo campo {@code entity} da mensagem.
     *
     * @param entity nome da entidade
     * @return a raiz
     * @throws InvalidMessageException se o nome não for de uma raiz
     */
    public static Raiz daEntidade(String entity) {
        return Arrays.stream(values())
                .filter(raiz -> raiz.entidade.equals(entity))
                .findFirst()
                .orElseThrow(() -> new InvalidMessageException("entidade desconhecida: " + entity));
    }

    /**
     * Encontra a raiz de um payload.
     *
     * @param dados payload
     * @return a raiz
     */
    public static Raiz dosDados(DadosDeRaiz dados) {
        Objects.requireNonNull(dados, "dados");
        return Arrays.stream(values())
                .filter(raiz -> raiz.classeDosDados.isInstance(dados))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("payload sem raiz: " + dados.getClass()));
    }

    /**
     * Lê o {@code data} da mensagem como o payload desta raiz.
     *
     * @param data JSON do payload
     * @return o payload
     * @throws InvalidMessageException se o JSON faltar ou não formar um payload válido
     */
    public DadosDeRaiz ler(String data) {
        return CrudOperationCodec.dataFromJson(exigirData(data), classeDosDados);
    }

    /**
     * Lê só a chave de versão do {@code data}, como num {@code DELETE}.
     *
     * @param data JSON de qualquer payload
     * @return a chave
     * @throws InvalidMessageException se o JSON faltar ou não tiver id, versão e data
     */
    public static ChaveDeVersao lerChave(String data) {
        return CrudOperationCodec.dataFromJson(exigirData(data), ChaveDeVersao.class);
    }

    /**
     * Monta a mensagem de uma gravação, com o instante atual. No {@code DELETE} o payload é o
     * último estado conhecido, de onde o integrador tira a chave de versão.
     *
     * @param tipo   operação
     * @param origem banco onde a gravação aconteceu
     * @param dados  estado da entidade
     * @return a mensagem pronta para publicar
     */
    public static CrudOperation operacao(OperationType tipo, Source origem, DadosDeRaiz dados) {
        Raiz raiz = dosDados(dados);
        return new CrudOperation(raiz.entidade, tipo, origem, dados.id(),
                CrudOperationCodec.dataToJson(dados), Instant.now());
    }

    private static String exigirData(String data) {
        if (data == null || data.isBlank()) {
            throw new InvalidMessageException("data ausente");
        }
        return data;
    }
}
