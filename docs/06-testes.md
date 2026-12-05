# 6. Testes unitários

## 6.1 Estratégia

Os testes seguem três níveis, do mais rápido ao mais completo:

| Nível | Infraestrutura | Exemplo |
|---|---|---|
| **Unidade** | nenhuma: objetos em memória e dublês (Mockito) | `CrudOperationTest`, `ServicoCrudTest`, `RedisListenerServerTest` |
| **Persistência embutida** | SQLite em memória (`jdbc:sqlite::memory:`), um banco novo por teste | `RepositorioTest`, `ServicosCadastroTest`, `ServicoInvestigacaoTest` |
| **Fatia web** | Spring MVC sem servidor e sem banco (`@WebMvcTest`) | `ControladorCrudTest`, `ControladorEstacaoTest` |
| **Integração** | MongoDB e Redis reais em contêineres (Testcontainers) | `ConsultasDominioMongoTest`, `IntegracaoRedisTest` |

Princípios:

- **Cada teste é independente.** O SQLite em memória é recriado em `@BeforeEach`, e o MongoDB é
  esvaziado antes de cada teste. A ordem de execução não importa.
- **Datas controladas.** O `Repositorio` recebe um `Clock`. Nos testes, `RelogioDeTeste` fixa e
  avança o tempo, então datas são comparadas por igualdade exata, sem `sleep`.
- **O banco é testado de verdade.** Restrições `UNIQUE`, `NOT NULL` e `FOREIGN KEY` são
  verificadas pelo SQLite real, não simuladas.
- **Sem Docker, os testes de integração são pulados**, não falham
  (`@Testcontainers(disabledWithoutDocker = true)`). O CI do GitHub sempre os executa.
- **Nomes descritivos.** `@DisplayName` em português descreve o comportamento esperado, e
  `@Nested` agrupa os casos por operação.

## 6.2 Como executar

