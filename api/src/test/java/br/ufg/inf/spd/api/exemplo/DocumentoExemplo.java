package br.ufg.inf.spd.api.exemplo;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Documento de exemplo, usado só nos testes. Serve de modelo para os documentos do domínio:
 * copie este arquivo e os outros três do pacote {@code exemplo}.
 */
@Document("exemplos")
public class DocumentoExemplo extends DocumentoBase {

    @NotBlank
    @Size(max = 100)
    private String nome;

    @PositiveOrZero
    private Integer quantidade;

    public DocumentoExemplo() {
    }

    public DocumentoExemplo(String nome, Integer quantidade) {
        this.nome = nome;
        this.quantidade = quantidade;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public Integer getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(Integer quantidade) {
        this.quantidade = quantidade;
    }
}
