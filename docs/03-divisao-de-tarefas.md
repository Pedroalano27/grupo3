# 3. Divisão de tarefas

## 3.1 Como o trabalho é organizado

- Cada tarefa é uma **issue** no GitHub, criada com o modelo *Tarefa*, que pede a parte do
  projeto, os critérios de aceite, o prazo e o tamanho estimado.
- Cada issue tem **um responsável** (*assignee*) e pertence a um **marco** (*Etapa 1* ou
  *Etapa 2*).
- **Labels** indicam a área: `desktop`, `api`, `integrador`, `modelagem`, `documentacao`,
  `testes`, `infra`. O script [`scripts/configurar-github.ps1`](../scripts/configurar-github.ps1)
  cria as labels e os marcos.
- O quadro do **GitHub Projects** tem as colunas *A fazer*, *Fazendo*, *Em revisão* e *Feito*.
- O trabalho entra na `main` por **pull request** revisado por outro membro, com o CI passando
  (ver [CONTRIBUTING.md](../CONTRIBUTING.md)).

## 3.2 Membros e responsabilidades

A divisão é por módulo: cada membro é o responsável principal por uma parte do sistema e
também escreve testes e a documentação da sua parte.

| Membro | Usuário GitHub | Responsabilidade principal | Também colabora em |
|---|---|---|---|
| Bruno Massahiro Watanabe | `BrunoWatanabe` | integrador (Redis) e infraestrutura: esqueleto, build e CI | modelo de domínio, diagramas UML, documentação consolidada e revisão dos PRs |
| Isabella | `isadoutor` | API (Spring Boot + MongoDB) | lado API de todas as fatias; documentação da sua parte |
| Lucas | `lucsgrcia` | aplicação desktop (JavaFX + ORMLite) | tela CRUD genérica e as abas de todas as fatias; documentação da sua parte |
| Jonatas | `jonatas-kalebe` | testes das fatias Investigação e Evento | — |
| Pedro | `Pedroalano27` | testes das fatias Observação, Estação e Pesquisador | — |