```powershell
.\mvnw.cmd verify                          # todos os módulos
.\mvnw.cmd -pl desktop -am test            # só um módulo (e o que ele usa)
.\mvnw.cmd -pl desktop -am test "-Dtest=RepositorioTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

- Resultados: `<módulo>/target/surefire-reports/`
- Cobertura: `<módulo>/target/site/jacoco/index.html` (gerado na fase `test`)

## 6.3 Testes existentes

### comum

| Classe | O que verifica |
|---|---|
| `CrudOperationTest` | fábricas `create`/`update`/`delete`; validação de cada campo obrigatório; igualdade por valor; `Source.oposta()` |
| `CrudOperationCodecTest` | ida e volta JSON; formato dos campos (enums por nome, data ISO-8601); campos extras ignorados; 10 tipos de mensagem inválida; `data` com `Instant` |
| `RedisConfigTest` | prioridade propriedade > variável de ambiente > padrão |
| `NormalizacaoTest` | e-mail em minúsculas e código em maiúsculas, sem espaços nas pontas e sem depender do idioma do sistema |

### desktop

| Classe | O que verifica |
|---|---|
| `RepositorioTest` | inserir (UUID, datas, versão 0, id informado, `UNIQUE`, `NOT NULL`); consultar (`QueryBuilder`); atualizar (versão +1, conflito de versão, inexistente); remover; relação 1:N com `ForeignCollection`; banco recusa chave estrangeira inválida e remoção de pai referenciado; ouvintes (ordem, falha isolada, remoção) |
| `BancoDeDadosTest` | `foreign_keys` ligado; diagnóstico; cache de repositórios; persistência em arquivo com espaço no caminho; transação confirmada, desfeita com exceção original e com exceção verificada; URL inválida |
| `InstantPersisterTest` | formato fixo em UTC; leitura com e sem fração; ordem do texto igual à cronológica |
| `EntidadeBaseTest` | igualdade por classe e id; `toString` |
| `ConversoresTest` | decimal com vírgula ou ponto e recusa de milhar e notação científica; data local de Brasília convertida para UTC e de volta; data inexistente recusada; `Validacao` guarda o primeiro erro de cada campo |
| `ServicosCadastroTest` | regras de cada cadastro (e-mail, faixa de latitude, período e posição do evento, campos por tipo da observação); e-mail repetido vindo do `UNIQUE`, traduzido, com o id de volta a nulo; conflito de versão ao abrir para edição; exclusão bloqueada por referência; chave estrangeira e `CHECK` do banco como última garantia, com o `RESTRICT` chegando como `SQLITE_CONSTRAINT_TRIGGER` |
| `ServicoInvestigacaoTest` | investigação, equipe e laudo criados juntos; regras da equipe; troca de líder num só salvar mantendo os UUIDs e subindo a versão da raiz; índice parcial do líder traduzido; remoção de membro e de laudo; tudo ou nada quando o laudo falha dentro da transação; exclusão em cascata |
| `EsquemaDominioTest` | as 7 tabelas e os índices extras; `inicializar` repetido; tabela filha sem a mãe falha ("no such table"); `NOT NULL`, `UNIQUE` e `CHECK` escritos no `columnDefinition` (e-mail, latitude, período e posição do evento, campos por tipo e URL da observação, confiança e laudo único, participação repetida, segundo LÍDER); `RESTRICT` entre agregados; `CASCADE` da investigação para laudo e participações |

### api

| Classe | O que verifica |
|---|---|
| `ServicoCrudTest` | `criar` usa `insert` e descarta versão e datas do cliente; `atualizar` preserva `criadoEm` e respeita a versão enviada; 404 em buscar, atualizar e remover inexistentes; ganchos de integridade (ordem das chamadas; recusa sem gravar nem apagar) |
| `GeradorDeIdTest` | UUID gerado para id nulo, vazio ou em branco; id informado mantido |
| `ControladorCrudTest` | os 5 endpoints; `201` com `Location`; `400` com erros por campo; JSON mal formado; `404`, `409` (versão, id repetido, recurso em uso) e `422` (referência inexistente) em Problem Details |
| `ModeloJsonTest` | JSON do domínio com o Jackson da aplicação: `tipo` escolhe a subclasse da observação; tipo desconhecido recusado; `localizacao` e regras de validação fora do JSON; `laudo` só de leitura |
| `ServicosDominioTest` | integridade nos serviços das cinco raízes com repositórios simulados: remoção recusada enquanto houver referência (409); referência inexistente apontada no campo (422, inclusive `participantes[i].pesquisadorId`); `PUT` da investigação preserva o laudo e os ids da equipe; laudo gravado e removido pela raiz |
| `ControladorPesquisadorTest`, `ControladorEstacaoTest`, `ControladorEventoTest`, `ControladorObservacaoTest`, `ControladorInvestigacaoTest` | consultas próprias de cada raiz e seus filtros; `400` "Parâmetro inválido" para parâmetro desconhecido, número mal escrito, faixa, enumeração, data fora do ISO-8601 e período invertido; regras do corpo (líder único, URL do vídeo, fim depois do início); subrecurso do laudo |
| `ApiApplicationTest` | contexto completo sobe sem MongoDB; OpenAPI lista os endpoints, as consultas próprias e o subrecurso do laudo; Swagger UI publicada |
| `MongoIntegracaoTest` | **MongoDB 8 real**: auditoria e versão; UUID também via `repository.save`; conflito de versão; id repetido não sobrescreve; consulta derivada; ciclo REST completo; `/actuator/health` |
| `ConsultasDominioMongoTest` | **MongoDB 8 real**: cada consulta própria (estação a 9 km dentro e a 11 km fora de um raio de 10 km, janela de tempo, período, campo embutido); laudo pela raiz com a versão subindo; remoções recusadas; fluxo HTTP com `422` e `409` |
| `ModeloDominioMongoTest` | **MongoDB 8 real**: índices criados na partida (únicos, 2dsphere, composto sem duplicata, `participantes.pesquisadorId`); e-mail repetido; GeoJSON em [longitude, latitude]; coleção polimórfica (`_class` e `tipo`) e leitura pelo apelido; ids das partes embutidas; métodos `exists...` |

### integrador

| Classe | O que verifica |
|---|---|
| `RedisListenerServerTest` | mensagem válida processada; inválidas descartadas e contadas; falha no processador isolada; ciclo de vida |
| `IntegracaoRedisTest` | **Redis 8 real**: operação publicada chega intacta; ordem de 20 mensagens preservada; lixo no canal não derruba a assinatura; 0 assinantes sem integrador; `start` duplicado recusado |

## 6.4 Resultado atual

Atualize esta tabela a cada entrega com a saída de `.\mvnw.cmd verify` e os relatórios do
JaCoCo.

Etapa 1, 2026-12-05, `main` no commit `87cab75`, extraída com `git archive` numa pasta nova,
Windows 11, JDK 21, Docker 29:

| Módulo | Testes | Falhas | Pulados | Cobertura de linhas | Cobertura de ramos |
|---|---|---|---|---|---|
| comum | 36 | 0 | 0 | 47% | 91% |
| desktop | 79 | 0 | 0 | 45% | 49% |
| api | 108 | 0 | 0 | 86% | 79% |
| integrador | 10 | 0 | 0 | 79% | 90% |
| **Total** | **233** | **0** | **0** | | |

Por pacote, no desktop: `persistencia` 92%, `servico` 85%, `modelo` 70% e `controller` 0%.

Para comparação, o esqueleto em 2026-11-25:

| Módulo | Testes | Falhas | Pulados | Cobertura de linhas | Cobertura de ramos |
|---|---|---|---|---|---|
| comum | 34 | 0 | 0 | 73% | 89% |
| desktop | 40 | 0 | 0 | 73% | 83% |
| api | 35 | 0 | 0 | 96% | 85% |
| integrador | 10 | 0 | 0 | 84% | 90% |
| **Total** | **119** | **0** | **0** | | |

O que fica sem cobertura, e por quê:

- **comum:** `RedisPublisher` é exercitado pelo `IntegracaoRedisTest`, mas no módulo
  `integrador`, e as enumerações do domínio (pacote `dominio`) são usadas pelos testes do
  desktop e da API. O JaCoCo mede cada módulo separadamente, por isso a cobertura de linhas
  caiu em relação ao esqueleto.
- **desktop:** as telas (`App`, `Launcher` e o pacote `controller`) dependem do toolkit gráfico
  do JavaFX e não têm teste automatizado. Elas só leem o formulário e chamam os serviços; as
  regras, a tradução de erros e a transação do agregado estão nos serviços, que têm 85% de
  cobertura. As telas foram conferidas abrindo o aplicativo com dados de exemplo: listagem
  de cada aba, erro de validação e e-mail repetido em Pesquisadores, edição de estação, troca de
  líder com alteração do laudo e observação de câmera nova.
- **api:** o que falta está em `ApiApplication.main` e nos getters e setters do modelo.
