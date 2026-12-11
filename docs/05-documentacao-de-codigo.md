# 5. Documentação de código

## 5.1 Instalar, executar e testar

O passo a passo completo está no [README](../README.md). Resumo:

| Passo | Comando |
|---|---|
| Pré-requisitos | JDK 17+, Docker (opcional para os testes, necessário para rodar API e integrador) |
| Compilar e testar tudo | `.\mvnw.cmd verify` |
| Subir MongoDB e Redis | `docker compose up -d` |
| Rodar a aplicação desktop | `.\executar.ps1 desktop` |
| Rodar a API | `.\executar.ps1 api` e abrir `http://localhost:8080/swagger-ui.html` |
| Rodar o integrador | `.\executar.ps1 integrador` (com o desktop e a API abertos, replica as gravações entre os dois bancos) |

## 5.2 Organização do código

| Módulo | Pacote | Conteúdo |
|---|---|---|
| comum | `br.ufg.inf.spd.comum.mensagem` | `CrudOperation`, `OperationType`, `Source`, `CrudOperationCodec` |
| comum | `br.ufg.inf.spd.comum.dados` | payload de cada raiz no campo `data` (`PesquisadorDados`, `EstacaoDados`, `EventoDados`, `ObservacaoDados` e `InvestigacaoDados` com `ParticipanteDados` e `LaudoDados`); `Raiz` liga o nome da entidade ao payload; `ChaveDeVersao` compara duas gravações pela versão e, no empate, pelo `atualizadoEm` |
| comum | `br.ufg.inf.spd.comum.redis` | `RedisConfig`, `Publisher`, `RedisPublisher` (conexão com timeout curto) e `PublicacaoEmSegundoPlano` (envia numa thread própria, conecta no primeiro uso e, com o Redis fora, perde a operação com um aviso no log) |
| comum | `br.ufg.inf.spd.comum.dominio` | enumerações do domínio, usadas pelos dois lados (`ClassificacaoEvento`, `TipoObservacao`, `PapelNaInvestigacao` e outras) e `Normalizacao` (e-mail em minúsculas, códigos em maiúsculas) |
| desktop | `br.ufg.inf.spd.desktop` | `App` (JavaFX), `Launcher` |
| desktop | `...desktop.controller` | controllers do FXML (C do MVC) |
| desktop | `...desktop.modelo` | entidades do domínio (M do MVC): `Pesquisador`, `Estacao`, `Evento`, `Observacao` (os dois tipos numa tabela só), `Investigacao`, `Participacao` e `Laudo`. `EsquemaDominio` cria as tabelas na ordem das dependências e os índices extras |
| desktop | `...desktop.persistencia` | `BancoDeDados` (com `emTransacao` e `aposConfirmar`, que adia uma ação para depois do commit), `EntidadeBase`, `Repositorio<T>`, `OuvintePersistencia`, `InstantPersister` e as exceções de persistência |
| desktop | `...desktop.servico` | serviços de cadastro de cada raiz (regras e validação por campo), `ServicoInvestigacao` (o agregado numa transação), `TradutorDeErros` (erros do SQLite em mensagens para a tela) e `Conversores` |
| desktop | `...desktop.integracao` | `PublicadorDesktop` (ouve as gravações das cinco raízes e publica depois do commit, com origem BD1) e `DadosDoDesktop` (entidade → payload) |
| desktop | `resources/.../view` | telas FXML (V do MVC) |
| api | `br.ufg.inf.spd.api.config` | `ConfiguracaoMongo` (auditoria) e `ConfiguracaoPublicacao` (publicação no Redis, desligada com `spd.publicar=false`) |
| api | `...api.modelo` | documentos do domínio: `Pesquisador`, `Estacao`, `Evento`, `Observacao` com as subclasses `ObservacaoVisual` e `ObservacaoCamera`, e `Investigacao` com `Participante` e `Laudo` embutidos. `Geo` monta os pontos GeoJSON |
| api | `...api.repositorio` | repositórios Spring Data das cinco raízes, com os métodos `existsBy...` usados na integridade referencial |
| api | `...api.persistencia` | `DocumentoBase`, `GeradorDeId` (preenche os ids da raiz e das partes embutidas), `AgregadoComPartes` |
| api | `...api.servico` | `ServicoCrud<T>` (que publica o `DELETE` com o último estado), o serviço de cada raiz com a integridade referencial e as exceções de domínio (recurso inexistente, em uso, referência inexistente) |
| api | `...api.web` | `ControladorCrud<T>`, o controlador de cada raiz com a consulta própria, `Filtros` e `TratadorDeErros` |
| api | `...api.integracao` | `PublicadorApi` (publica cada gravação das raízes pelo `AfterSaveEvent`, com origem BD2) e `DadosDaApi` (documento → payload) |
| integrador | `br.ufg.inf.spd.integrador` | `Main` (monta tudo), `RedisListenerServer` (assina o canal e valida), `Integrador` (thread única, reprocessamento e `crud-dlq`), `AplicadorDeOperacoes` (direção, versão e tombstone), `Reconciliador` (compara os dois bancos e reaplica o que ficou para trás), `ClassificadorDeFalhas`, `ReprocessamentoRedis` e `TombstonesRedis` |
| integrador | `...integrador.transformacao` | um `Transformador` por raiz: payload → entidade ORMLite do desktop e payload → documento da API, e de volta |
| integrador | `...integrador.destino` | `DestinoSqlite` e `DestinoMongo` (gravação condicional pela versão, com o agregado da Investigação), `GravadorSqlite` e `GravadorMongo` (gravam com a versão e as datas da origem, pelos mapeamentos de cada lado), `LeitorSqlite` e `LeitorMongo` (chaves de versão e payloads, para a reconciliação) e `FabricaMongo` |