Até o fechamento da etapa 1, Jonatas e Pedro não tinham entrado na equipe do grupo na
organização do GitHub. Por isso as issues deles estão sem *assignee* e trazem o nome do
responsável no corpo, e os PRs de testes deles (#43 e #44) vieram de forks.

## 3.3 Issues

**Etapa 1.** As issues #1 a #10, todas de Bruno e já fechadas, são o esqueleto e o modelo de
domínio:

| # | Tarefa |
|---|---|
| 1 | Estrutura multimódulo Maven, Wrapper e Docker Compose |
| 2 | CI no GitHub Actions, modelos de issue e PR e guia de contribuição |
| 3 | Contrato `CrudOperation`, codec JSON e `RedisPublisher` |
| 4 | `BancoDeDados`, `EntidadeBase` e `Repositorio` genérico no desktop |
| 5 | `DocumentoBase`, `ServicoCrud`, `ControladorCrud` e erros RFC 9457 na API |
| 6 | `RedisListenerServer` com validação e contadores |
| 7 | Diagramas de componentes, sequência da integração e classes base |
| 8 | Testes de unidade e de integração do esqueleto |
| 9 | Diagrama de classes do domínio AstroTrace |
| 10 | Classes de domínio no desktop e na API |

O restante da etapa 1 é dividido em fatias por entidade. Em cada fatia, o desktop fica com
Lucas, a API com Isabella e os testes com Jonatas ou Pedro:

| # | Tarefa | Responsável | Prazo |
|---|---|---|---|
| 11 | Tela CRUD genérica no desktop | Lucas | 03/12 |
| 12 | Fatia Pesquisador: desktop, API, testes e documentação | Isabella e Lucas; testes: Pedro | 04/12 |
| 19 | Investigação e Participação no desktop | Lucas | 04/12 |
| 20 | Investigação na API | Isabella | 04/12 |
| 21 | Laudo no desktop e na API | Isabella e Lucas | 04/12 |
| 22 | Testes da fatia Investigação | Jonatas | 05/12 |
| 23 | Observação no desktop | Lucas | 04/12 |
| 24 | Observação na API | Isabella | 04/12 |
| 25 | Testes da fatia Observação | Pedro | 05/12 |
| 26 | Evento no desktop | Lucas | 04/12 |
| 27 | Evento na API | Isabella | 04/12 |
| 28 | Testes da fatia Evento | Jonatas | 05/12 |
| 29 | Estação no desktop e na API | Isabella e Lucas | 04/12 |
| 30 | Testes da fatia Estação | Pedro | 05/12 |
| 14 | Seção 1: introdução do AstroTrace | Bruno | 04/12 |
| 15 | Seção 2: objetivo geral e objetivos específicos | Bruno | 04/12 |
| 16 | Diagramas de componentes e de sequência com o caso AstroTrace | Bruno | 04/12 |
| 17 | Seções 3 e 5: divisão de tarefas e documentação de código | Bruno | 04/12 |
| 18 | Seção 6, JavaDoc agregado e verificação do zip | Bruno | 05/12 |
| 31 | Revisão cruzada dos PRs da etapa 1 | todos | 05/12 |
| 32 | Relatórios individuais da etapa 1 | todos | 05/12 |

**Etapa 2.** Fica com Bruno, responsável pelo integrador:

| # | Tarefa | Prazo |
|---|---|---|
| 13 | Publicar `CrudOperation` a cada gravação (desktop e API) | 10/12 |
| 33 | Transformadores entre os formatos do BD1 e do BD2 | 10/12 |
| 34 | Aplicar a operação no banco de destino | 10/12 |
| 35 | Fila de retry para operações que falharem | 10/12 |
| 36 | Prevenção de eco na sincronização | 10/12 |
| 37 | Idempotência por versão | 10/12 |
| 38 | Reconciliação periódica por versão | 10/12 |

## 3.4 Cronograma

| Planejado | Entregas | Realizado |
|---|---|---|
| até 02/12 | tema escolhido; esqueleto e modelo de domínio (#1 a #10) | esqueleto (PR #39) e modelo de domínio (PR #40) na `main` em 03/12 |
| 03/12 | tela CRUD genérica (#11) | no PR #41, com as telas das fatias |
| 04/12, 18h | PRs de código das fatias abertos (#12, #19 a #21, #23, #24, #26, #27 e #29); Seções 1 a 5 (#14 a #17) | Seções 1 a 5 na `main` em 05/12; PRs da API (#42) e do desktop (#41) mesclados em 05/12 |
| 05/12, 10h | merge dos PRs de testes (#22, #25, #28 e #30) | PRs #43 e #44 mesclados em 05/12 |
| 05/12, 12h | código congelado; depois, Seção 6, JavaDoc agregado e verificação do zip (#18) | código fechado em 05/12, depois do PR #44; Seção 6.4 registrada sobre essa `main` |
| 05/12 | entrega da etapa 1, com os relatórios individuais (#32) | |
| 10/12 | entrega da etapa 2: publicação nas gravações e integrador completo (#13, #33 a #38) | publicação e integrador (#13, #33 a #37) no PR #46, mesclado em 05/12; reconciliação (#38) no PR #47, em 07/12 |

Os PRs de código atrasaram em relação ao plano: o código das fatias e os testes entraram na
`main` no próprio dia da entrega, em PRs revisados e com o CI passando.

## 3.5 Rastreabilidade para o relatório individual

Cada membro lista seus commits com:

```powershell
git log --author="email-da-conta@github.com" --no-merges --format="%h %ad %s" --date=short
```

As mensagens seguem o padrão `tipo(escopo): descrição (#issue)`, o que liga cada commit à sua
tarefa.
