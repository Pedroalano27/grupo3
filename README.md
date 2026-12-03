# grupo3 — AstroTrace

> **Tema: AstroTrace**, registro e investigação de meteoros, bólidos e reentradas de
> detritos espaciais. Estações de câmera e cidadãos enviam observações pela API. No
> laboratório, pesquisadores agrupam as observações em eventos, abrem investigações e emitem
> laudos pelo desktop. Modelo de domínio:
> [diagrama de classes](docs/diagramas/classes-dominio.svg); decisões de modelagem:
> [docs/decisoes.md](docs/decisoes.md).

O sistema mantém as mesmas entidades em dois bancos de dados de modelos diferentes e os
sincroniza por mensagens:

| Módulo | Tecnologias | Papel |
|---|---|---|
| [`desktop`](desktop) | JavaFX 21, ORMLite 6.1, SQLite | aplicação MVC de cadastro. Banco **BD1**, relacional |
| [`api`](api) | Spring Boot 4.2, Spring Data MongoDB, MongoDB 8 | API RESTful. Banco **BD2**, de documentos |
| [`integrador`](integrador) | Redis 8, Lettuce, Pub/Sub | recebe e valida as operações publicadas no Redis; na etapa 2, as aplica no outro banco |
| [`comum`](comum) | Gson, Lettuce | contrato `CrudOperation`, codec JSON e `RedisPublisher`, usados pelos três módulos |

![Diagrama de componentes](docs/diagramas/componentes.svg)

No diagrama, o desktop fica à esquerda, a API à direita e a integração pelo Redis no meio.
As linhas cheias já funcionam na etapa 1. As tracejadas são dependências do contrato ou o
que entra na etapa 2: publicar no Redis cada gravação dos dois lados e aplicar a operação no
outro banco. Detalhes em [docs/04-modelagem.md](docs/04-modelagem.md).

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

Depois, cada aplicação em um terminal:

```powershell
.\executar.ps1 desktop      # janela JavaFX; banco em desktop/spd-desktop.db
.\executar.ps1 api          # http://localhost:8080/swagger-ui.html
.\executar.ps1 integrador   # escuta o canal crud-channel do Redis
```

No Linux/macOS use `./executar.sh` com os mesmos argumentos.

| Endereço da API | Conteúdo |
|---|---|
| `/swagger-ui.html` | documentação interativa dos endpoints |
| `/v3/api-docs` | especificação OpenAPI em JSON |
| `/actuator/health` | estado da API e do MongoDB |

Configuração por variável de ambiente:

| Variável | Padrão | Usada por |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017/spd` | api |
| `REDIS_URL` | `redis://localhost:6379` | integrador (e publicadores) |
| `PORT` | `8080` | api |

O banco da aplicação desktop pode ser trocado com `-Dspd.db=caminho/arquivo.db`.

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

## Estrutura

```
├── comum/        contrato de integração: CrudOperation, codec JSON, RedisPublisher
├── desktop/      JavaFX (MVC) + ORMLite: BancoDeDados, EntidadeBase, Repositorio<T>
├── api/          Spring Boot: DocumentoBase, ServicoCrud<T>, ControladorCrud<T>, erros RFC 9457
├── integrador/   RedisListenerServer + ProcessadorDeOperacao
├── docs/         relatório (seções 1 a 6), decisões de projeto e diagramas PlantUML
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

JavaDoc de todos os módulos em uma página: `.\mvnw.cmd -q install -DskipTests` e depois
`.\mvnw.cmd javadoc:aggregate`. O resultado fica em `target/reports/apidocs/index.html`.

## Como contribuir

Fluxo de issues, branches, commits e pull requests: [CONTRIBUTING.md](CONTRIBUTING.md).
