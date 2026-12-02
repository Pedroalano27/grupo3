package br.ufg.inf.spd.api.exemplo;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/** Repositório Spring Data do documento de exemplo. Os métodos derivados viram consultas. */
public interface RepositorioExemplo extends MongoRepository<DocumentoExemplo, String> {

    /**
     * Exemplo de consulta derivada do nome do método.
     *
     * @param minimo quantidade mínima
     * @return documentos com quantidade maior ou igual a {@code minimo}
     */
    List<DocumentoExemplo> findByQuantidadeGreaterThanEqual(int minimo);
}
