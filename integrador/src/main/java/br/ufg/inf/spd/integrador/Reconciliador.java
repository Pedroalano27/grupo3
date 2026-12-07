package br.ufg.inf.spd.integrador;

import br.ufg.inf.spd.comum.dados.ChaveDeVersao;
import br.ufg.inf.spd.comum.dados.DadosDeRaiz;
import br.ufg.inf.spd.comum.dados.Raiz;
import br.ufg.inf.spd.comum.mensagem.CrudOperation;
import br.ufg.inf.spd.comum.mensagem.CrudOperationCodec;
import br.ufg.inf.spd.comum.mensagem.OperationType;
import br.ufg.inf.spd.comum.mensagem.Source;
import br.ufg.inf.spd.integrador.AplicadorDeOperacoes.Resultado;
import br.ufg.inf.spd.integrador.ClassificadorDeFalhas.TipoDeFalha;
import br.ufg.inf.spd.integrador.destino.LeitorDeBanco;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Compara os dois bancos e reaplica o que ficou para trás: gravações feitas com o Redis ou o
 * integrador fora do ar, cuja mensagem se perdeu (o Pub/Sub não guarda mensagens).
 *
 * <p>Para cada raiz, lê as chaves ({@code versao}, {@code atualizadoEm}) dos dois lados e, por
 * id:</p>
 * <ul>
 *   <li>chaves iguais: nada a fazer;</li>
 *   <li>chaves diferentes: o lado com a chave maior é a origem de um {@code UPDATE};</li>
 *   <li>só existe de um lado e há um tombstone com chave igual ou maior: a entidade foi removida
 *       no outro lado e a remoção ainda não chegou aqui; vira um {@code DELETE} vindo do lado
 *       onde ela falta;</li>
 *   <li>só existe de um lado, sem tombstone (ou com um mais antigo): vira um {@code CREATE}
 *       vindo do lado onde ela existe.</li>
 * </ul>
 * <p>As operações passam pelo {@link AplicadorDeOperacoes}, com as mesmas regras das mensagens
 * (gravação condicional pela chave e tombstones), e não são publicadas: não há eco. As gravações
 * seguem a ordem das raízes (Pesquisador, Estação, Evento, Observação, Investigação), para as
 * chaves estrangeiras do SQLite já existirem; as remoções vêm depois, na ordem inversa.</p>
 *
 * <p>Uma operação que falha por um motivo do dado (e-mail repetido, por exemplo) fica no
 * relatório e é tentada de novo na rodada seguinte, sem ir para a {@code crud-dlq}. Se um banco
 * ou o Redis estiver fora do ar, a rodada para e o resto fica para a próxima.</p>
 *
 * <p>Limite: uma remoção feita com o integrador fora do ar não deixa tombstone, então a entidade
 * volta a partir do outro banco. Na dúvida, o dado é preservado.</p>
 */
public class Reconciliador {

    private static final Logger LOG = LoggerFactory.getLogger(Reconciliador.class);

    private final Map<Source, LeitorDeBanco> leitores = new EnumMap<>(Source.class);
    private final AplicadorDeOperacoes aplicador;
    private final Tombstones tombstones;

    /**
     * Cria o reconciliador.
     *
     * @param leitores   um leitor para cada banco (BD1 e BD2)
     * @param aplicador  aplicador das operações, com os destinos dos mesmos bancos
     * @param tombstones registro das remoções, o mesmo do aplicador
     */
    public Reconciliador(List<LeitorDeBanco> leitores, AplicadorDeOperacoes aplicador, Tombstones tombstones) {
        for (LeitorDeBanco leitor : leitores) {
            this.leitores.put(leitor.banco(), leitor);
        }
        if (this.leitores.size() != Source.values().length) {
            throw new IllegalArgumentException("informe um leitor para cada banco");
        }
        this.aplicador = Objects.requireNonNull(aplicador, "aplicador");
        this.tombstones = Objects.requireNonNull(tombstones, "tombstones");
    }

