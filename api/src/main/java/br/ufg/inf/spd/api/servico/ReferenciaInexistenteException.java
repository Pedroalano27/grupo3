package br.ufg.inf.spd.api.servico;

/**
 * Indica que um documento aponta para outro que não existe, por exemplo uma observação com
 * {@code eventoId} inválido. A API responde 422.
 *
 * <p>O MongoDB não tem chave estrangeira. Sem esta verificação, a API aceitaria a gravação, e
 * o integrador da etapa 2 não conseguiria aplicá-la no SQLite, que recusa a referência: os
 * dois bancos ficariam diferentes para sempre.</p>
 */
public class ReferenciaInexistenteException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String campo;
    private final String id;

    /**
     * Cria a exceção.
     *
     * @param campo nome do campo com a referência (por exemplo {@code "eventoId"})
     * @param id    valor que não foi encontrado
     */
    public ReferenciaInexistenteException(String campo, String id) {
        super("O campo " + campo + " aponta para um registro que não existe: " + id);
        this.campo = campo;
        this.id = id;
    }

    /** @return nome do campo com a referência */
    public String getCampo() {
        return campo;
    }

    /** @return valor que não foi encontrado */
    public String getId() {
        return id;
    }
}
