package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.desktop.modelo.Estacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Laudo;
import br.ufg.inf.spd.desktop.modelo.Observacao;
import br.ufg.inf.spd.desktop.modelo.Participacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.EntidadeBase;
import br.ufg.inf.spd.integrador.transformacao.EntidadesDesktop;
import br.ufg.inf.spd.integrador.transformacao.Transformadores;
import com.j256.ormlite.stmt.DeleteBuilder;

import java.sql.SQLException;
import java.util.Objects;

/**
 * SQLite do desktop (BD1) como destino.
 *
 * <p>Cada operação roda numa transação. Na Investigação, a raiz é gravada primeiro, pela chave
 * de versão; só se ela foi aplicada as partes são trocadas: as participações e o laudo antigos
 * são apagados e os da mensagem inseridos, com os ids da origem. Apagar antes de inserir evita
 * esbarrar no índice parcial de LÍDER numa troca de líder. Se a raiz não foi aplicada (o
 * destino é mais novo), as partes ficam como estão.</p>
 */
public class DestinoSqlite implements Destino {

    private final BancoDeDados banco;
    private final GravadorSqlite gravador;
    private final Transformadores transformadores;

    /**
     * Cria o destino.
     *
     * @param banco           banco do desktop, com o esquema criado
     * @param transformadores transformadores das raízes
     */
    public DestinoSqlite(BancoDeDados banco, Transformadores transformadores) {
        this.banco = Objects.requireNonNull(banco, "banco");
        this.transformadores = Objects.requireNonNull(transformadores, "transformadores");
        this.gravador = new GravadorSqlite(banco);
    }

    @Override
    public Source banco() {
        return Source.BD1;
    }

    @Override
    public boolean gravar(DadosDeRaiz dados) {
        EntidadesDesktop entidades = transformadores.paraDesktop(dados);
        return banco.emTransacao(() -> {
            boolean aplicou = gravador.gravarSeMaisNovo(entidades.raiz(), dados.versao(), dados.criadoEm(),
                    dados.atualizadoEm());
            if (aplicou && entidades.raiz() instanceof Investigacao) {
                apagarPartes(dados.id());
                for (EntidadeBase parte : entidades.partes()) {
                    // as partes não têm versão própria na mensagem: levam a da raiz
                    gravador.gravarSeMaisNovo(parte, dados.versao(), dados.criadoEm(), dados.atualizadoEm());
                }
            }
            return aplicou;
        });
    }

    @Override
    public boolean remover(Raiz raiz, ChaveDeVersao chave) {
        Class<? extends EntidadeBase> classe = classe(raiz);
        // na Investigação, o ON DELETE CASCADE leva as participações e o laudo
        return banco.emTransacao(() ->
                gravador.removerSeMaisAntigo(classe, chave.id(), chave.versao(), chave.atualizadoEm()));
    }

    private void apagarPartes(String investigacaoId) throws SQLException {
        DeleteBuilder<Participacao, String> participacoes = banco.repositorio(Participacao.class).dao().deleteBuilder();
        participacoes.where().eq(Participacao.COLUNA_INVESTIGACAO, investigacaoId);
        participacoes.delete();
        DeleteBuilder<Laudo, String> laudos = banco.repositorio(Laudo.class).dao().deleteBuilder();
        laudos.where().eq(Laudo.COLUNA_INVESTIGACAO, investigacaoId);
        laudos.delete();
    }

    /**
     * Classe ORMLite de cada raiz.
     *
     * @param raiz raiz
     * @return a entidade do desktop
     */
    public static Class<? extends EntidadeBase> classe(Raiz raiz) {
        return switch (raiz) {
            case PESQUISADOR -> Pesquisador.class;
            case ESTACAO -> Estacao.class;
            case EVENTO -> Evento.class;
            case OBSERVACAO -> Observacao.class;
            case INVESTIGACAO -> Investigacao.class;
        };
    }
}