    /**
     * Faz uma rodada completa e registra o resumo no log. Deve rodar na thread do integrador,
     * para não aplicar nada ao mesmo tempo que as mensagens.
     *
     * @return o que foi encontrado e aplicado
     */
    public Relatorio reconciliar() {
        int iguais = 0;
        List<Item> itens = new ArrayList<>();
        String interrupcao = null;
        try {
            List<Pendencia> gravacoes = new ArrayList<>();
            List<Pendencia> remocoes = new ArrayList<>();
            for (Raiz raiz : Raiz.values()) {
                iguais += comparar(raiz, gravacoes, remocoes);
            }
            // remoções das filhas antes das mães (Observação antes de Evento e Estação)
            Collections.reverse(remocoes);
            for (Pendencia pendencia : gravacoes) {
                aplicar(pendencia).ifPresent(itens::add);
            }
            for (Pendencia pendencia : remocoes) {
                aplicar(pendencia).ifPresent(itens::add);
            }
        } catch (RuntimeException e) {
            interrupcao = resumo(e);
        }
        Relatorio relatorio = new Relatorio(iguais, itens, interrupcao);
        registrar(relatorio);
        return relatorio;
    }

    /** Compara uma raiz; devolve quantas entidades estão iguais nos dois bancos. */
    private int comparar(Raiz raiz, List<Pendencia> gravacoes, List<Pendencia> remocoes) {
        Map<String, ChaveDeVersao> noSqlite = leitores.get(Source.BD1).chaves(raiz);
        Map<String, ChaveDeVersao> noMongo = leitores.get(Source.BD2).chaves(raiz);
        Set<String> ids = new TreeSet<>(noSqlite.keySet());
        ids.addAll(noMongo.keySet());
        int iguais = 0;
        for (String id : ids) {
            ChaveDeVersao sqlite = noSqlite.get(id);
            ChaveDeVersao mongo = noMongo.get(id);
            if (sqlite != null && mongo != null) {
                if (sqlite.maiorQue(mongo)) {
                    gravacoes.add(new Pendencia(raiz, id, OperationType.UPDATE, Source.BD1, null));
                } else if (mongo.maiorQue(sqlite)) {
                    gravacoes.add(new Pendencia(raiz, id, OperationType.UPDATE, Source.BD2, null));
                } else {
                    iguais++;
                }
                continue;
            }
            Source onde = sqlite != null ? Source.BD1 : Source.BD2;
            ChaveDeVersao chave = sqlite != null ? sqlite : mongo;
            Optional<ChaveDeVersao> remocao = tombstones.buscar(raiz, id);
            if (remocao.isPresent() && !chave.maiorQue(remocao.get())) {
                remocoes.add(new Pendencia(raiz, id, OperationType.DELETE, onde.oposta(), remocao.get()));
            } else {
                gravacoes.add(new Pendencia(raiz, id, OperationType.CREATE, onde, null));
            }
        }
        return iguais;
    }

    /**
     * Aplica uma pendência no banco oposto ao da origem.
     *
     * @return o item do relatório; vazio se a entidade sumiu da origem depois da comparação
     * @throws RuntimeException se um banco ou o Redis estiver fora do ar (interrompe a rodada)
     */
    private Optional<Item> aplicar(Pendencia pendencia) {
        Source destino = pendencia.origem().oposta();
        try {
            CrudOperation operacao;
            if (pendencia.tipo() == OperationType.DELETE) {
                operacao = new CrudOperation(pendencia.raiz().entidade(), OperationType.DELETE, pendencia.origem(),
                        pendencia.id(), CrudOperationCodec.dataToJson(pendencia.remocao()), Instant.now());
            } else {
                Optional<DadosDeRaiz> dados = leitores.get(pendencia.origem()).ler(pendencia.raiz(), pendencia.id());
                if (dados.isEmpty()) {
                    // removida ou alterada na origem depois da comparação: a próxima rodada vê o estado novo
                    LOG.debug("Reconciliação: {} {} sumiu de {} durante a rodada", pendencia.raiz().entidade(),
                            pendencia.id(), pendencia.origem());
                    return Optional.empty();
                }
                operacao = Raiz.operacao(pendencia.tipo(), pendencia.origem(), dados.get());
            }
            Resultado resultado = aplicador.aplicar(operacao);
            return Optional.of(new Item(pendencia.raiz(), pendencia.id(), pendencia.tipo(), destino, resultado, null));
        } catch (RuntimeException e) {
            if (ClassificadorDeFalhas.classificar(e) == TipoDeFalha.INDISPONIVEL) {
                throw e;
            }
            LOG.warn("Reconciliação: {} {} {} não foi aplicado em {}: {}", pendencia.tipo(),
                    pendencia.raiz().entidade(), pendencia.id(), destino, resumo(e));
            return Optional.of(new Item(pendencia.raiz(), pendencia.id(), pendencia.tipo(), destino, null, resumo(e)));
        }
    }

