# Relatório Individual - Pedro

| | |
|---|---|
| **Nome** | Pedro Alano Vieira da Silva Portela |
| **Usuário no GitHub** | [`Pedroalano27`](https://github.com/Pedroalano27) |
| **Grupo** | 3, AstroTrace |
| **Disciplina** | Software para Persistência de Dados |
| **Responsabilidades** | testes das fatias Observação, Estação e Pesquisador, no desktop (SQLite) e na API (MongoDB) |

## Resumo

Fiz os testes de três fatias do domínio, Observação, Estação e Pesquisador, nos dois lados do
sistema:

- **Desktop (BD1, SQLite):** as regras dos serviços de cadastro e as restrições do próprio banco
  (`UNIQUE`, chave estrangeira e `CHECK`), com SQLite em memória.
- **API (BD2, MongoDB):** as consultas próprias contra um MongoDB 8 real, que sobe pelo
  Testcontainers, incluindo as buscas por raio que usam o índice `2dsphere`.
- **Camada web da API:** os três controladores com `@WebMvcTest`, conferindo o status HTTP e o
  campo apontado em cada erro.
- **Apresentação:** o bloco 5 da apresentação final (slides 17 a 19), sobre esses testes.

| Item | Quantidade |
|---|---|
| Commits na `main` (sem contar merges) | 3 |
| Pull requests | 1: [#44] |
| Issues sob minha responsabilidade, todas fechadas | 3: #12 (parte de testes), #25 e #30 |
| Testes escritos | 34, em 5 classes, todos passando no CI |
| Linhas nos meus commits | 752 acrescentadas, em 5 arquivos novos de teste |

Os números são da `main` no commit `c6ac019`, de 11/12/2026. A Seção 3 mostra como conferir.

## 1. Testes das fatias Observação, Estação e Pesquisador, PR [#44] (issues #12, #25 e #30)

O PR entrou na `main` pelo merge `87cab75`, em 05/12/2026. São cinco classes de teste novas,
sem mudança no código de produção.

### 1.1 Desktop: `ServicosCadastroTest` (10 testes, SQLite em memória)

Cada teste abre um banco SQLite em memória com o esquema real do desktop e usa os serviços de
cadastro como a tela usa.

- **Pesquisador:** o e-mail é guardado em minúsculas; e-mail inválido e campos vazios são
  recusados, cada um no seu campo. Um e-mail repetido vem do `UNIQUE` do banco, traduzido para a
  tela, e o objeto volta a ser "novo" para o usuário tentar de novo.
- **Conflito de versão:** a edição feita sobre uma versão antiga é recusada antes de gravar.
- **Estação:** o código fica em maiúsculas, a posição fora da faixa é recusada e a exclusão é
  bloqueada enquanto houver observação ligada à estação.
- **Evento:** fim antes do início e posição pela metade são recusados; a exclusão é bloqueada
  por observação; a lista vem do mais recente para o mais antigo.
- **Observação:** cada tipo (visual ou de câmera) exige os seus campos, e só eles.
- **Defesa em profundidade:** três testes passam por fora da validação do serviço e mostram que
  o banco ainda segura o dado. A chave estrangeira impede a exclusão, a inserção apontando para
  um registro inexistente vem como `SQLITE_CONSTRAINT_FOREIGNKEY`, e o `CHECK` recusa o período
  invertido.

### 1.2 API: `ConsultasDominioMongoTest` (8 testes, MongoDB 8 real)

Essa classe sobe um container `mongo:8` pelo Testcontainers. As consultas geoespaciais dependem
do índice `2dsphere`, que um repositório simulado não reproduz.

- **Busca por raio:** com o centro fixo, a estação a 9 km entra, a de 11 km fica fora de um raio
  de 10 km, e o resultado vem em ordem de distância.
- **Observações próximas:** busca num raio e numa janela de tempo.
- **Outras consultas próprias:** pesquisadores por instituição (em ordem de nome), eventos por
  situação e período (do início mais recente para o mais antigo) e investigações por
  pesquisador, pelo campo embutido.
- **Laudo pela raiz:** a versão sobe, o `PUT` da investigação preserva o laudo e o `DELETE` o
  tira.
- **Integridade na remoção:** remoções recusadas enquanto houver referência.
- **Fluxo HTTP completo:** estação, observação de câmera, busca por raio, `422` e `409`.

### 1.3 API: controladores com `@WebMvcTest` (16 testes)

Só a camada web sobe, com o serviço simulado. Os testes conferem o status HTTP e o campo que o
erro aponta.

- **`ControladorEstacaoTest` (5):** `GET /proximas` repassa centro e raio; sem o raio, com
  latitude fora de -90 a 90 ou com número mal escrito, responde `400` apontando o parâmetro; um
  `POST` com longitude fora da faixa responde `400` no campo.
- **`ControladorObservacaoTest` (6):** o `POST` com tipo `VISUAL` cria a subclasse certa; a
  câmera com vídeo fora de `http`/`https` responde `400` no campo `urlVideo`, e com estação
  inexistente, `422`; `GET /proximas` repassa os cinco valores com período, deixa a janela em
  aberto sem período e responde `400` com raio acima do limite.
- **`ControladorPesquisadorTest` (5):** o `GET` sem parâmetro lista todos; `?instituicao=`
  filtra sem os espaços das pontas; um parâmetro desconhecido responde `400`; e-mail inválido
  responde `400` no campo `email`; o `DELETE` de quem participa de investigação responde `409`.

| Commit | Data | Mensagem |
|---|---|---|
| [`d2a3887`](https://github.com/SPD-ES-2026-2/grupo3/commit/d2a388700dd1758e148de184a20ec55474e9c9cf) | 2026-12-05 | test(desktop): regras dos cadastros e restrições do SQLite (#25, #30) |
| [`6ca348b`](https://github.com/SPD-ES-2026-2/grupo3/commit/6ca348b82b597a65c2cf2ac3442b648f5bd1e200) | 2026-12-05 | test(api): endpoints de pesquisadores, estações e observações (#25, #30) |
| [`489b50e`](https://github.com/SPD-ES-2026-2/grupo3/commit/489b50e4db26a2b2b482ec97bba06ef3138262eb) | 2026-12-05 | test(api): consultas próprias no MongoDB real com Testcontainers (#25, #30) |

## 2. Issues sob minha responsabilidade

| Issue | Título | Onde foi resolvida |
|---|---|---|
| [#12](https://github.com/SPD-ES-2026-2/grupo3/issues/12) | Fatia Pesquisador: desktop, API, testes e documentação (testes) | PR [#44] |
| [#25](https://github.com/SPD-ES-2026-2/grupo3/issues/25) | Testes da fatia Observação | PR [#44] |
| [#30](https://github.com/SPD-ES-2026-2/grupo3/issues/30) | Testes da fatia Estação | PR [#44] |

Na issue #12, compartilhada com o Lucas (desktop) e a Isabella (API), fiz a parte dos testes.

## 3. Como conferir

Os commits, no formato da tabela acima:

```powershell
git fetch origin
git log origin/main --author="Pedroalano27" --no-merges --reverse --date=short --format="%h %ad %s"
```

Os commits do PR, pelo merge dele na `main`:

```powershell
git log 87cab75^1..87cab75^2 --author="Pedroalano27" --no-merges --reverse --format="%h %s"   # PR #44
```

As cinco classes rodando (a de consultas precisa do Docker, por causa do Testcontainers):

```powershell
.\mvnw.cmd -pl desktop,api test "-Dtest=ServicosCadastroTest,ConsultasDominioMongoTest,ControladorObservacaoTest,ControladorEstacaoTest,ControladorPesquisadorTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

[#44]: https://github.com/SPD-ES-2026-2/grupo3/pull/44
