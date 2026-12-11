# Relatório Individual - Lucas

| | |
|---|---|
| **Nome** | Lucas Garcia |
| **Usuário no GitHub** | [`lucsgrcia`](https://github.com/lucsgrcia) |
| **Grupo** | 3, AstroTrace |
| **Disciplina** | Software para Persistência de Dados |
| **Responsabilidades** | aplicação desktop (JavaFX + ORMLite): serviços de cadastro, tela CRUD genérica e as abas das cinco entidades |

## Resumo

Fiz a aplicação desktop, o lado do BD1 (SQLite) que o usuário vê e usa:

- **Serviços de cadastro:** as regras de cada entidade, a validação campo a campo e a tradução
  dos erros do SQLite em mensagens para a tela.
- **Tela CRUD genérica:** uma só vista (`crud.fxml`) e uma classe base, `ControladorCrudFx`,
  que cada aba especializa.
- **Abas:** pesquisadores, estações, eventos, observações e investigações (com equipe e laudo).
- **Melhorias de uso (etapa 2):** feedback de validação em cada campo, busca, filtros, máscaras
  de digitação, atalhos de teclado e aviso de alterações não salvas.
- **Testes e CI:** testes das telas e o ajuste do CI para rodar o JavaFX sem monitor.

| Item | Quantidade |
|---|---|
| Commits na `main` (sem contar merges) | 10 |
| Pull requests | 2: [#41] e [#48] |
| Issues sob minha responsabilidade, todas fechadas | 7 (algumas divididas com a Isabella) |
| Testes das telas do desktop | 25, em 5 classes (a suíte do desktop tem 114 testes, sem falhas) |
| Linhas nos meus commits | cerca de 4.000 acrescentadas e 110 removidas, em 32 arquivos diferentes |

Os números são da `main` no commit `8740adf`, de 11/12/2026. A Seção 4 mostra como conferir.

## 1. Etapa 1: telas e serviços do desktop, PR [#41] (issues #11, #12, #19, #21, #23, #26 e #29)

- **Serviços de cadastro:**
  - Uma classe base, `ServicoCadastro`, com listar, abrir para edição (que confere a versão),
    salvar e excluir.
  - Uma subclasse por entidade (`ServicoPesquisador`, `ServicoEstacao`, `ServicoEvento`,
    `ServicoObservacao` e `ServicoInvestigacao`), cada uma com as regras do seu cadastro.
    Exemplos: período e posição do evento, campos de cada tipo de observação e líder único na
    investigação.
  - A investigação grava o agregado (equipe e laudo) numa transação só.
- **Validação por campo:** a classe `Validacao` converte o texto digitado (decimais com vírgula
  ou ponto, datas no fuso local) e junta os erros por campo. O serviço soma as regras do domínio
  e lança `ValidacaoException` com todos os erros de uma vez.
- **Erros do banco:** o `TradutorDeErros` transforma `UNIQUE`, chave estrangeira e `CHECK` do
  SQLite em mensagens para o usuário, e a `EmUsoException` bloqueia a exclusão de quem ainda é
  referenciado.
- **Tela CRUD genérica (#11):** tabela à esquerda, formulário à direita e os botões Novo,
  Salvar e Excluir. A classe `Formulario` monta os campos numa grade e destaca o campo com erro.
  Cada aba só diz as colunas e os campos.
- **Abas (#12, #19, #21, #23, #26 e #29):** cinco controllers sobre essa base, ligados pelo
  `PrincipalController` e pelo `App`, sem framework de injeção.
- **Testes:** `ConversoresTest` neste PR. Os testes dos serviços entraram nos PRs do Jonatas e
  do Pedro.

| Commit | Data | Mensagem |
|---|---|---|
| [`d6612a2`](https://github.com/SPD-ES-2026-2/grupo3/commit/d6612a2a1ac9f26a6ec55f544941f94bf11b3416) | 2026-12-05 | feat(desktop): serviços de cadastro com validação por campo e erros do SQLite traduzidos (#19, #23, #26, #29) |
| [`f381910`](https://github.com/SPD-ES-2026-2/grupo3/commit/f381910da38a21c52b38f2aeb8135178af4dfc8f) | 2026-12-05 | feat(desktop): tela CRUD genérica com tabela, formulário e campos com erro destacados (#11) |
| [`e7a2bdb`](https://github.com/SPD-ES-2026-2/grupo3/commit/e7a2bdb9b0c20166e209ba4b7eb2a655da489e70) | 2026-12-05 | feat(desktop): abas de pesquisadores, estações, eventos, observações e investigações (#12, #21) |
| [`0aad0c0`](https://github.com/SPD-ES-2026-2/grupo3/commit/0aad0c09a17bc2fe15e9caa182cd8bd2fc2b7d87) | 2026-12-05 | refactor(desktop): id em cada campo do formulário para localizar os controles |

## 2. Etapa 2: melhorias das telas, PR [#48]

Depois do fechamento da etapa 1, melhorei o uso das telas. Não havia issue para isso, então o PR
descreve o que mudou.

- **Feedback de validação:** cada campo com erro ganha borda vermelha, dica e uma mensagem
  abaixo dele, que some quando o texto é corrigido.
- **Busca e contador:** busca instantânea, sem diferenciar maiúsculas, em todas as colunas;
  contador "3 de 25 registros" e mensagem quando nada corresponde.
- **Filtros e colunas (aba de eventos):** filtros por classificação, situação e período de início,
  somados à busca, e colunas de magnitude e posição. A tabela passou a ordenar pelo valor
  real, e não pelo texto: antes, `31/01` ficava depois de `01/02`.
- **Máscaras:** nos campos numéricos só entram sinal, dígitos e um separador, que vira vírgula ao
  sair do campo. As datas ganham a hora. A tela avisa na hora uma coordenada fora da faixa e um
  fim anterior ao início (classe `Mascaras`). A decisão final continua no serviço.
- **Atalhos e proteção:** Ctrl+S salva, Ctrl+N abre registro novo, Ctrl+F vai para a busca, Esc
  limpa o formulário e Delete exclui a linha. Trocar de linha ou clicar em Novo com alterações
  pergunta antes de descartar.
- **Bug achado pelo teste:** o `TableView` avisa a mudança de seleção mais de uma vez por
  clique, e a pergunta de descarte aparecia duas vezes. Passei a fazer a pergunta depois do
  aviso.
- **CI:** os testes de JavaFX falhavam no GitHub com `Unable to open DISPLAY`, porque o runner não
  tem monitor. O `mvnw verify` passou a rodar sob `xvfb-run`.
- **Testes e documentação:** 25 testes das telas, incluindo um que carrega o `crud.fxml` real
  com banco em memória, e a Seção 6.3 do `docs/06-testes.md` atualizada.
- **Limite:** nada em `modelo`, `persistencia` ou `servico` mudou, então o integrador não é
  afetado.

| Commit | Data | Mensagem |
|---|---|---|
| [`b1e7475`](https://github.com/SPD-ES-2026-2/grupo3/commit/b1e7475a14ece04bb7a43dd5442e0345b67ff1fb) | 2026-12-11 | (feat) melhora feedback de validação nos formulários |
| [`5136aa9`](https://github.com/SPD-ES-2026-2/grupo3/commit/5136aa99324ce67693e4983bd14cf46893b5d6ff) | 2026-12-11 | fix(ci): roda testes com display virtual (xvfb) para o JavaFX |
| [`d4792e7`](https://github.com/SPD-ES-2026-2/grupo3/commit/d4792e70d0a035d87702d4c24cc74f5bd3dee585) | 2026-12-11 | (feat) adiciona busca instantânea nas tabelas do desktop |
| [`e19e0aa`](https://github.com/SPD-ES-2026-2/grupo3/commit/e19e0aaddeb5c50168272f338d9f11132002d96c) | 2026-12-11 | (feat): mostrar quantos registros correspondem à busca |
| [`8541c0e`](https://github.com/SPD-ES-2026-2/grupo3/commit/8541c0e00f4b2620b2a979919b432e1946159bb0) | 2026-12-11 | (feat) adiciona filtros, máscaras e aviso de alterações não salvas no desktop |
| [`d19542c`](https://github.com/SPD-ES-2026-2/grupo3/commit/d19542cfe202283f88cd017a3c25e00b7bc97708) | 2026-12-11 | (docs) registra os testes de tela do desktop e o display virtual no CI |

## 3. Issues sob minha responsabilidade

| Issue | Título | Onde foi resolvida |
|---|---|---|
| [#11](https://github.com/SPD-ES-2026-2/grupo3/issues/11) | Tela CRUD genérica no desktop | PR [#41] |
| [#12](https://github.com/SPD-ES-2026-2/grupo3/issues/12) | Fatia Pesquisador: desktop, API, testes e documentação (desktop) | PR [#41] |
| [#19](https://github.com/SPD-ES-2026-2/grupo3/issues/19) | Investigação e Participação no desktop | PR [#41] |
| [#21](https://github.com/SPD-ES-2026-2/grupo3/issues/21) | Laudo no desktop e na API (desktop) | PR [#41] |
| [#23](https://github.com/SPD-ES-2026-2/grupo3/issues/23) | Observação no desktop | PR [#41] |
| [#26](https://github.com/SPD-ES-2026-2/grupo3/issues/26) | Evento no desktop | PR [#41] |
| [#29](https://github.com/SPD-ES-2026-2/grupo3/issues/29) | Estação no desktop e na API (desktop) | PR [#41] |

Nas issues compartilhadas com a Isabella (#12, #21 e #29), fiz o lado do desktop, e ela, o da API.

## 4. Como conferir

Os commits, no formato das tabelas acima:

```powershell
git fetch origin
git log origin/main --author="Lucas" --no-merges --reverse --date=short --format="%h %ad %s"
```

Os commits de um PR, pelo merge dele na `main`:

```powershell
git log 86841ab^1..86841ab^2 --author="Lucas" --no-merges --reverse --format="%h %s"   # PR #41
git log 51f1fde^1..51f1fde^2 --author="Lucas" --no-merges --reverse --format="%h %s"   # PR #48
```

Os testes das telas, rodando o módulo:

```powershell
.\mvnw.cmd -pl desktop -am test
```

[#41]: https://github.com/SPD-ES-2026-2/grupo3/pull/41
[#48]: https://github.com/SPD-ES-2026-2/grupo3/pull/48
