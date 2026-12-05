package br.ufg.inf.spd.desktop.servico;

import br.ufg.inf.spd.comum.dominio.ClassificacaoEvento;
import br.ufg.inf.spd.comum.dominio.PapelNaInvestigacao;
import br.ufg.inf.spd.desktop.modelo.Evento;
import br.ufg.inf.spd.desktop.modelo.Investigacao;
import br.ufg.inf.spd.desktop.modelo.Laudo;
import br.ufg.inf.spd.desktop.modelo.Participacao;
import br.ufg.inf.spd.desktop.modelo.Pesquisador;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import br.ufg.inf.spd.desktop.persistencia.Repositorio;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Agregado Investigação: a investigação, a equipe (tabela {@code participacao}, a relação
 * N:M com os pesquisadores) e o laudo (1:1), gravados juntos numa transação.
 *
 * <ul>
 *   <li><b>Equipe por diferença.</b> Quem continua na equipe mantém a linha e o UUID; só
 *       saem os removidos e só entram os novos. A etapa 2 usa esses UUIDs para casar as
 *       linhas com os participantes embutidos no MongoDB.</li>
 *   <li><b>Rebaixar antes de promover.</b> O índice único parcial
 *       {@code ux_participacao_um_lider} é conferido linha a linha; na troca de líder, o
 *       antigo vira analista antes de o novo virar líder.</li>
 *   <li><b>Raiz sempre atualizada.</b> Mesmo quando só a equipe ou o laudo muda, a
 *       investigação é regravada e a versão sobe: a raiz representa o agregado inteiro.</li>
 *   <li><b>Tudo ou nada.</b> Se o laudo violar o {@code CHECK}, a equipe e a investigação
 *       voltam ao que eram.</li>
 * </ul>
 */
public class ServicoInvestigacao extends ServicoCadastro<Investigacao> {

    /**
     * Pesquisador na equipe, como a tela envia.
     *
     * @param pesquisadorId UUID do pesquisador
     * @param papel         papel na investigação
     */
    public record Membro(String pesquisadorId, PapelNaInvestigacao papel) {
    }

    /**
     * Laudo como a tela envia; {@code emitidoEm} nulo mantém o anterior ou usa o instante atual.
     *
     * @param conclusao          texto da conclusão
     * @param classificacaoFinal classificação final do fenômeno
     * @param confianca          de 0 a 1
     * @param emitidoEm          instante de emissão, ou {@code null}
     */
    public record DadosLaudo(String conclusao, ClassificacaoEvento classificacaoFinal, Double confianca,
                             Instant emitidoEm) {
    }

    private final Repositorio<Participacao> participacoes;
    private final Repositorio<Laudo> laudos;
    private final Clock relogio;

    /**
     * Cria o serviço.
     *
     * @param banco banco aberto
     */
    public ServicoInvestigacao(BancoDeDados banco) {
        this(banco, Clock.systemUTC());
    }

    /**
     * Cria o serviço com um relógio definido (usado nos testes).
     *
     * @param banco   banco aberto
     * @param relogio relógio para a data do primeiro laudo
     */
    public ServicoInvestigacao(BancoDeDados banco, Clock relogio) {
        super(banco, Investigacao.class);
        this.participacoes = banco.repositorio(Participacao.class);
        this.laudos = banco.repositorio(Laudo.class);
        this.relogio = Objects.requireNonNull(relogio, "relogio");
    }

    /**
     * Equipe da investigação, com o líder primeiro.
     *
     * @param investigacaoId UUID da investigação
     * @return participações, possivelmente vazia
     */
    public List<Participacao> equipe(String investigacaoId) {
        List<Participacao> equipe = consultar(participacoes, Participacao.COLUNA_INVESTIGACAO, investigacaoId);
        equipe.sort(Comparator.comparing(Participacao::getPapel));
        return equipe;
    }

    /**
     * Laudo da investigação.
     *
     * @param investigacaoId UUID da investigação
     * @return o laudo, se houver
     */
    public Optional<Laudo> laudo(String investigacaoId) {
        return consultar(laudos, Laudo.COLUNA_INVESTIGACAO, investigacaoId).stream().findFirst();
    }

