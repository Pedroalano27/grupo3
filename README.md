# grupo3 — AstroTrace

Projeto final do grupo 3 na disciplina Software para Persistência de Dados. Este é o documento
principal: explica o contexto do projeto, quem fez o quê e como rodar. A documentação
completa (seções 1 a 6) está em [`docs/`](docs/README.md), e os relatórios individuais em
[`relatorios-individuais/`](relatorios-individuais).

## Contexto

- **O problema:** um mesmo meteoro, bólido ou reentrada de detrito espacial costuma ser visto
  por várias pessoas e câmeras. Os relatos chegam de muitos lugares, sem ligação entre si.
- **O que o AstroTrace faz:**
  - Estações de câmera e cidadãos enviam as observações pela API.
  - No laboratório, pesquisadores usam o desktop para agrupar as observações em eventos,
    investigar cada evento e emitir um laudo que confirma ou descarta o fenômeno.
- **O desafio de persistência:** as mesmas seis entidades existem em dois bancos de modelos
  diferentes, um relacional e um de documentos, e ficam iguais por meio de mensagens. As
  entidades são Pesquisador, Estação, Evento, Observação, Investigação e Laudo.
- **Onde ver mais:**
  - [diagrama de classes do domínio](docs/diagramas/classes-dominio.svg);
  - [decisões de projeto](docs/decisoes.md);
  - [Seção 1, Introdução](docs/01-introducao.md).

## Como funciona

O sistema mantém as mesmas entidades em dois bancos de dados de modelos diferentes e os
sincroniza por mensagens:

| Módulo | Tecnologias | Papel |
|---|---|---|
| [`desktop`](desktop) | JavaFX 21, ORMLite 6.1, SQLite | aplicação MVC de cadastro. Banco **BD1**, relacional |
| [`api`](api) | Spring Boot 4.2, Spring Data MongoDB, MongoDB 8 | API RESTful. Banco **BD2**, de documentos |
| [`integrador`](integrador) | Redis 8, Lettuce, Pub/Sub | recebe as operações publicadas no Redis, converte cada uma para o modelo do outro banco e a aplica lá se for mais nova; reprocessa as falhas passageiras |
| [`comum`](comum) | Gson, Lettuce | contrato `CrudOperation`, payload de cada entidade, codec JSON e publicação no Redis, usados pelos três módulos |

![Diagrama de componentes](docs/diagramas/componentes.svg)

No diagrama, o desktop fica à esquerda, a API à direita e a integração pelo Redis no meio.
Cada gravação confirmada num lado é publicada no Redis, e o integrador a aplica no banco do
outro lado. As linhas cheias são chamadas e gravações; as tracejadas, o uso do contrato do
módulo `comum`. Detalhes em [docs/04-modelagem.md](docs/04-modelagem.md).

O integrador:

- só grava se a mensagem for mais nova que o registro do destino;
- tenta de novo quando o destino falha e manda para a fila `crud-dlq` o que nunca vai dar certo;
- compara os dois bancos na partida e a cada 5 minutos (reconciliação), para recuperar o que
  se perdeu com o Redis ou o integrador parado.

## Equipe

| Membro | Usuário GitHub | Parte no projeto |
|---|---|---|
| Bruno Massahiro Watanabe | `BrunoWatanabe` | esqueleto e infraestrutura, modelo de domínio, integrador e documentação |
| Lucas | `lucsgrcia` | aplicação desktop |
| Isabella | `isadoutor` | API |
| Jonatas | `jonatas-kalebe` | testes da Investigação e do Evento |
| Pedro | `Pedroalano27` | testes da Observação, da Estação e do Pesquisador |

- **Divisão de tarefas e issues:** [Seção 3](docs/03-divisao-de-tarefas.md).
- **Relatórios individuais:** um por membro, citando os próprios commits, em
  [`relatorios-individuais/`](relatorios-individuais).

## Situação do projeto

| Etapa | Prazo | O que entrou |
|---|---|---|
| 1 | 05/12/2026 | seções 1 a 6 da documentação; cadastro das cinco entidades raiz no desktop (SQLite) e na API (MongoDB); 233 testes |
| 2 | 10/12/2026 | publicação de cada gravação no Redis; integrador completo, com transformadores, gravação condicional por versão, reprocessamento, `crud-dlq` e reconciliação; 318 testes, sem falhas |