Cada raiz tem o serviço e o controlador na API e uma aba no desktop, nesses mesmos pacotes. A
forma de cada relação nos dois bancos está na
[Seção 4.4](04-modelagem.md#44-diagrama-de-classes-do-domínio) e em [decisoes.md](decisoes.md);
o caminho de uma operação de um banco ao outro, na
[Seção 4.2](04-modelagem.md#42-integração-diagrama-de-sequência).

## 5.3 JavaDoc

Toda classe e todo método público têm JavaDoc em português, com `@param`, `@return` e
`@throws`, e exemplos de uso em `{@code ...}` nas classes que os outros membros vão estender.
Os `package-info.java` explicam o papel de cada pacote. O de
`desktop.persistencia`, por exemplo, mostra como mapear 1:1, 1:N e N:M com ORMLite.

Gerar o JavaDoc de todos os módulos em uma única página:

```powershell
.\mvnw.cmd -q install -DskipTests
.\mvnw.cmd javadoc:aggregate
# abre target/reports/apidocs/index.html
```

O plugin roda com `doclint` ligado (exceto o aviso de comentário ausente), então referências
quebradas e HTML inválido no JavaDoc fazem a geração falhar. O CI executa essa geração a cada
push e pull request, e o resultado fica disponível como artefato `javadoc` da execução.

## 5.4 API REST

A API se documenta sozinha com OpenAPI 3:

- `http://localhost:8080/swagger-ui.html`: lista os endpoints e permite testá-los no navegador;
- `http://localhost:8080/v3/api-docs`: especificação em JSON, que pode ir como anexo do relatório.

Todos os erros seguem o formato **Problem Details** (RFC 9457):

```json
{
  "type": "about:blank",
  "title": "Conflito de versão",
  "status": 409,
  "detail": "O recurso foi alterado por outra requisição. Leia de novo e reenvie com a versão atual.",
  "instance": "/api/pesquisadores/3f2a8c1e-..."
}
```

| Situação | Status | `title` |
|---|---|---|
| id inexistente | 404 | Recurso não encontrado |
| campos inválidos (Bean Validation) | 400 | Dados inválidos (com o mapa `erros` por campo) |
| JSON mal formado | 400 | Bad Request |
| filtro de consulta inválido (`raioKm=abc`, `de` depois de `ate`, status desconhecido) | 400 | Parâmetro inválido (com a propriedade `parametro`) |
| `versao` desatualizada no `PUT` | 409 | Conflito de versão |
| id, e-mail ou código repetido | 409 | Recurso já existe |
| exclusão de registro ainda referenciado | 409 | Recurso em uso |
| referência a um registro que não existe | 422 | Referência inválida |

Além do CRUD (`GET/POST /api/<recurso>` e `GET/PUT/DELETE /api/<recurso>/{id}`), cada raiz tem
uma consulta própria:

| Endpoint | O que devolve |
|---|---|
| `GET /api/pesquisadores?instituicao=` | pesquisadores da instituição, por nome |
| `GET /api/estacoes/proximas?lat&lon&raioKm` | estações dentro do raio (até 2000 km), da mais próxima para a mais distante |
| `GET /api/eventos?status&de&ate` | eventos filtrados por situação e período, do mais recente para o mais antigo |
| `GET /api/observacoes/proximas?lat&lon&raioKm&de&ate` | relatos próximos no espaço e no tempo, candidatos ao mesmo evento |
| `GET /api/investigacoes?pesquisadorId=` | investigações de que o pesquisador participa |
| `GET/PUT/DELETE /api/investigacoes/{id}/laudo` | o laudo da investigação, gravado pela raiz |

## 5.5 Markdown e diagramas

A documentação fica em `docs/`, em Markdown, versionada junto com o código. Os diagramas são
PlantUML (texto), o que permite revisá-los em pull requests como qualquer outro arquivo. Ver
[docs/README.md](README.md).