    private static void registrar(Relatorio relatorio) {
        if (!relatorio.completa()) {
            LOG.warn("Reconciliação interrompida ({}); o resto fica para a próxima rodada. Até aqui: {} iguais, "
                    + "{} aplicadas", relatorio.interrupcao(), relatorio.iguais(), relatorio.aplicadas());
        } else if (relatorio.itens().isEmpty()) {
            LOG.info("Reconciliação: os dois bancos batem ({} registros)", relatorio.iguais());
        } else {
            LOG.info("Reconciliação: {} iguais; {} enviadas ao MongoDB e {} ao SQLite ({} aplicadas, {} descartadas "
                            + "pela versão ou pelo tombstone, {} com falha)",
                    relatorio.iguais(), relatorio.para(Source.BD2), relatorio.para(Source.BD1),
                    relatorio.aplicadas(), relatorio.descartadas(), relatorio.falhas());
        }
    }

    private static String resumo(Throwable erro) {
        Throwable raiz = erro;
        while (raiz.getCause() != null && raiz.getCause() != raiz) {
            raiz = raiz.getCause();
        }
        String mensagem = raiz.getMessage() == null ? raiz.getClass().getSimpleName() : raiz.getMessage();
        return raiz == erro ? mensagem : erro.getClass().getSimpleName() + ": " + mensagem;
    }

    /** Diferença encontrada na comparação, ainda não aplicada. */
    private record Pendencia(Raiz raiz, String id, OperationType tipo, Source origem, ChaveDeVersao remocao) {
    }

    /**
     * Uma operação feita pela reconciliação.
     *
     * @param raiz      raiz da entidade
     * @param id        UUID da entidade
     * @param tipo      {@code CREATE}, {@code UPDATE} ou {@code DELETE}
     * @param destino   banco onde foi aplicada
     * @param resultado o que o aplicador fez, ou {@code null} se falhou
     * @param falha     motivo da falha, ou {@code null}
     */
    public record Item(Raiz raiz, String id, OperationType tipo, Source destino, Resultado resultado, String falha) {
    }

    /**
     * Resultado de uma rodada.
     *
     * @param iguais      entidades com a mesma chave nos dois bancos
     * @param itens       operações feitas, na ordem em que foram aplicadas
     * @param interrupcao motivo da interrupção (banco ou Redis fora do ar), ou {@code null}
     */
    public record Relatorio(int iguais, List<Item> itens, String interrupcao) {

        /**
         * Copia a lista de itens.
         */
        public Relatorio {
            itens = List.copyOf(itens);
        }

        /**
         * Diz se a rodada chegou ao fim.
         *
         * @return {@code true} se não foi interrompida
         */
        public boolean completa() {
            return interrupcao == null;
        }

        /**
         * Operações que gravaram ou removeram no destino.
         *
         * @return a contagem
         */
        public long aplicadas() {
            return itens.stream()
                    .filter(i -> i.resultado() == Resultado.APLICADA || i.resultado() == Resultado.REMOVIDA)
                    .count();
        }

        /**
         * Operações aceitas pelo aplicador que não mudaram o destino (chave do destino maior,
         * tombstone, nada a remover).
         *
         * @return a contagem
         */
        public long descartadas() {
            return itens.stream()
                    .filter(i -> i.resultado() != null)
                    .filter(i -> i.resultado() != Resultado.APLICADA && i.resultado() != Resultado.REMOVIDA)
                    .count();
        }

        /**
         * Operações que falharam por um motivo do dado.
         *
         * @return a contagem
         */
        public long falhas() {
            return itens.stream().filter(i -> i.falha() != null).count();
        }

        /**
         * Operações enviadas a um banco.
         *
         * @param destino banco
         * @return a contagem
         */
        public long para(Source destino) {
            return itens.stream().filter(i -> i.destino() == destino).count();
        }
    }
}
