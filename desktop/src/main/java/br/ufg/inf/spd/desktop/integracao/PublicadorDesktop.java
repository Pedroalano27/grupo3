package br.ufg.inf.spd.desktop.integracao;

import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.OperationType;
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
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import br.ufg.inf.spd.desktop.persistencia.Repositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Publica no Redis (origem {@link Source#BD1}) cada gravação das cinco raízes do desktop:
 * Pesquisador, Estação, Evento, Observação e Investigação.
 *
 * <p>Regras:</p>
 * <ul>
 *   <li>a mensagem só sai depois do commit ({@link BancoDeDados#aposConfirmar}); se a transação
 *       for desfeita, nada é publicado;</li>
 *   <li>no CREATE e no UPDATE a raiz é relida do banco depois do commit, e a Investigação vai
 *       com a equipe e o laudo. Uma transação que mexe várias vezes no mesmo registro gera uma
 *       mensagem só, com o estado final;</li>
 *   <li>a Participação e o Laudo não publicam sozinhos: toda mudança neles passa por
 *       {@code atualizar(investigacao)}, que publica o agregado inteiro;</li>
 *   <li>no DELETE o payload é montado na hora, com o último estado da raiz. O integrador só
 *       usa dele o id, a versão e a data de alteração. Na Investigação, a equipe e o laudo já
 *       saíram pelo {@code ON DELETE CASCADE}, então o payload vai só com a raiz.</li>
 * </ul>
 *
 * <p>Quem envia é o {@code Consumer} recebido, normalmente
 * {@link br.ufg.inf.spd.comum.redis.PublicacaoEmSegundoPlano#publicar}, que não trava a tela.</p>
 */
public final class PublicadorDesktop {

    private static final Logger LOG = LoggerFactory.getLogger(PublicadorDesktop.class);

    private final BancoDeDados banco;
    private final Consumer<CrudOperation> envio;

    /**
     * Cria o publicador; os ouvintes só entram em {@link #registrar()}.
     *
     * @param banco banco do desktop
     * @param envio recebe cada operação pronta para o Redis
     */
    public PublicadorDesktop(BancoDeDados banco, Consumer<CrudOperation> envio) {
        this.banco = Objects.requireNonNull(banco, "banco");
        this.envio = Objects.requireNonNull(envio, "envio");
    }

    /**
     * Registra os ouvintes nos repositórios das cinco raízes.
     *
     * @return este publicador
     */
    public PublicadorDesktop registrar() {
        ouvir(Pesquisador.class, DadosDoDesktop::de);
        ouvir(Estacao.class, DadosDoDesktop::de);
        ouvir(Evento.class, DadosDoDesktop::de);
        ouvir(Observacao.class, DadosDoDesktop::de);
        ouvir(Investigacao.class, this::agregado);
        return this;
    }

    private <T extends EntidadeBase> void ouvir(Class<T> classe, Function<T, DadosDeRaiz> dados) {
        Repositorio<T> repositorio = banco.repositorio(classe);
        repositorio.adicionarOuvinte((operacao, entidade) -> {
            String id = entidade.getId();
            String chave = classe.getSimpleName() + ":" + id;
            if (operacao == OperationType.DELETE) {
                DadosDeRaiz ultimoEstado = dados.apply(entidade);
                banco.aposConfirmar(chave, () -> enviar(operacao, ultimoEstado));
            } else {
                banco.aposConfirmar(chave, () -> repositorio.buscarPorId(id).map(dados).ifPresentOrElse(
                        gravada -> enviar(operacao, gravada),
                        () -> LOG.debug("{} {} não existe mais no commit; nada a publicar", classe.getSimpleName(), id)));
            }
        });
    }

    private DadosDeRaiz agregado(Investigacao investigacao) {
        List<Participacao> equipe = consultar(Participacao.class, Participacao.COLUNA_INVESTIGACAO, investigacao.getId());
        equipe.sort(Comparator.comparing(Participacao::getId));
        Laudo laudo = consultar(Laudo.class, Laudo.COLUNA_INVESTIGACAO, investigacao.getId()).stream()
                .findFirst().orElse(null);
        return DadosDoDesktop.de(investigacao, equipe, laudo);
    }

    private <E extends EntidadeBase> List<E> consultar(Class<E> classe, String coluna, String valor) {
        try {
            return new ArrayList<>(banco.repositorio(classe).dao().queryForEq(coluna, valor));
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao ler " + classe.getSimpleName() + " para publicar", e);
        }
    }

    private void enviar(OperationType operacao, DadosDeRaiz dados) {
        envio.accept(Raiz.operacao(operacao, Source.BD1, dados));
    }
}
