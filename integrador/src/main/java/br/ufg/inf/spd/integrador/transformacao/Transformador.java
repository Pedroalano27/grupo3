package br.ufg.inf.spd.integrador.transformacao;

import br.ufg.inf.spd.api.persistencia.DocumentoBase;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;

/**
 * Converte o payload de uma raiz para os dois bancos.
 *
 * @param <D> payload da raiz
 */
public interface Transformador<D extends DadosDeRaiz> {

    /**
     * Raiz atendida.
     *
     * @return a raiz
     */
    Raiz raiz();

    /**
     * Entidades do desktop: a raiz e, na Investigação, as partes. A versão e as datas não são
     * copiadas para as entidades; quem grava usa as do payload.
     *
     * @param dados payload
     * @return a raiz e as partes
     */
    EntidadesDesktop paraDesktop(D dados);

    /**
     * Documento da API, com id, versão e datas da origem.
     *
     * @param dados payload
     * @return o documento
     */
    DocumentoBase paraApi(D dados);

    /**
     * Copia id, versão e datas do payload para o documento.
     *
     * @param dados     payload
     * @param documento documento a completar
     * @param <T>       tipo do documento
     * @return o mesmo documento
     */
    static <T extends DocumentoBase> T comChave(DadosDeRaiz dados, T documento) {
        documento.setId(dados.id());
        documento.setVersao(dados.versao());
        documento.setCriadoEm(dados.criadoEm());
        documento.setAtualizadoEm(dados.atualizadoEm());
        return documento;
    }
}