Os números de testes e de cobertura de cada entrega estão na
[Seção 6.4](docs/06-testes.md#64-resultado-atual). Depois da etapa 2, o desktop ganhou busca,
filtros e validação nos formulários (PR #48).

## Pré-requisitos

| Ferramenta | Para quê | Observação |
|---|---|---|
| JDK 17 ou mais novo | tudo | o CI usa Temurin 17; desenvolvido com Temurin 21 |
| Docker | MongoDB e Redis locais; testes de integração | sem Docker os testes de integração são **pulados**, não falham |
| Git | versionamento | configure `user.email` com o e-mail da sua conta do GitHub |

Não é preciso instalar o Maven: o projeto traz o Maven Wrapper (`mvnw`/`mvnw.cmd`).

## Compilar e testar

```powershell
.\mvnw.cmd verify          # Windows
./mvnw verify              # Linux/macOS
```

O `verify` compila os quatro módulos e roda todos os testes JUnit. Se o Docker estiver
rodando, os testes com MongoDB e Redis reais também rodam (Testcontainers sobe e derruba
os contêineres sozinho). Saídas:

- resultado dos testes: `<módulo>/target/surefire-reports/`
- cobertura (JaCoCo): `<módulo>/target/site/jacoco/index.html`

Para rodar só um módulo: `.\mvnw.cmd -pl desktop -am test`.

## Executar

Suba os bancos de apoio (uma vez):

```powershell
docker compose up -d            # MongoDB (27017) + Redis (6379)
docker compose up -d mongodb    # só o MongoDB, se o Redis já roda em outro lugar
```

Depois, cada aplicação em um terminal. Para ver a integração, rode as três ao mesmo tempo:

```powershell
.\executar.ps1 desktop      # janela JavaFX; banco em desktop/spd-desktop.db
.\executar.ps1 api          # http://localhost:8080/swagger-ui.html
.\executar.ps1 integrador   # aplica no outro banco o que o desktop e a API publicam
```

No Linux/macOS use `./executar.sh` com os mesmos argumentos. O desktop e a API funcionam
sozinhos; sem o integrador, as gravações só não chegam ao outro lado.

| Endereço da API | Conteúdo |
|---|---|
| `/swagger-ui.html` | documentação interativa dos endpoints |
| `/v3/api-docs` | especificação OpenAPI em JSON |
| `/actuator/health` | estado da API e do MongoDB |

Configuração por variável de ambiente:

| Variável | Padrão | Usada por |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017/spd` | api, integrador |
| `REDIS_URL` | `redis://localhost:6379` | desktop, api, integrador |
| `SPD_DB` | `desktop/spd-desktop.db` | desktop, integrador |
| `SPD_RECONCILIACAO_MINUTOS` | `5` | integrador (`0`: reconcilia só na partida) |
| `PORT` | `8080` | api |

O desktop e o integrador precisam abrir o **mesmo arquivo** SQLite. Se trocar o banco com
`SPD_DB`, defina a variável com o mesmo caminho **absoluto** nos dois terminais (`$env:SPD_DB =
"C:\dados\astrotrace.db"`). Um caminho relativo apontaria para arquivos diferentes, porque o
desktop roda na pasta `desktop` e o integrador na raiz do projeto. Os dois mostram no log o
caminho absoluto que abriram. Pela IDE, a opção de VM `-Dspd.db=...` tem prioridade sobre a
variável.

Na partida, o integrador reconcilia o arquivo SQLite e o banco do MongoDB que recebeu: o que
existe só de um lado é copiado para o outro. Confira o par `SPD_DB` e `MONGODB_URI` antes de
abri-lo, para não misturar os dados de dois ambientes.

Com o Redis fora do ar, o desktop e a API continuam gravando e avisam no log que a operação
não foi publicada. O que ficou sem publicar chega ao outro banco pela reconciliação do
integrador, que compara os dois bancos na partida e a cada 5 minutos. Para não publicar nada, use `SPD_PUBLICAR=false` na API ou, pela IDE, a
opção de VM `-Dspd.publicar=false` no desktop.

### Testar a integração

Com os três rodando:

1. **Desktop → API.** No desktop, cadastre dois pesquisadores (aba Pesquisadores) e um evento
   (aba Eventos). Eles aparecem em `GET /api/pesquisadores` e `GET /api/eventos` pelo Swagger,
   com o mesmo `id`, a mesma `versao` e as mesmas datas.
2. **API → desktop.** Pelo Swagger, crie uma estação com `POST /api/estacoes`. No desktop,
   clique em **Recarregar** na aba Estações: a tela não se atualiza sozinha.
3. **Investigação inteira.** Na aba Investigações do desktop, abra uma investigação do evento do
   passo 1, com um pesquisador como líder, o outro como analista, e emita o laudo. Ela chega a
   `GET /api/investigacoes` como um documento só, com `participantes` e `laudo` embutidos.
4. **Remoção.** Exclua pelo Swagger a estação do passo 2 (`DELETE /api/estacoes/{id}`) e
   recarregue a aba Estações no desktop: ela sumiu. Um registro ainda referenciado, como um
   pesquisador da equipe do passo 3, não pode ser excluído (`409`).
5. **Reconciliação.** Feche o integrador, cadastre um pesquisador no desktop e uma estação pelo
   Swagger e abra o integrador de novo. Na partida, o log mostra as duas operações aplicadas e
   o resumo da rodada (`Reconciliação: ... enviadas ao MongoDB e ... ao SQLite`).
6. **Falhas.** O log do integrador mostra cada operação aplicada, descartada (mais antiga que
   a do destino) ou reagendada. As filas ficam no Redis:

   ```powershell
   docker exec spd-redis redis-cli ZCARD crud-retry          # aguardando nova tentativa
   docker exec spd-redis redis-cli LRANGE crud-dlq 0 -1      # descartadas, com o erro
   ```

O que cada passo faz por dentro está no
[diagrama de sequência](docs/04-modelagem.md#42-integração-diagrama-de-sequência).

## Problemas conhecidos

**Windows: `Unable to establish loopback connection` / `failed to open a new selector`.** Em
algumas máquinas a pasta Temp do perfil recusa o socket local que o Java usa internamente em
conexões de rede (Lettuce, Tomcat). O `pom.xml` e o `executar.ps1` já contornam isso. Se
acontecer ao executar pela IDE, acrescente esta opção de VM na configuração de execução:

```
-Djdk.net.unixdomain.tmpdir=C:\Users\Public
```

**Porta 6379 ocupada ao subir o Redis pelo Docker.** Já existe um Redis rodando (por exemplo,
no WSL). Use esse e suba só o MongoDB: `docker compose up -d mongodb`.

**Aviso "Outra aplicacao do projeto esta aberta" no `executar.ps1`.** No Windows, uma
aplicação do projeto já aberta trava os jars no repositório Maven local, e a instalação falha
ao substituí-los. O script avisa e segue com os jars já instalados, o que basta para rodar as
três juntas. Se você mudou o código de `comum`, `desktop` ou `api`, feche todas e rode de novo.

**Dado criado pela API não aparece no desktop.** A tela lê o banco quando abre a aba ou quando
você clica em **Recarregar**. Se mesmo assim não aparecer, confira no log do integrador se a
operação foi aplicada e se o desktop e o integrador abriram o mesmo arquivo (`SPD_DB`).

## Estrutura

```
├── comum/        contrato de integração: CrudOperation, payloads (dados), codec JSON, publicação
├── desktop/      JavaFX (MVC) + ORMLite: BancoDeDados, Repositorio<T>, serviços, PublicadorDesktop
├── api/          Spring Boot: ServicoCrud<T>, ControladorCrud<T>, erros RFC 9457, PublicadorApi
├── integrador/   Integrador, AplicadorDeOperacoes, transformadores, destinos, reconciliação, crud-retry e crud-dlq
├── docs/         relatório (seções 1 a 6), decisões de projeto e diagramas PlantUML
├── relatorios-individuais/  um relatório por membro, com os próprios commits
├── scripts/      configuração do repositório no GitHub (labels e marcos)
├── .github/      CI (GitHub Actions) e modelos de issue e pull request
├── docker-compose.yml
└── pom.xml       POM pai: versões, plugins, JaCoCo, JavaDoc
```

## Documentação

| Seção | Arquivo |
|---|---|
| 1. Introdução | [docs/01-introducao.md](docs/01-introducao.md) |
| 2. Plano | [docs/02-plano.md](docs/02-plano.md) |
| 3. Divisão de tarefas | [docs/03-divisao-de-tarefas.md](docs/03-divisao-de-tarefas.md) |
| 4. Modelagem | [docs/04-modelagem.md](docs/04-modelagem.md) |
| 5. Documentação de código | [docs/05-documentacao-de-codigo.md](docs/05-documentacao-de-codigo.md) |
| 6. Testes unitários | [docs/06-testes.md](docs/06-testes.md) |
| Decisões de projeto | [docs/decisoes.md](docs/decisoes.md) |
| Relatórios individuais | [relatorios-individuais/](relatorios-individuais) |

JavaDoc de todos os módulos em uma página: `.\mvnw.cmd -q install -DskipTests` e depois
`.\mvnw.cmd javadoc:aggregate`. O resultado fica em `target/reports/apidocs/index.html`.

## Como contribuir

Fluxo de issues, branches, commits e pull requests: [CONTRIBUTING.md](CONTRIBUTING.md).