    /**
     * Líder de cada investigação, para a tabela da tela (uma consulta só).
     *
     * @return UUID do pesquisador líder por UUID da investigação
     */
    public Map<String, String> liderPorInvestigacao() {
        Map<String, String> lideres = new HashMap<>();
        for (Participacao p : consultar(participacoes, Participacao.COLUNA_PAPEL, PapelNaInvestigacao.LIDER)) {
            lideres.put(p.getInvestigacao().getId(), p.getPesquisador().getId());
        }
        return lideres;
    }

    /**
     * Investigações que já têm laudo, para a tabela da tela (uma consulta só).
     *
     * @return UUIDs das investigações
     */
    public Set<String> investigacoesComLaudo() {
        Set<String> ids = new HashSet<>();
        laudos.listarTodos().forEach(l -> ids.add(l.getInvestigacao().getId()));
        return ids;
    }

    /**
     * Grava a investigação com a equipe e o laudo, numa transação.
     *
     * @param investigacao investigação preenchida pela tela (nova ou aberta para edição)
     * @param equipe       equipe desejada
     * @param dadosLaudo   laudo desejado, ou {@code null} para não ter laudo
     * @param validacao    erros de conversão já encontrados pela tela
     * @return a investigação gravada
     * @throws ValidacaoException se algum campo for inválido
     */
    public Investigacao salvar(Investigacao investigacao, List<Membro> equipe, DadosLaudo dadosLaudo,
                               Validacao validacao) {
        validar(investigacao, validacao);
        validarEquipe(equipe, validacao);
        validarLaudo(dadosLaudo, validacao);
        validacao.lancarSeHouver();
        boolean nova = investigacao.getId() == null;
        try {
            return banco.emTransacao(() -> {
                if (nova) {
                    repositorio.inserir(investigacao);
                } else {
                    repositorio.atualizar(investigacao);
                }
                sincronizarEquipe(investigacao, equipe);
                sincronizarLaudo(investigacao, dadosLaudo);
                return investigacao;
            });
        } catch (RuntimeException e) {
            if (nova) {
                investigacao.setId(null); // a transação foi desfeita: a investigação continua nova
            }
            throw e;
        }
    }

    @Override
    public Investigacao salvar(Investigacao investigacao, Validacao validacao) {
        // pela tela genérica a equipe e o laudo não mudam: grava com os que já existem
        List<Membro> atual = investigacao.getId() == null ? List.of() : equipe(investigacao.getId()).stream()
                .map(p -> new Membro(p.getPesquisador().getId(), p.getPapel())).toList();
        DadosLaudo laudoAtual = investigacao.getId() == null ? null : laudo(investigacao.getId())
                .map(l -> new DadosLaudo(l.getConclusao(), l.getClassificacaoFinal(), l.getConfianca(),
                        l.getEmitidoEm()))
                .orElse(null);
        return salvar(investigacao, atual, laudoAtual, validacao);
    }

    @Override
    protected Comparator<Investigacao> ordem() {
        return ServicoCadastro.<Investigacao, Instant>porCampo(Investigacao::getAbertaEm).reversed();
    }

    @Override
    protected void validar(Investigacao i, Validacao v) {
        v.texto("titulo", i.getTitulo(), 200);
        v.obrigatorio("status", i.getStatus());
        v.obrigatorio("abertaEm", i.getAbertaEm());
        Evento evento = i.getEvento();
        if (evento == null) {
            v.erro("evento", "obrigatório");
        } else if (!banco.repositorio(Evento.class).existe(evento.getId())) {
            v.erro("evento", "evento não encontrado");
        }
    }

    private void validarEquipe(List<Membro> equipe, Validacao v) {
        long lideres = equipe.stream().filter(m -> m.papel() == PapelNaInvestigacao.LIDER).count();
        if (lideres != 1) {
            v.erro("equipe", "a equipe precisa de exatamente um líder");
        }
        Set<String> vistos = new HashSet<>();
        Repositorio<Pesquisador> pesquisadores = banco.repositorio(Pesquisador.class);
        for (Membro membro : equipe) {
            if (membro.papel() == null || membro.pesquisadorId() == null) {
                v.erro("equipe", "cada membro precisa de pesquisador e papel");
            } else if (!vistos.add(membro.pesquisadorId())) {
                v.erro("equipe", "um pesquisador aparece duas vezes");
            } else if (!pesquisadores.existe(membro.pesquisadorId())) {
                v.erro("equipe", "pesquisador não encontrado");
            }
        }
    }

