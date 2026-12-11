# Relatório Individual - Bruno

| | |
|---|---|
| **Nome** | Bruno Massahiro Watanabe |
| **Usuário no GitHub** | [`BrunoWatanabe`](https://github.com/BrunoWatanabe) |
| **Grupo** | 3, AstroTrace |
| **Disciplina** | Software para Persistência de Dados |
| **Responsabilidades** | esqueleto e infraestrutura do projeto, modelo de domínio nos dois bancos, integrador (etapa 2), documentação consolidada e revisão dos PRs |

## Resumo

Montei a base que os outros módulos usam e implementei o integrador completo da etapa 2:

- **Base do projeto:** o projeto Maven multimódulo, o ambiente com Docker Compose, o CI e as
  classes base do desktop e da API.
- **Domínio:** as seis entidades do AstroTrace nos dois bancos.
- **Integrador:** publicação nas gravações, transformadores, gravação condicional, fila de
  reprocessamento e reconciliação.
- **Documentação:** escrevi as seções 1 a 6 da documentação e registrei as decisões de projeto.

| Item | Quantidade |
|---|---|
| Commits na `main` (sem contar merges) | 52 |
| Pull requests | 5: [#39], [#40], [#45], [#46] e [#47] |
| Issues sob minha responsabilidade, todas fechadas | 22 |
| Decisões de projeto registradas em [`decisoes.md`](../docs/decisoes.md) | 18 (D1 a D18) |
| Testes do módulo integrador | 69, com 90% de cobertura de linhas (Seção 6.4) |
| PRs dos colegas que revisei e integrei | 4: [#41], [#42], [#43] e [#44] |

Os números são da `main` no commit `51f1fde`, de 11/12/2026. A Seção 5 mostra como conferir.

## 1. Etapa 1

### 1.1 Esqueleto do projeto: PR [#39] (issues #1 a #8)

- **Build:** projeto Maven com quatro módulos (`comum`, `desktop`, `api` e `integrador`), Maven
  Wrapper e versões centralizadas no `pom.xml` raiz. Também fiz o Docker Compose com MongoDB 8
  e Redis 8 e os scripts `executar.ps1` e `executar.sh`.
- **Contrato da integração:** no módulo `comum`, a mensagem `CrudOperation`, o codec JSON que a
  valida e o `RedisPublisher`.
- **Bases para os colegas:**
  - **Desktop:** `BancoDeDados`, `EntidadeBase` (versão otimista e datas em UTC) e o
    `Repositorio` genérico com ORMLite.
  - **API:** `DocumentoBase`, `ServicoCrud`, `ControladorCrud` e as respostas de erro no formato
    RFC 9457.
  - As telas do desktop e os recursos da API das cinco entidades partiram dessas classes.
- **Integrador inicial:** o `RedisListenerServer`, que assina o canal, valida cada mensagem e
  conta as recebidas e as rejeitadas.
- **Organização:** o CI no GitHub Actions, os modelos de issue e de pull request, o
  [`CONTRIBUTING.md`](../CONTRIBUTING.md) e o script que cria as labels e os marcos.
- **Testes:** 119 testes de unidade e de integração, estes com Testcontainers.

| Commit | Data | Mensagem |
|---|---|---|
| [`f034c9e`](https://github.com/SPD-ES-2026-2/grupo3/commit/f034c9e9b7657fa3f7d2c98ab450c8f64072f261) | 2026-12-02 | build: projeto Maven multimódulo com Wrapper e versões centralizadas |
| [`77ac071`](https://github.com/SPD-ES-2026-2/grupo3/commit/77ac0718a8273e68087ca5097d3f0b8ec9e9bd00) | 2026-12-02 | feat(comum): contrato CrudOperation, codec JSON e RedisPublisher |
| [`0877f61`](https://github.com/SPD-ES-2026-2/grupo3/commit/0877f615e9f07edf3fef6df460f58a17257d377a) | 2026-12-02 | feat(desktop): BancoDeDados, EntidadeBase e Repositorio genérico com ORMLite |
| [`200b841`](https://github.com/SPD-ES-2026-2/grupo3/commit/200b841dd3bec12c025b8ce1947bb0d12ba105a1) | 2026-12-02 | feat(api): DocumentoBase, ServicoCrud, ControladorCrud e erros RFC 9457 |
| [`befb088`](https://github.com/SPD-ES-2026-2/grupo3/commit/befb088f145991d9cc810d74d82af4587dbbdba9) | 2026-12-02 | feat(integrador): RedisListenerServer com validação e contadores |
| [`e7bede2`](https://github.com/SPD-ES-2026-2/grupo3/commit/e7bede278bb7194bd5a4a48149ef09cbc428a222) | 2026-12-02 | test: testes de unidade e de integração do esqueleto |
| [`25ae7ed`](https://github.com/SPD-ES-2026-2/grupo3/commit/25ae7ed779016d7b9720d8423a004e5421b104e1) | 2026-12-02 | build: docker compose com MongoDB e Redis e scripts de execução |
| [`e35b551`](https://github.com/SPD-ES-2026-2/grupo3/commit/e35b5513e13d55293c9d72eea6fe419b7446c463) | 2026-12-02 | ci: GitHub Actions, modelos de issue e PR e script de configuração do repositório |
| [`dae9482`](https://github.com/SPD-ES-2026-2/grupo3/commit/dae948288e5a216272bed40649e0c4e16beec13e) | 2026-12-02 | docs: diagramas de componentes, sequência da integração e classes base |
| [`185f69b`](https://github.com/SPD-ES-2026-2/grupo3/commit/185f69b4703883c9d21f0914c5cf627371d8acf4) | 2026-12-02 | docs: README, guia de contribuição e seções iniciais do relatório |
| [`c0aa0cb`](https://github.com/SPD-ES-2026-2/grupo3/commit/c0aa0cbf55e6471e648d8191da0c1f6b5e8df637) | 2026-12-02 | docs: diagrama de componentes com linhas retas |

### 1.2 Modelo de domínio nos dois bancos: PR [#40] (issues #9 e #10)

- **Diagrama de classes do domínio:** Pesquisador, Estação, Evento, Observação, Investigação e
  Laudo, com as relações 1:1, 1:N e N:M e a herança da Observação.
- **Módulo `comum`:** as enumerações do domínio e a normalização (e-mail em minúsculas, códigos
  em maiúsculas).
- **Desktop:** as entidades ORMLite e o `EsquemaDominio`, que cria as tabelas com `UNIQUE`,
  `CHECK` e chaves estrangeiras com `CASCADE` e `RESTRICT`.
- **API:** os documentos e repositórios no MongoDB.
  - A Observação é uma coleção polimórfica.
  - O laudo e os participantes ficam embutidos no documento da investigação.
  - A posição é guardada em GeoJSON, com índice `2dsphere`.
  - Os ganchos de integridade do `ServicoCrud` devolvem 422 e 409.
- **Decisões:** D8 a D11 (agregado da Investigação, Observação polimórfica, integridade
  referencial e regras comuns aos dois lados).

| Commit | Data | Mensagem |
|---|---|---|
| [`1358fbc`](https://github.com/SPD-ES-2026-2/grupo3/commit/1358fbc4d289ef07867b9caa363e4f16bb15c9e7) | 2026-12-02 | docs: diagrama de classes do domínio AstroTrace |
| [`5b835b8`](https://github.com/SPD-ES-2026-2/grupo3/commit/5b835b851259dfd402f2bf47a6b7539ab4cb35df) | 2026-12-02 | feat(comum): enumerações do domínio e normalização de e-mail e códigos |
| [`36981ef`](https://github.com/SPD-ES-2026-2/grupo3/commit/36981efbed0f35314b936dfd5532d4cc0a6af561) | 2026-12-02 | feat(desktop): entidades do domínio com restrições no SQLite |
| [`7dc2ef0`](https://github.com/SPD-ES-2026-2/grupo3/commit/7dc2ef01dc091c3c7f9bc523943cc0f384343af7) | 2026-12-02 | feat(api): ganchos de integridade no ServicoCrud (422 e 409) |
| [`b38efc3`](https://github.com/SPD-ES-2026-2/grupo3/commit/b38efc37c5120936d63f3fdea7ab31d2409b2da6) | 2026-12-02 | feat(api): documentos e repositórios do domínio no MongoDB |
| [`50443cb`](https://github.com/SPD-ES-2026-2/grupo3/commit/50443cb0762bf753ccd5a205727a6007009156b4) | 2026-12-02 | docs: decisões D8 a D11, tema no README e cuidados com o ORMLite |
| [`cd35732`](https://github.com/SPD-ES-2026-2/grupo3/commit/cd35732ae1cad8ae7082b30de348b6210e51c2f9) | 2026-12-03 | docs: como ler o diagrama de componentes |

### 1.3 Documentação da etapa 1: commits na `main` e PR [#45] (issues #14 a #18)

Escrevi as seções 1 a 6 da [documentação](../docs/README.md):

- introdução do AstroTrace e plano com os objetivos;
- divisão de tarefas;
- modelagem, com os diagramas de componentes e de sequência no caso AstroTrace;
- documentação de código;
- testes, com o resultado da etapa 1.

Os commits de 04/12 entraram direto na `main`. O fechamento (resultado da etapa 1 e cronograma
realizado) entrou pelo PR [#45].

| Commit | Data | Mensagem |
|---|---|---|
| [`8b0749e`](https://github.com/SPD-ES-2026-2/grupo3/commit/8b0749e8a41a3000d1ea8edca4f55bb6407c732d) | 2026-12-04 | docs: introdução do AstroTrace (#14) |
| [`74fa738`](https://github.com/SPD-ES-2026-2/grupo3/commit/74fa738413a472a26295d09a66ef2c3578827033) | 2026-12-04 | docs: objetivo geral e objetivos funcionais (#15) |
| [`7991690`](https://github.com/SPD-ES-2026-2/grupo3/commit/799169056ffeeea95edf814d22eefbd3155cf2e3) | 2026-12-04 | docs: divisão de tarefas e documentação de código (#17) |
| [`93dab19`](https://github.com/SPD-ES-2026-2/grupo3/commit/93dab1982a1371c240ada99e182af86b4a2fa514) | 2026-12-04 | docs: diagramas e modelagem com o caso AstroTrace (#16) |
| [`a9df7db`](https://github.com/SPD-ES-2026-2/grupo3/commit/a9df7db543dc36f43ffe64ac477da63577536e14) | 2026-12-04 | docs: exemplos da receita de entidade e do JavaDoc com as entidades do AstroTrace |
| [`feaa0a3`](https://github.com/SPD-ES-2026-2/grupo3/commit/feaa0a32d050da5c11c6f1a572a2bcadaf9fce12) | 2026-12-04 | docs: consultas próprias da API, erro 400 de parâmetro e situação da D11 |
| [`dff86cd`](https://github.com/SPD-ES-2026-2/grupo3/commit/dff86cd68837b763da98849bfd92852472e07ae0) | 2026-12-04 | docs: Seção 6 com os testes das cinco raízes |

| Commit | Data | Mensagem |
|---|---|---|
| [`e0e92ab`](https://github.com/SPD-ES-2026-2/grupo3/commit/e0e92ab06914ab00579b1b207e9e567c5fee2a5d) | 2026-12-05 | docs: resultado da etapa 1 e cronograma realizado (#18) |

## 2. Etapa 2

### 2.1 Integrador e publicação nas gravações: PR [#46] (issues #13 e #33 a #37)

- **Publicação nas gravações (#13):**
  - O desktop publica a `CrudOperation` só depois do commit da transação, e a API publica a
    partir dos eventos do Spring Data.
  - A publicação roda em segundo plano, com 2 s de limite para conectar. Assim, quem grava não
    trava se o Redis cair (D17).
- **Formato da mensagem:** um payload plano por entidade raiz no campo `data`, com ids no lugar
  dos objetos (D12).
- **Transformadores (#33):** um por raiz. Cada um converte o payload na entidade ORMLite ou no
  documento do MongoDB, com as diferenças de forma de cada banco.
- **Aplicação no destino (#34):** o integrador só grava se a mensagem for mais nova que o
  registro do destino. Comparar e gravar é um comando só:
  - no SQLite, `INSERT ... ON CONFLICT DO UPDATE`;
  - no MongoDB, `replaceOne` com `upsert` (D13 e D14).
- **Fila de reprocessamento (#35):**
  - Tudo roda numa thread só, na ordem do canal.
  - A mensagem que falha volta pela fila `crud-retry` no Redis, com espera crescente de 1 s a
    60 s.
  - Falta de referência é tentada até 8 vezes.
  - O que nunca vai dar certo vai para a `crud-dlq` (D15).
- **Prevenção de eco (#36):** o integrador grava direto nos bancos, sem passar pelos
  publicadores, e por isso nunca publica o que aplica.
- **Idempotência por versão (#37):** a chave de comparação é a versão mais a data de alteração.
  Uma remoção deixa uma marca (tombstone) por 24 h no Redis, para uma alteração atrasada não
  trazer de volta um registro apagado.
- **SQLite usado por dois processos:** WAL e `busy_timeout`, para o desktop e o integrador
  gravarem no mesmo arquivo (D16).
- **Testes e documentação:**
  - testes de ponta a ponta com a publicação automática dos dois lados;
  - roteiro de teste da integração;
  - JavaDoc do integrador e as decisões D12 a D17.

| Commit | Data | Mensagem |
|---|---|---|
| [`1ec7467`](https://github.com/SPD-ES-2026-2/grupo3/commit/1ec7467808761c14280b04a16948d6b12a08c0f4) | 2026-12-04 | feat(integrador): gravação condicional no SQLite e no MongoDB com o mapeamento do desktop e da API |
| [`7f3319f`](https://github.com/SPD-ES-2026-2/grupo3/commit/7f3319ff74c3c3e22ca4f50d740aa17b87b76e26) | 2026-12-04 | feat(comum): payload plano de cada raiz no campo data da mensagem |
| [`4c318a6`](https://github.com/SPD-ES-2026-2/grupo3/commit/4c318a6f967c1c42ab9faae40dd879780be60929) | 2026-12-04 | feat(desktop): payload de cada raiz para a mensagem de integração |
| [`53244e2`](https://github.com/SPD-ES-2026-2/grupo3/commit/53244e2a27ccafc65b527d0e2dea6f01ca22c325) | 2026-12-04 | feat(api): payload de cada raiz para a mensagem de integração |
| [`b4e9dad`](https://github.com/SPD-ES-2026-2/grupo3/commit/b4e9dadf6419e434248c1b5a602ffb72e7108e42) | 2026-12-04 | feat(integrador): transformadores por raiz e aplicação condicional nos dois bancos |
| [`75eda3a`](https://github.com/SPD-ES-2026-2/grupo3/commit/75eda3a5f11fb81f5d7853699305a05ac522711f) | 2026-12-04 | feat(desktop): SQLite pronto para ser usado pelo desktop e pelo integrador ao mesmo tempo |
| [`3a00668`](https://github.com/SPD-ES-2026-2/grupo3/commit/3a00668df9d55d2be1d962211e0083793d47120a) | 2026-12-04 | feat(integrador): thread única, reprocessamento no Redis e crud-dlq |
| [`82f1144`](https://github.com/SPD-ES-2026-2/grupo3/commit/82f1144e06789f6d8a14d5dafd2d42f60518f724) | 2026-12-04 | feat(comum): publicação no Redis em segundo plano |
| [`0150888`](https://github.com/SPD-ES-2026-2/grupo3/commit/0150888afde13e83c02a7674b1a6d47c88f862a4) | 2026-12-04 | feat(desktop): publicar as gravações das raízes depois do commit |
| [`c200e62`](https://github.com/SPD-ES-2026-2/grupo3/commit/c200e625cd936f89b61cf42b9b3147f65e1b459e) | 2026-12-04 | feat(api): publicar as gravações das raízes no Redis |
| [`07c51ef`](https://github.com/SPD-ES-2026-2/grupo3/commit/07c51eff22013f2108c599a05924937944a4750d) | 2026-12-04 | test(integrador): ponta a ponta com a publicação automática dos dois lados |
| [`350ecb7`](https://github.com/SPD-ES-2026-2/grupo3/commit/350ecb7f6a58471c1f67694f153fc65d94af7712) | 2026-12-04 | fix: rodar desktop, API e integrador juntos pelo executar.ps1 |
| [`21ea19f`](https://github.com/SPD-ES-2026-2/grupo3/commit/21ea19f7c2e6a44646433802e5039695f981c3eb) | 2026-12-04 | docs(integrador): JavaDoc do pacote e dos processadores com o integrador completo |
| [`782a503`](https://github.com/SPD-ES-2026-2/grupo3/commit/782a50300ee7410ce0ca59d6d4be3d322f21422b) | 2026-12-04 | docs: integração da etapa 2 (decisões D12 a D17, Seções 4 a 6 e README) |
| [`3db157f`](https://github.com/SPD-ES-2026-2/grupo3/commit/3db157f7e87e81d208a54046c09a893220f329fa) | 2026-12-04 | docs: resultado dos testes da etapa 2 e ensaio da integração (Seção 6.4) |
| [`95aeb71`](https://github.com/SPD-ES-2026-2/grupo3/commit/95aeb71d6cdd2e19d222fd1f4ca8b386591ed361) | 2026-12-04 | docs: roteiro de teste da integração com os pré-requisitos de cada passo |
| [`7d395b2`](https://github.com/SPD-ES-2026-2/grupo3/commit/7d395b2661baa9f37612fabde3fdd97d754be0d0) | 2026-12-04 | fix: acentos corretos nos logs do console do Windows |
| [`10699e9`](https://github.com/SPD-ES-2026-2/grupo3/commit/10699e9547783f8da47042c03e4f3f9b530788a1) | 2026-12-05 | docs: resultado da etapa 2 sobre a main da etapa 1 |

### 2.2 Reconciliação dos dois bancos: PR [#47] (issue #38)

- **O problema:** o Pub/Sub do Redis não guarda mensagens. O que é publicado com o Redis ou o
  integrador parado se perde.
- **A solução:** o `Reconciliador` roda na partida do integrador e depois a cada 5 minutos.
  - Compara as chaves de versão (id, versão e data) das raízes nos dois bancos.
  - Aplica a diferença com a mesma gravação condicional, e as remoções saem das filhas para as
    mães (D18).
- **Testes:** o `ReconciliacaoTest` usa MongoDB real e SQLite em arquivo. Com ele, o integrador
  chegou a 69 testes, e a verificação de 07/12 fechou com 318 testes no projeto, sem falhas.

| Commit | Data | Mensagem |
|---|---|---|
| [`01b3154`](https://github.com/SPD-ES-2026-2/grupo3/commit/01b31541d6a0e3d27d871d79c3c510ab2c5794a9) | 2026-12-07 | Agregado da Investigação montado num lugar só |
| [`7b53145`](https://github.com/SPD-ES-2026-2/grupo3/commit/7b53145792fde0ff7c625b76a6825300f60f6983) | 2026-12-07 | Leitura das chaves de versão e dos payloads nos dois bancos |
| [`380d4cb`](https://github.com/SPD-ES-2026-2/grupo3/commit/380d4cbb395e6ad6074fe9b621d8589821647745) | 2026-12-07 | Reconciliação dos dois bancos pela chave de versão |
| [`7ceed12`](https://github.com/SPD-ES-2026-2/grupo3/commit/7ceed1232463a2b8ac1490b0f578002297e1c4ed) | 2026-12-07 | Jar do desktop sem o logback.xml |
| [`105a18a`](https://github.com/SPD-ES-2026-2/grupo3/commit/105a18a45cac5142a017b4143a64a3dbe27e9677) | 2026-12-07 | docs: reconciliação (D18), seções 3 a 6 e diagrama de componentes |
| [`2fa7c50`](https://github.com/SPD-ES-2026-2/grupo3/commit/2fa7c50976ddbb7557515bd03b4bf7422e9fb6cc) | 2026-12-07 | Um aviso por queda da fila de reprocessamento |
| [`9d2891f`](https://github.com/SPD-ES-2026-2/grupo3/commit/9d2891fb52689d0ba9f2ba96b5cbefa06e9450e9) | 2026-12-07 | Teste da entidade que some da origem durante a rodada |
| [`0bf09a5`](https://github.com/SPD-ES-2026-2/grupo3/commit/0bf09a59730d9ce92d55da79a22c6bb548d39f0a) | 2026-12-07 | docs: aviso sobre o par SPD_DB e MONGODB_URI e números da Seção 6.4 |

## 3. Issues sob minha responsabilidade

| Issue | Título | Etapa | Onde foi resolvida |
|---|---|---|---|
| [#1](https://github.com/SPD-ES-2026-2/grupo3/issues/1) | Estrutura multimódulo Maven, Wrapper e Docker Compose | 1 | PR [#39] |
| [#2](https://github.com/SPD-ES-2026-2/grupo3/issues/2) | CI no GitHub Actions, modelos de issue e PR e guia de contribuição | 1 | PR [#39] |
| [#3](https://github.com/SPD-ES-2026-2/grupo3/issues/3) | Contrato CrudOperation, codec JSON e RedisPublisher | 1 | PR [#39] |
| [#4](https://github.com/SPD-ES-2026-2/grupo3/issues/4) | BancoDeDados, EntidadeBase e Repositorio genérico no desktop | 1 | PR [#39] |
| [#5](https://github.com/SPD-ES-2026-2/grupo3/issues/5) | DocumentoBase, ServicoCrud, ControladorCrud e erros RFC 9457 na API | 1 | PR [#39] |
| [#6](https://github.com/SPD-ES-2026-2/grupo3/issues/6) | RedisListenerServer com validação e contadores | 1 | PR [#39] |
| [#7](https://github.com/SPD-ES-2026-2/grupo3/issues/7) | Diagramas de componentes, sequência da integração e classes base | 1 | PR [#39] |
| [#8](https://github.com/SPD-ES-2026-2/grupo3/issues/8) | Testes de unidade e de integração do esqueleto | 1 | PR [#39] |
| [#9](https://github.com/SPD-ES-2026-2/grupo3/issues/9) | Diagrama de classes do domínio AstroTrace | 1 | PR [#40] |
| [#10](https://github.com/SPD-ES-2026-2/grupo3/issues/10) | Classes de domínio no desktop e na API | 1 | PR [#40] |
| [#13](https://github.com/SPD-ES-2026-2/grupo3/issues/13) | Publicar CrudOperation a cada gravação (desktop e API) | 2 | PR [#46] |
| [#14](https://github.com/SPD-ES-2026-2/grupo3/issues/14) | Seção 1: introdução do AstroTrace | 1 | commit [`8b0749e`](https://github.com/SPD-ES-2026-2/grupo3/commit/8b0749e8a41a3000d1ea8edca4f55bb6407c732d) |
| [#15](https://github.com/SPD-ES-2026-2/grupo3/issues/15) | Seção 2: objetivo geral e objetivos específicos | 1 | commit [`74fa738`](https://github.com/SPD-ES-2026-2/grupo3/commit/74fa738413a472a26295d09a66ef2c3578827033) |
| [#16](https://github.com/SPD-ES-2026-2/grupo3/issues/16) | Diagramas de componentes e de sequência com o caso AstroTrace | 1 | commit [`93dab19`](https://github.com/SPD-ES-2026-2/grupo3/commit/93dab1982a1371c240ada99e182af86b4a2fa514) |
| [#17](https://github.com/SPD-ES-2026-2/grupo3/issues/17) | Seções 3 e 5: divisão de tarefas e documentação de código | 1 | commit [`7991690`](https://github.com/SPD-ES-2026-2/grupo3/commit/799169056ffeeea95edf814d22eefbd3155cf2e3) |
| [#18](https://github.com/SPD-ES-2026-2/grupo3/issues/18) | Seção 6, JavaDoc agregado e verificação do zip | 1 | PR [#45] |
| [#33](https://github.com/SPD-ES-2026-2/grupo3/issues/33) | Transformadores entre os formatos do BD1 e do BD2 | 2 | PR [#46] |
| [#34](https://github.com/SPD-ES-2026-2/grupo3/issues/34) | Aplicar a operação no banco de destino | 2 | PR [#46] |
| [#35](https://github.com/SPD-ES-2026-2/grupo3/issues/35) | Fila de retry para operações que falharem | 2 | PR [#46] |
| [#36](https://github.com/SPD-ES-2026-2/grupo3/issues/36) | Prevenção de eco na sincronização | 2 | PR [#46] |
| [#37](https://github.com/SPD-ES-2026-2/grupo3/issues/37) | Idempotência por versão | 2 | PR [#46] |
| [#38](https://github.com/SPD-ES-2026-2/grupo3/issues/38) | Reconciliação periódica por versão | 2 | PR [#47] |

## 4. Coordenação e revisão

- **Organização do trabalho:** criei as labels, os marcos e as issues das duas etapas, com
  responsáveis, critérios de aceite e prazos ([Seção 3](../docs/03-divisao-de-tarefas.md)).
- **Revisão:** revisei, aprovei e integrei os PRs da etapa 1 dos colegas:
  - [#41]: telas do desktop, do Lucas;
  - [#42]: recursos da API, da Isabella;
  - [#43]: testes da Investigação e do Evento, do Jonatas;
  - [#44]: testes da Observação, da Estação e do Pesquisador, do Pedro.
- **Resultado dos testes:** mantive a [Seção 6.4](../docs/06-testes.md) com o resultado do `verify` a
  cada entrega: 119 testes no esqueleto, 233 na etapa 1, 297 na etapa 2 e 318 com a
  reconciliação.
- **Fora do repositório:** montei os slides da apresentação e o guia para cada membro gravar a
  sua parte.

## 5. Como conferir

Os commits deste relatório saem do comando abaixo, rodado na raiz do repositório:

```powershell
git log origin/main --author="BrunoWatanabe" --no-merges --format="%h %ad %s" --date=short
```

[#39]: https://github.com/SPD-ES-2026-2/grupo3/pull/39
[#40]: https://github.com/SPD-ES-2026-2/grupo3/pull/40
[#41]: https://github.com/SPD-ES-2026-2/grupo3/pull/41
[#42]: https://github.com/SPD-ES-2026-2/grupo3/pull/42
[#43]: https://github.com/SPD-ES-2026-2/grupo3/pull/43
[#44]: https://github.com/SPD-ES-2026-2/grupo3/pull/44
[#45]: https://github.com/SPD-ES-2026-2/grupo3/pull/45
[#46]: https://github.com/SPD-ES-2026-2/grupo3/pull/46
[#47]: https://github.com/SPD-ES-2026-2/grupo3/pull/47
