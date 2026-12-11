# 6. Testes unitários

## 6.1 Estratégia

Os testes seguem três níveis, do mais rápido ao mais completo:

| Nível | Infraestrutura | Exemplo |
|---|---|---|
| **Unidade** | nenhuma: objetos em memória e dublês (Mockito) | `CrudOperationTest`, `ServicoCrudTest`, `RedisListenerServerTest` |
| **Persistência embutida** | SQLite em memória (`jdbc:sqlite::memory:`), um banco novo por teste | `RepositorioTest`, `ServicosCadastroTest`, `ServicoInvestigacaoTest` |
| **Fatia web** | Spring MVC sem servidor e sem banco (`@WebMvcTest`) | `ControladorCrudTest`, `ControladorEstacaoTest` |
| **Integração** | MongoDB e Redis reais em contêineres (Testcontainers) | `ConsultasDominioMongoTest`, `IntegracaoRedisTest`, `PontaAPontaTest` |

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
- **Os testes do desktop que usam JavaFX precisam de uma tela** (`FormularioTest` e
  `EventoControllerFxTest`). No Windows e no macOS basta rodar. Num Linux sem interface gráfica,
  como o runner do GitHub, falham com `Unable to open DISPLAY`; por isso o CI roda o Maven sob
  `xvfb-run -a` (display virtual), e localmente se faz o mesmo:
  `xvfb-run -a ./mvnw -pl desktop -am test`.

## 6.3 Testes existentes

### comum

| Classe | O que verifica |
|---|---|
| `CrudOperationTest` | fábricas `create`/`update`/`delete`; validação de cada campo obrigatório; igualdade por valor; `Source.oposta()` |
| `CrudOperationCodecTest` | ida e volta JSON; formato dos campos (enums por nome, data ISO-8601); campos extras ignorados; 10 tipos de mensagem inválida; `data` com `Instant` |
| `RedisConfigTest` | prioridade propriedade > variável de ambiente > padrão |
| `NormalizacaoTest` | e-mail em minúsculas e código em maiúsculas, sem espaços nas pontas e sem depender do idioma do sistema |
| `DadosTest` | payloads das raízes: instantes truncados em milissegundos; ida e volta JSON da investigação com equipe e laudo; observação com os campos do outro tipo nulos; mensagem montada pela `Raiz`; `ChaveDeVersao` (a versão decide, no empate o `atualizadoEm`); entidade desconhecida, `data` ausente e payload sem id recusados |
| `PublicacaoEmSegundoPlanoTest` | envio em ordem numa thread própria, conectando só no primeiro envio; Redis fora do ar sem exceção para quem publica e nova tentativa de conexão no envio seguinte; publicar depois de encerrada |

### desktop