    private static void validarLaudo(DadosLaudo laudo, Validacao v) {
        if (laudo == null) {
            return;
        }
        v.texto("conclusao", laudo.conclusao(), 5000);
        v.obrigatorio("classificacaoFinal", laudo.classificacaoFinal());
        v.obrigatorio("confianca", laudo.confianca());
        v.faixa("confianca", laudo.confianca(), 0, 1);
    }

    private void sincronizarEquipe(Investigacao investigacao, List<Membro> desejada) {
        Map<String, Participacao> atuais = new LinkedHashMap<>();
        for (Participacao p : equipe(investigacao.getId())) {
            atuais.put(p.getPesquisador().getId(), p);
        }
        Map<String, PapelNaInvestigacao> papeis = new LinkedHashMap<>();
        desejada.forEach(m -> papeis.put(m.pesquisadorId(), m.papel()));

        // 1. quem saiu
        for (Participacao atual : atuais.values()) {
            if (!papeis.containsKey(atual.getPesquisador().getId())) {
                participacoes.remover(atual.getId());
            }
        }
        // 2. rebaixar o líder que deixa de ser líder
        for (Participacao atual : atuais.values()) {
            PapelNaInvestigacao novo = papeis.get(atual.getPesquisador().getId());
            if (novo != null && atual.getPapel() == PapelNaInvestigacao.LIDER && novo != PapelNaInvestigacao.LIDER) {
                atual.setPapel(novo);
                participacoes.atualizar(atual);
            }
        }
        // 3. novos analistas, 4. promover ou inserir o líder
        List<Map.Entry<String, PapelNaInvestigacao>> ordem = new ArrayList<>(papeis.entrySet());
        ordem.sort(Comparator.comparing(e -> e.getValue() == PapelNaInvestigacao.LIDER));
        for (Map.Entry<String, PapelNaInvestigacao> desejado : ordem) {
            Participacao atual = atuais.get(desejado.getKey());
            if (atual == null) {
                Pesquisador pesquisador = new Pesquisador();
                pesquisador.setId(desejado.getKey());
                participacoes.inserir(new Participacao(investigacao, pesquisador, desejado.getValue()));
            } else if (atual.getPapel() != desejado.getValue()) {
                atual.setPapel(desejado.getValue());
                participacoes.atualizar(atual);
            }
        }
    }

    private void sincronizarLaudo(Investigacao investigacao, DadosLaudo dados) {
        Optional<Laudo> atual = laudo(investigacao.getId());
        if (dados == null) {
            atual.ifPresent(l -> laudos.remover(l.getId()));
            return;
        }
        if (atual.isPresent()) {
            Laudo laudo = atual.get();
            laudo.setConclusao(dados.conclusao());
            laudo.setClassificacaoFinal(dados.classificacaoFinal());
            laudo.setConfianca(dados.confianca());
            if (dados.emitidoEm() != null) {
                laudo.setEmitidoEm(dados.emitidoEm());
            }
            laudos.atualizar(laudo);
        } else {
            Instant emitidoEm = dados.emitidoEm() != null ? dados.emitidoEm()
                    : relogio.instant().truncatedTo(ChronoUnit.MILLIS);
            laudos.inserir(new Laudo(investigacao, dados.conclusao(), dados.classificacaoFinal(),
                    dados.confianca(), emitidoEm));
        }
    }

    private static <E extends br.ufg.inf.spd.desktop.persistencia.EntidadeBase> List<E> consultar(
            Repositorio<E> repositorio, String coluna, Object valor) {
        try {
            return new ArrayList<>(repositorio.dao().queryForEq(coluna, valor));
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao consultar " + repositorio.classe().getSimpleName(), e);
        }
    }
}
