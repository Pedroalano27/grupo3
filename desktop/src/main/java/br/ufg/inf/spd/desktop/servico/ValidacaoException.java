package br.ufg.inf.spd.desktop.servico;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Um ou mais campos do formulário são inválidos. Nada foi gravado.
 */
public class ValidacaoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Map<String, String> erros;

    /**
     * Cria a exceção.
     *
     * @param erros mensagem por campo
     */
    public ValidacaoException(Map<String, String> erros) {
        super(erros.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue())
                .collect(Collectors.joining("; ")));
        this.erros = Collections.unmodifiableMap(new LinkedHashMap<>(erros));
    }

    /** @return mensagem por campo */
    public Map<String, String> getErros() {
        return erros;
    }
}