| Classe | O que verifica |
|---|---|
| `RepositorioTest` | inserir (UUID, datas, versão 0, id informado, `UNIQUE`, `NOT NULL`); consultar (`QueryBuilder`); atualizar (versão +1, conflito de versão, inexistente); remover; relação 1:N com `ForeignCollection`; banco recusa chave estrangeira inválida e remoção de pai referenciado; ouvintes (ordem, falha isolada, remoção) |
| `BancoDeDadosTest` | `foreign_keys` ligado; diagnóstico; cache de repositórios; persistência em arquivo com espaço no caminho; transação confirmada, desfeita com exceção original e com exceção verificada; URL inválida; `aposConfirmar` roda na hora fora de transação e, dentro dela, só depois do commit da externa; transação desfeita descarta as ações (a interna desfeita, só as dela); falha de uma ação vai para o log sem impedir as outras |
| `InstantPersisterTest` | formato fixo em UTC; leitura com e sem fração; ordem do texto igual à cronológica |
| `EntidadeBaseTest` | igualdade por classe e id; `toString` |
| `ConversoresTest` | decimal com vírgula ou ponto e recusa de milhar e notação científica; data local de Brasília convertida para UTC e de volta; data inexistente recusada; `Validacao` guarda o primeiro erro de cada campo |
| `ServicosCadastroTest` | regras de cada cadastro (e-mail, faixa de latitude, período e posição do evento, campos por tipo da observação); e-mail repetido vindo do `UNIQUE`, traduzido, com o id de volta a nulo; conflito de versão ao abrir para edição; exclusão bloqueada por referência; chave estrangeira e `CHECK` do banco como última garantia, com o `RESTRICT` chegando como `SQLITE_CONSTRAINT_TRIGGER` |
| `ServicoInvestigacaoTest` | investigação, equipe e laudo criados juntos; regras da equipe; troca de líder num só salvar mantendo os UUIDs e subindo a versão da raiz; índice parcial do líder traduzido; remoção de membro e de laudo; tudo ou nada quando o laudo falha dentro da transação; exclusão em cascata |
| `PublicadorDesktopTest` | cadastro fora de transação publica na hora, com origem BD1 e o estado gravado; investigação com equipe e laudo gera uma mensagem só, com o agregado inteiro; transação desfeita não publica; exclusão publica `DELETE` com a chave de versão do último estado; observação de câmera leva os ids da estação e do evento |
| `AppTest` | arquivo do banco escolhido por `-Dspd.db`, depois `SPD_DB`, depois o padrão (sem abrir a janela) |
| `EsquemaDominioTest` | as 7 tabelas e os índices extras; `inicializar` repetido; tabela filha sem a mãe falha ("no such table"); `NOT NULL`, `UNIQUE` e `CHECK` escritos no `columnDefinition` (e-mail, latitude, período e posição do evento, campos por tipo e URL da observação, confiança e laudo único, participação repetida, segundo LÍDER); `RESTRICT` entre agregados; `CASCADE` da investigação para laudo e participações |
| `FormularioTest` | mensagem ao lado do campo com erro, borda vermelha e dica; erro some ao corrigir; marcar um campo sem limpar os outros; resumo do conteúdo dos campos, usado para saber se há alterações não salvas |
| `ControladorCrudFxTest` | busca sem diferenciar maiúsculas em todas as colunas; contador de resultados; ordenação pelo valor (datas em ordem cronológica, números em ordem numérica, vazios primeiro) |
| `MascarasTest` | decimal com vírgula e sem zeros sobrando; data sem hora ou sem segundos completada; texto inválido ou incompleto mantido; aviso de coordenada fora da faixa e de fim anterior ao início |
| `EventoControllerTest` | filtro de eventos por classificação, situação e período; dia do início no fuso local; período aberto de um lado; evento sem início |
| `EventoControllerFxTest` | carrega o `crud.fxml` real com banco em memória: tabela começa pelos eventos mais recentes e mostra as sete colunas; filtro de situação reduz a tabela; trocar de linha ou clicar em Novo com alterações pergunta antes de descartar, e só uma vez |

### api

