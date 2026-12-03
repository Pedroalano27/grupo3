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

**[GRUPO]** Preencher. Sugestão: um responsável principal por módulo, e documentação e testes
distribuídos entre todos, para que cada membro tenha commits de código, de teste e de
documentação.

| Membro | Usuário GitHub | Responsabilidade principal | Também colabora em |
|---|---|---|---|
| | | aplicação desktop (JavaFX + ORMLite) | |
| | | API (Spring Boot + MongoDB) | |
| | | integrador (Redis) e infraestrutura | |
| | | modelagem UML e documentação | |

## 3.3 Backlog inicial da etapa 1

Tarefas já concluídas no esqueleto (podem ser registradas como issues fechadas, para
documentar o histórico):

| # | Tarefa | Área |
|---|---|---|
| 1 | Estrutura multimódulo Maven, Wrapper, versões centralizadas | infra |
| 2 | CI no GitHub Actions; modelos de issue e PR | infra |
| 3 | Contrato `CrudOperation` + codec JSON + `RedisPublisher` | integrador |
| 4 | `BancoDeDados`, `EntidadeBase`, `Repositorio<T>`, `InstantPersister` | desktop |
| 5 | `DocumentoBase`, `ServicoCrud<T>`, `ControladorCrud<T>`, erros RFC 9457 | api |
| 6 | `RedisListenerServer` com validação e contadores | integrador |
| 7 | Diagramas de componentes, sequência da integração e classes base | modelagem |
| 8 | Testes de unidade e de integração (Testcontainers) do esqueleto | testes |

Tarefas que dependem do tema **[TEMA]**:

| # | Tarefa | Área | Responsável | Prazo |
|---|---|---|---|---|
| 9 | Escolher o tema e descrever problema e motivação (Seção 1) | documentacao | | |
| 10 | Objetivo geral e objetivos funcionais (Seção 2) | documentacao | | |
| 11 | Diagrama de classes do domínio com 1:1, 1:N e N:M (Seção 4) | modelagem | | |
| 12 | Entidades ORMLite e repositórios no desktop | desktop | | |
| 13 | Telas FXML de CRUD (uma por entidade principal) | desktop | | |
| 14 | Documentos, repositórios, serviços e controladores na API | api | | |
| 15 | Decisão embutir × referenciar no MongoDB, justificada (Seção 4) | modelagem | | |
| 16 | Testes dos repositórios e serviços do domínio (Seção 6) | testes | | |
| 17 | Publicar `CrudOperation` a cada gravação (desktop e API) | integrador | | |
| 18 | Revisão final da documentação e geração do .zip da `main` | documentacao | | |

## 3.4 Cronograma

**[GRUPO]** Preencher com as datas da disciplina.

| Período | Entregas |
|---|---|
| até ___ | tema definido; issues 9 a 11 |
| até ___ | issues 12 a 15 |
| até ___ | issues 16 a 18; entrega da etapa 1 |
| até ___ | etapa 2: integrador completo |

## 3.5 Rastreabilidade para o relatório individual

Cada membro lista seus commits com:

```powershell
git log --author="email-da-conta@github.com" --no-merges --format="%h %ad %s" --date=short
```

As mensagens seguem o padrão `tipo(escopo): descrição (#issue)`, o que liga cada commit à sua
tarefa.
