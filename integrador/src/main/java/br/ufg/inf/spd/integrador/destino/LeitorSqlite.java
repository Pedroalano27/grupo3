package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.desktop.integracao.DadosDoDesktop;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Lê o SQLite do desktop (BD1) pelo mapeamento ORMLite das entidades. O payload sai de
 * {@link DadosDoDesktop}, o mesmo conversor do publicador do desktop; a Investigação é lida
 * numa transação, para a raiz, a equipe e o laudo virem do mesmo estado.
 */
public class LeitorSqlite implements LeitorDeBanco {

    private final BancoDeDados banco;

    /**
     * Cria o leitor.
     *
     * @param banco banco do desktop, com o esquema criado
     */
    public LeitorSqlite(BancoDeDados banco) {
        this.banco = Objects.requireNonNull(banco, "banco");
    }

    @Override
    public Source banco() {
        return Source.BD1;
    }

    @Override
    public Map<String, ChaveDeVersao> chaves(Raiz raiz) {
        Class<? extends EntidadeBase> classe = DestinoSqlite.classe(raiz);
        try {
            Map<String, ChaveDeVersao> chaves = new HashMap<>();
            for (EntidadeBase linha : banco.repositorio(classe).dao().queryBuilder()
                    .selectColumns(EntidadeBase.COLUNA_ID, EntidadeBase.COLUNA_VERSAO, EntidadeBase.COLUNA_ATUALIZADO_EM)
                    .query()) {
                chaves.put(linha.getId(), new ChaveDeVersao(linha.getId(), linha.getVersao(), linha.getAtualizadoEm()));
            }
            return chaves;
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao ler as chaves de " + raiz.entidade() + " no SQLite", e);
        }
    }

    @Override
    public Optional<DadosDeRaiz> ler(Raiz raiz, String id) {
        return switch (raiz) {
            case PESQUISADOR -> banco.repositorio(Pesquisador.class).buscarPorId(id).map(DadosDoDesktop::de);
            case ESTACAO -> banco.repositorio(Estacao.class).buscarPorId(id).map(DadosDoDesktop::de);
            case EVENTO -> banco.repositorio(Evento.class).buscarPorId(id).map(DadosDoDesktop::de);
            case OBSERVACAO -> banco.repositorio(Observacao.class).buscarPorId(id).map(DadosDoDesktop::de);
            case INVESTIGACAO -> banco.emTransacao(() -> banco.repositorio(Investigacao.class).buscarPorId(id)
                    .map(investigacao -> DadosDoDesktop.de(banco, investigacao)));
        };
    }
}
