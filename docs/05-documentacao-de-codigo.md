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
| Rodar o integrador | `.\executar.ps1 integrador` |

## 5.2 Organização do código

| Módulo | Pacote | Conteúdo |
|---|---|---|
| comum | `br.ufg.inf.spd.comum.mensagem` | `CrudOperation`, `OperationType`, `Source`, `CrudOperationCodec` |
| comum | `br.ufg.inf.spd.comum.redis` | `RedisConfig`, `Publisher`, `RedisPublisher` |
| desktop | `br.ufg.inf.spd.desktop` | `App` (JavaFX), `Launcher` |
| desktop | `...desktop.controller` | controllers do FXML (C do MVC) |
| desktop | `...desktop.modelo` | entidades do domínio (M do MVC) **[TEMA]** |
| desktop | `...desktop.persistencia` | `BancoDeDados`, `EntidadeBase`, `Repositorio<T>`, `InstantPersister` |
| desktop | `resources/.../view` | telas FXML (V do MVC) |
| api | `br.ufg.inf.spd.api.config` | configuração do MongoDB (auditoria) |
| api | `...api.persistencia` | `DocumentoBase`, `GeradorDeId` |
| api | `...api.servico` | `ServicoCrud<T>` |
| api | `...api.web` | `ControladorCrud<T>`, `TratadorDeErros` |
| api | `...api.modelo` | documentos do domínio **[TEMA]** |
| integrador | `br.ufg.inf.spd.integrador` | `RedisListenerServer`, `ProcessadorDeOperacao`, `Main` |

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
  "instance": "/api/imoveis/3f2a8c1e-..."
}
```

| Situação | Status | `title` |
|---|---|---|
| id inexistente | 404 | Recurso não encontrado |
| campos inválidos (Bean Validation) | 400 | Dados inválidos (com o mapa `erros` por campo) |
| JSON mal formado | 400 | Bad Request |
| id repetido no `POST` | 409 | Recurso já existe |
| `versao` desatualizada no `PUT` | 409 | Conflito de versão |

## 5.5 Markdown e diagramas

A documentação fica em `docs/`, em Markdown, versionada junto com o código. Os diagramas são
PlantUML (texto), o que permite revisá-los em pull requests como qualquer outro arquivo. Ver
[docs/README.md](README.md).
