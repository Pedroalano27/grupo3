package br.ufg.inf.spd.api.exemplo;

import br.ufg.inf.spd.api.servico.ServicoCrud;
import org.springframework.stereotype.Service;

/** Serviço do documento de exemplo: herda todo o CRUD de {@link ServicoCrud}. */
@Service
public class ServicoExemplo extends ServicoCrud<DocumentoExemplo> {

    public ServicoExemplo(RepositorioExemplo repositorio) {
        super(repositorio, "Exemplo");
    }
}
