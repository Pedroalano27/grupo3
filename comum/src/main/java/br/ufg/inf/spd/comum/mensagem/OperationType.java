package br.ufg.inf.spd.comum.mensagem;

/**
 * Tipo da operação de escrita propagada entre os bancos pelo integrador.
 *
 * <p>Leituras não aparecem aqui porque não alteram estado e, portanto, não precisam ser
 * sincronizadas. O nome e os valores seguem o tutorial do integrador.</p>
 */
public enum OperationType {

    /** Uma entidade nova foi gravada na origem. */
    CREATE,

    /** Uma entidade existente foi alterada na origem. */
    UPDATE,

    /** Uma entidade foi removida na origem. */
    DELETE
}