| Classe | O que verifica |
|---|---|
| `ServicoCrudTest` | `criar` usa `insert` e descarta versão e datas do cliente; `atualizar` preserva `criadoEm` e respeita a versão enviada; 404 em buscar, atualizar e remover inexistentes; ganchos de integridade (ordem das chamadas; recusa sem gravar nem apagar); com publicador, `remover` lê o último estado antes de apagar e publica o `DELETE` |
| `PublicadorApiTest` | versão 0 vira `CREATE` e as demais `UPDATE`; documento que não é raiz é ignorado; falha no envio não chega a quem gravou |
| `ConfiguracaoPublicacaoTest` | com `spd.publicar=true`, o contexto completo sobe sem Redis e o publicador chega aos serviços |
| `GeradorDeIdTest` | UUID gerado para id nulo, vazio ou em branco; id informado mantido |
| `ControladorCrudTest` | os 5 endpoints; `201` com `Location`; `400` com erros por campo; JSON mal formado; `404`, `409` (versão, id repetido, recurso em uso) e `422` (referência inexistente) em Problem Details |
| `ModeloJsonTest` | JSON do domínio com o Jackson da aplicação: `tipo` escolhe a subclasse da observação; tipo desconhecido recusado; `localizacao` e regras de validação fora do JSON; `laudo` só de leitura |
| `ServicosDominioTest` | integridade nos serviços das cinco raízes com repositórios simulados: remoção recusada enquanto houver referência (409); referência inexistente apontada no campo (422, inclusive `participantes[i].pesquisadorId`); `PUT` da investigação preserva o laudo e os ids da equipe; laudo gravado e removido pela raiz |
| `ControladorPesquisadorTest`, `ControladorEstacaoTest`, `ControladorEventoTest`, `ControladorObservacaoTest`, `ControladorInvestigacaoTest` | consultas próprias de cada raiz e seus filtros; `400` "Parâmetro inválido" para parâmetro desconhecido, número mal escrito, faixa, enumeração, data fora do ISO-8601 e período invertido; regras do corpo (líder único, URL do vídeo, fim depois do início); subrecurso do laudo |
| `ApiApplicationTest` | contexto completo sobe sem MongoDB; OpenAPI lista os endpoints, as consultas próprias e o subrecurso do laudo; Swagger UI publicada |
| `MongoIntegracaoTest` | **MongoDB 8 real**: auditoria e versão; UUID também via `repository.save`; conflito de versão; id repetido não sobrescreve; consulta derivada; ciclo REST completo; `/actuator/health` |
| `ConsultasDominioMongoTest` | **MongoDB 8 real**: cada consulta própria (estação a 9 km dentro e a 11 km fora de um raio de 10 km, janela de tempo, período, campo embutido); laudo pela raiz com a versão subindo; remoções recusadas; fluxo HTTP com `422` e `409` |
| `PublicacaoApiMongoTest` | **MongoDB 8 real**: criar, atualizar e remover publicam `CREATE` (versão 0), `UPDATE` e `DELETE` com a chave; o laudo gravado pelo subrecurso sai junto com a investigação num `UPDATE`; remoção recusada não publica |
| `ModeloDominioMongoTest` | **MongoDB 8 real**: índices criados na partida (únicos, 2dsphere, composto sem duplicata, `participantes.pesquisadorId`); e-mail repetido; GeoJSON em [longitude, latitude]; coleção polimórfica (`_class` e `tipo`) e leitura pelo apelido; ids das partes embutidas; métodos `exists...` |

### integrador

