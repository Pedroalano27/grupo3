package br.ufg.inf.spd.api.exemplo;

import br.ufg.inf.spd.api.web.ControladorCrud;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controlador do documento de exemplo: herda os cinco endpoints de {@link ControladorCrud}. */
@RestController
@RequestMapping("/api/exemplos")
public class ControladorExemplo extends ControladorCrud<DocumentoExemplo> {

    public ControladorExemplo(ServicoExemplo servico) {
        super(servico);
    }
}
