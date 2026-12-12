# Relatório Individual - Isabella

| | |
|---|---|
| **Nome** | Isabella Machado Doutor |
| **Usuário no GitHub** | [`isadoutor`](https://github.com/isadoutor) |
| **Grupo** | 3, AstroTrace |
| **Disciplina** | Software para Persistência de Dados |
| **Responsabilidades** | API REST (Spring Boot + MongoDB): serviços, controladores e consultas próprias das cinco raízes do domínio e o subrecurso do laudo |

## Resumo

Fiz a API, o lado do BD2 (MongoDB) que outros sistemas consomem por HTTP:

- **Filtros e erro 400:** a leitura dos parâmetros da URL na listagem e nas buscas, com erro 400
  para parâmetro desconhecido ou com valor inválido.
- **Cinco recursos:** pesquisadores, estações, eventos, observações e investigações, cada um com
  serviço, controlador e uma consulta própria.
- **Consultas próprias:** busca por instituição, por raio (com o índice `2dsphere`), por situação
  e período e por participante.
- **Laudo:** o subrecurso `/api/investigacoes/{id}/laudo`, gravado pela investigação.
- **Regras de integridade:** as mesmas do SQLite: 422 para referência inexistente e 409 para
  remover um registro ainda referenciado.

| Item | Quantidade |
|---|---|
| Commits na `main` (sem contar merges) | 7 |
| Pull requests | 1: [#42] |
| Issues sob minha responsabilidade, todas fechadas | 6 (três divididas com o Lucas) |
| Endpoints novos além do CRUD | 5: duas buscas `/proximas` e o `GET`, `PUT` e `DELETE` do laudo; além deles, filtros em três listagens |
| Testes das minhas classes | 2 escritos por mim; outros 56, em 7 classes, escritos pelo Jonatas e pelo Pedro nos PRs [#43] e [#44] |
| Linhas nos meus commits | cerca de 1.170 acrescentadas e 16 removidas, em 21 arquivos diferentes |

Os números são da `main` no commit `28a5b2a`, de 11/12/2026. A Seção 3 mostra como conferir.

## 1. Etapa 1: as cinco raízes na API, PR [#42] (issues #12, #20, #21, #24, #27 e #29)

- **Filtros de consulta e erro 400:**
  - A classe `Filtros` lê os parâmetros da URL recebidos num mapa: texto, enumeração (sem
    diferenciar maiúsculas), instante ISO-8601 em UTC, número obrigatório dentro de uma faixa e
    período não invertido.
  - Um parâmetro que o recurso não conhece é recusado. Assim, um erro de digitação como
    `?nomee=` não vira uma listagem sem filtro.
  - A `ParametroInvalidoException` vira 400 "Parâmetro inválido" no `TratadorDeErros`, no formato
    RFC 9457 e com o nome do parâmetro na resposta.
  - O `ControladorCrud` passou a receber os filtros na listagem. Um recurso com consulta própria
    sobrescreve `listar`, em vez de criar outro `@GetMapping` no mesmo caminho, o que daria erro
    de mapeamento ambíguo na partida.
- **Pesquisadores (#12):** `GET /api/pesquisadores?instituicao=`, pelo índice em `instituicao`.
  Quem participa de alguma investigação não pode ser removido (409).
- **Estações (#29):** `GET /api/estacoes/proximas?lat=&lon=&raioKm=`.
  - A classe `ConsultaGeo` monta o critério `$geoWithin` com `$centerSphere` sobre o índice
    `2dsphere`. Diferente de `$nearSphere`, ele pode ser combinado com outros filtros.
  - O resultado sai ordenado da estação mais próxima para a mais distante, pela fórmula de
    haversine. O raio vai até 2.000 km.
  - Estação com observações de câmera não pode ser removida (409).
- **Eventos (#27):** `GET /api/eventos?status=&de=&ate=`, com cada filtro opcional, pelo índice
  `(status, inicio)` e do início mais recente para o mais antigo. Evento com observações ou
  investigações não pode ser removido (409).
- **Observações (#24):** `GET /api/observacoes/proximas`, com raio e janela de tempo opcional,
  para achar relatos candidatos ao mesmo evento, em ordem cronológica. O serviço confere se o
  evento e a estação da observação de câmera existem (422).
- **Investigações e laudo (#20 e #21):**
  - `GET /api/investigacoes?pesquisadorId=` lista as investigações de que um pesquisador
    participa.
  - Regras do agregado no modelo, com Bean Validation (400): exatamente um líder e nenhum
    pesquisador repetido. São as mesmas regras dos índices únicos da tabela `participacao` no
    SQLite.
  - O `PUT` da investigação preserva o laudo e o id de quem já participava, para a etapa 2 não
    trocar o UUID da linha de `participacao` no SQLite.
  - Subrecurso `GET`, `PUT` e `DELETE /api/investigacoes/{id}/laudo`. O laudo é gravado pela raiz
    (lê a investigação, troca o laudo e chama `save()`), passando pela versão e pela auditoria do
    documento. Quem edita a equipe não apaga o laudo por engano.
- **Testes:**
  - Um teste no `ControladorCrudTest`: parâmetro desconhecido responde 400, sem listar.
  - Um teste no `ApiApplicationTest`: a especificação OpenAPI (`/v3/api-docs`) mostra os
    parâmetros de cada consulta própria e o subrecurso do laudo, e a listagem de observações
    continua sem parâmetros.
  - Os testes dos serviços e dos controladores entraram nos PRs do Jonatas ([#43]) e do Pedro
    ([#44]). Por isso, este PR precisava entrar na `main` antes dos deles.
- **Revisão:** o Bruno revisou o PR e rodou o `verify` completo junto com o PR [#41] e os testes
  das cinco raízes: 233 testes, sem falhas, e o CI verde.

| Commit | Data | Mensagem |
|---|---|---|
| [`9cb6cf4`](https://github.com/SPD-ES-2026-2/grupo3/commit/9cb6cf484ae1c7e8fab754cfc1c65e1ad5c7e9d4) | 2026-12-05 | feat(api): filtros de consulta na listagem e erro 400 para parâmetro inválido |
| [`89771f4`](https://github.com/SPD-ES-2026-2/grupo3/commit/89771f447f19f3b29d24c743d00246129363699a) | 2026-12-05 | feat(api): recurso de pesquisadores com busca por instituição (#12) |
| [`24d3686`](https://github.com/SPD-ES-2026-2/grupo3/commit/24d36866ab7e945431df0a2590ca174ecbe81b07) | 2026-12-05 | feat(api): recurso de estações com busca por raio (#29) |
| [`d3bee26`](https://github.com/SPD-ES-2026-2/grupo3/commit/d3bee2681838b0d0514ad7f1b30cbbf33151168d) | 2026-12-05 | feat(api): recurso de eventos com filtro por situação e período (#27) |
| [`9628412`](https://github.com/SPD-ES-2026-2/grupo3/commit/96284120fdf25b020524b7aa8bb37073816b8108) | 2026-12-05 | feat(api): recurso de observações com busca no espaço e no tempo (#24) |
| [`acbb7fe`](https://github.com/SPD-ES-2026-2/grupo3/commit/acbb7fe1841770dac5b21c164ce21be23bbbacfe) | 2026-12-05 | feat(api): recurso de investigações com equipe e subrecurso do laudo (#20, #21) |
| [`6925a92`](https://github.com/SPD-ES-2026-2/grupo3/commit/6925a92982ec32b7b871d2cf7bebfb6b645efe6a) | 2026-12-05 | test(api): consultas próprias e subrecurso do laudo na especificação OpenAPI |

## 2. Issues sob minha responsabilidade

| Issue | Título | Onde foi resolvida |
|---|---|---|
| [#12](https://github.com/SPD-ES-2026-2/grupo3/issues/12) | Fatia Pesquisador: desktop, API, testes e documentação (API) | PR [#42] |
| [#20](https://github.com/SPD-ES-2026-2/grupo3/issues/20) | Investigação na API | PR [#42] |
| [#21](https://github.com/SPD-ES-2026-2/grupo3/issues/21) | Laudo no desktop e na API (API) | PR [#42] |
| [#24](https://github.com/SPD-ES-2026-2/grupo3/issues/24) | Observação na API | PR [#42] |
| [#27](https://github.com/SPD-ES-2026-2/grupo3/issues/27) | Evento na API | PR [#42] |
| [#29](https://github.com/SPD-ES-2026-2/grupo3/issues/29) | Estação no desktop e na API (API) | PR [#42] |

Nas issues compartilhadas com o Lucas (#12, #21 e #29), fiz o lado da API, e ele, o do desktop.

## 3. Como conferir

Os commits, no formato da tabela acima:

```powershell
git fetch origin
git log origin/main --author="isadoutor" --no-merges --reverse --date=short --format="%h %ad %s"
```

Os commits do PR, pelo merge dele na `main`:

```powershell
git log 9f62a25^1..9f62a25^2 --author="isadoutor" --no-merges --reverse --format="%h %s"   # PR #42
```

Os testes da API, rodando o módulo (com o Docker aberto, para os testes com MongoDB):

```powershell
.\mvnw.cmd -pl api -am test
```

[#41]: https://github.com/SPD-ES-2026-2/grupo3/pull/41
[#42]: https://github.com/SPD-ES-2026-2/grupo3/pull/42
[#43]: https://github.com/SPD-ES-2026-2/grupo3/pull/43
[#44]: https://github.com/SPD-ES-2026-2/grupo3/pull/44