| Classe | O que verifica |
|---|---|
| `RedisListenerServerTest` | mensagem válida processada; inválidas descartadas e contadas; falha no processador isolada; ciclo de vida |
| `IntegracaoRedisTest` | **Redis 8 real**: operação publicada chega intacta; ordem de 20 mensagens preservada; lixo no canal não derruba a assinatura; 0 assinantes sem integrador; `start` duplicado recusado |
| `TransformadoresTest` | cada raiz vai do payload ao documento da API e volta igual, com id, versão e datas da origem; a observação vira a subclasse do tipo e a estação ganha o ponto GeoJSON; gravar no SQLite pelo integrador e reler pelo desktop devolve o mesmo payload |
| `GravadorSqliteTest` | a linha gravada pelo integrador é igual à do desktop (pesquisador; estação com booleano e `Double` anulável; chave estrangeira da câmera) e o desktop continua a numeração da versão; observação antes da estação falha com `FOREIGNKEY` e passa depois; e-mail de outra linha falha com `UNIQUE`; só grava chave igual ou mais nova |
| `GravadorMongoTest` | **MongoDB 8 real**: o BSON gravado pelo integrador é igual ao da API (observação de câmera; investigação com laudo e equipe) e os dois leem a subclasse; ids das partes vêm da origem; e-mail repetido sobe como erro; só grava chave mais nova, e no empate fica o que o MongoDB tem |
| `DestinoSqliteTest` | troca de líder e retirada do laudo numa mensagem só, sem esbarrar no índice parcial de LÍDER; mensagem mais antiga não toca a raiz nem as partes; remoção com chave antiga não remove, com a atual remove em cascata; referência que ainda não chegou é recusada sem gravar nada; `RESTRICT` entre agregados |
| `DestinoMongoTest` | **MongoDB 8 real**: investigação com equipe e laudo embutidos, e a API continua a numeração da versão; observação de câmera lida como `ObservacaoCamera`, com o ponto GeoJSON; chave igual não regrava; remoção só com a chave atual |
| `AplicadorDeOperacoesTest` | o que vem do BD1 vai para o MongoDB e o do BD2 para o SQLite; reaplicar a mesma mensagem não muda nada, e uma mais antiga é descartada; depois do `DELETE`, o tombstone barra a gravação atrasada e cede a uma mais nova; `DELETE` do que o destino não tem só registra o tombstone; mensagens inválidas |
| `IntegradorTest` | chave estrangeira reagendada em 1 s e aplicada quando a referência chega; falha temporária que não se resolve vai para a `crud-dlq` na 8ª tentativa; valor único repetido e mensagem inválida vão direto para a `crud-dlq`; banco ocupado ou fora do ar tenta sem limite; espera de 1, 2, 4, 8, 16, 32 e depois 60 s; aplicação na thread do integrador; tarefa agendada (a reconciliação) roda na thread do integrador e uma exceção não cancela as execuções seguintes; intervalo zero roda uma vez; fila de reprocessamento fora do ar não derruba a varredura, que volta a aplicar quando ela volta |
| `ReconciliadorTest` | chaves iguais não geram operação; o que falta ou está atrasado de um lado vem do outro, e a segunda rodada não acha nada; empate de versão decidido pela data; gravações na ordem das raízes; registro só de um lado com tombstone igual ou mais novo é removido, das filhas para as mães, e com tombstone mais antigo é recriado; entidade que some da origem durante a rodada fica para a próxima; falha de dado fica no relatório sem parar a rodada e volta na seguinte; banco ou Redis fora do ar interrompe a rodada |
| `LeitorSqliteTest` | chave e payload lidos do SQLite iguais aos que o desktop publica nas cinco raízes (investigação com equipe e laudo, pesquisador alterado); registro removido some das chaves |
| `LeitorMongoTest` | chave do documento cru: versão `Integer` ou `Long`, data `Date`, campos ausentes e `_id` `ObjectId` |
| `MainTest` | intervalo da reconciliação: 5 min por padrão, 0 roda só na partida, valor inválido volta ao padrão |
| `PontaAPontaTest` | **Redis 8 e MongoDB 8 reais, SQLite em arquivo**, com a API e o desktop publicando de verdade: gravação no desktop chega à API com a mesma versão e as mesmas datas; criar, alterar e remover pela API chega ao SQLite; nos dois sentidos, nenhum eco no canal; observação que chega antes da estação passa pelo `crud-retry`; e-mail que já existe com outro id vai para a `crud-dlq`; remoção deixa um tombstone de 24 h que barra a gravação atrasada |
| `ReconciliacaoTest` | **MongoDB 8 real, SQLite em arquivo**, gravações feitas sem publicar: as cinco raízes criadas dos dois lados (investigação com equipe e laudo, observações de câmera e visual) chegam ao outro banco, que fica com as mesmas chaves e os mesmos payloads; alterações dos dois lados; remoções com tombstone saem do SQLite das filhas para as mães, sem esbarrar no `RESTRICT`; o mesmo e-mail criado nos dois lados falha nos dois sentidos sem parar a rodada |

## 6.4 Resultado atual

Atualize esta tabela a cada entrega com a saída de `.\mvnw.cmd verify` e os relatórios do
JaCoCo.

Etapa 2 com a reconciliação (#38), 2026-12-07, PR #47, Windows 11, JDK 21, Docker 29, sem nenhum
aviso de compilação nem do JavaDoc agregado:

| Módulo | Testes | Falhas | Pulados | Cobertura de linhas | Cobertura de ramos |
|---|---|---|---|---|---|
| comum | 45 | 0 | 0 | 73% | 81% |
| desktop | 89 | 0 | 0 | 49% | 52% |
| api | 115 | 0 | 0 | 85% | 73% |
| integrador | 69 | 0 | 0 | 90% | 85% |
| **Total** | **318** | **0** | **0** | | |

No integrador, por pacote: `transformacao` 100%, `destino` 98% e o pacote raiz 83%.

**Ensaio da reconciliação (2026-12-07).** API e integrador pelo `executar.ps1`, com a
reconciliação a cada 1 min (`SPD_RECONCILIACAO_MINUTOS=1`), sobre os bancos do ensaio:

- com o integrador parado, 4 cadastros pela API (pesquisador, estação, evento e observação de
  câmera) e 4 pelo desktop (dois pesquisadores, um deles alterado, um evento e uma investigação
  com equipe e laudo). Na partida, a rodada aplicou os 8 no outro banco, achou 19 registros
  iguais e deixou as cinco contagens iguais. A investigação chegou à API com os 2 participantes
  e o laudo;
- com o Redis parado, uma alteração e um cadastro pela API. A rodada que caiu durante a queda
  parou em 5 s ("Reconciliação interrompida"); a seguinte, com o Redis de volta, aplicou os 2
  no SQLite;
- o roteiro de criar, alterar e remover pela API, com os erros `409`, rodou de novo sem falhas;
  a rodada seguinte achou os dois bancos iguais (35 registros), e as filas `crud-retry` e
  `crud-dlq` ficaram vazias. O integrador partiu sem o aviso de `logback.xml` duplicado.

Etapa 2, 2026-12-05, commit `7d395b2` (a etapa 2 reaplicada sobre a `main` da etapa 1), extraído
com `git archive` numa pasta nova, Windows 11, JDK 21, Docker 29, sem nenhum aviso de compilação:

| Módulo | Testes | Falhas | Pulados | Cobertura de linhas | Cobertura de ramos |
|---|---|---|---|---|---|
| comum | 45 | 0 | 0 | 73% | 81% |
| desktop | 89 | 0 | 0 | 49% | 52% |
| api | 115 | 0 | 0 | 85% | 73% |
| integrador | 48 | 0 | 0 | 87% | 68% |
| **Total** | **297** | **0** | **0** | | |

Por pacote: no desktop, `persistencia` 94%, `integracao` 95%, `servico` 86%, `modelo` 73% e
`controller` 0%; no integrador, `transformacao` 100%, `destino` 95% e o pacote raiz 77%.

**Ensaio manual da integração (2026-12-04).** Desktop, API e integrador rodando juntos pelo
`executar.ps1`, com um arquivo SQLite e um banco MongoDB separados só para o ensaio:

- um roteiro de 31 chamadas à API (cadastros nas cinco raízes, uma edição, o laudo pelo
  subrecurso, as consultas próprias e os erros `400`, `409` e `422`) publicou 9 mensagens, uma
  por gravação, e deixou os dois bancos com as mesmas contagens. Os erros não publicaram nada,
  e as filas `crud-retry` e `crud-dlq` terminaram vazias. Numa segunda rodada, de 40 chamadas,
  as remoções feitas na API também chegaram ao SQLite;
- pela janela do desktop, uma investigação com líder, analista e laudo chegou à API como um
  único `CREATE`, com a mesma versão e o mesmo `atualizadoEm`;
- com o Redis parado no meio do ensaio, a API continuou respondendo e avisou no log que a
  operação não foi publicada. A API e o integrador se reconectaram sozinhos quando o Redis
  voltou. As gravações feitas durante a queda não chegaram ao outro banco, como descrito na
  [D17](decisoes.md#d17-publicação-depois-do-commit-sem-travar-quem-grava); a reconciliação,
  de 07/12, passou a recuperá-las.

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

O que fica sem cobertura na etapa 2, e por quê. O JaCoCo mede cada módulo separadamente: uma
classe exercitada pelos testes de outro módulo aparece como não coberta no seu.

- **comum:** `RedisPublisher` é exercitado pelo `IntegracaoRedisTest` e pelo `PontaAPontaTest`,
  no módulo `integrador`, e as enumerações do domínio (pacote `dominio`) são usadas pelos testes
  do desktop e da API.
- **desktop:** as telas (`App`, `Launcher` e o pacote `controller`) dependem do toolkit gráfico
  do JavaFX e, nesta etapa, não tinham teste automatizado (hoje o `Formulario`, a base das abas
  e a aba de eventos têm; veja a tabela do desktop em 6.3). Elas só leem o formulário e chamam os serviços; as
  regras, a tradução de erros e a transação do agregado estão nos serviços, que têm 86% de
  cobertura. As telas foram conferidas abrindo o aplicativo com dados de exemplo: listagem
  de cada aba, erro de validação e e-mail repetido em Pesquisadores, edição de estação, troca de
  líder com alteração do laudo e observação de câmera nova. No ensaio da etapa 2, também a
  publicação de uma investigação feita pela janela.
- **api:** o que falta está em `ApiApplication.main`, nos getters e setters do modelo e em
  `DadosDaApi` (pacote `integracao`, 69%): os testes da API publicam pesquisadores, eventos e
  investigações; a conversão das cinco raízes é conferida pelo `TransformadoresTest`, no
  integrador.
- **integrador:** o que falta está quase todo em `Main`, que só lê a configuração e monta as
  peças; ela rodou no ensaio manual.
