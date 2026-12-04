# 2. Plano

## 2.1 Objetivo geral

Desenvolver o **AstroTrace**, um sistema de registro e investigação de meteoros, bólidos e
reentradas de detritos espaciais. Ele tem três partes:

- uma aplicação desktop para a curadoria no laboratório;
- uma API RESTful que recebe as observações de estações de câmera e de cidadãos;
- um integrador de entidades, que mantém sincronizados entre um banco relacional (SQLite) e
  um banco de documentos (MongoDB) os pesquisadores, as estações, os eventos, as observações e
  as investigações, com seus participantes e laudos.

## 2.2 Objetivos específicos

Objetivos técnicos, que valem para qualquer tema:

1. Implementar uma aplicação desktop no padrão **MVC** com JavaFX, com CRUD das entidades
   persistido em SQLite por meio do **ORM ORMLite**.
2. Implementar uma **API RESTful** com Spring Boot, com CRUD das mesmas entidades persistido
   em MongoDB por meio do **ODM Spring Data MongoDB**.
3. Representar relações **1:1, 1:N e N:M** nos dois modelos: com chaves estrangeiras e tabela
   de associação no relacional; com documentos embutidos ou referências no MongoDB.
4. Definir um **contrato de mensagem** único (`CrudOperation`, em JSON) para as operações de
   escrita, compartilhado pelos três sistemas.
5. Implementar o **integrador** com Redis Pub/Sub e Lettuce: publicação das operações e
   assinatura do canal *(etapa 1)*; conversão e aplicação no banco de destino *(etapa 2)*.
6. Garantir a **mesma identidade** da entidade nos dois bancos (UUID) e detectar alterações
   concorrentes com **controle de versão otimista**.
7. Cobrir o código com **testes JUnit**: testes de unidade sem infraestrutura e testes de
   integração com bancos reais em contêineres (Testcontainers).
8. Documentar a arquitetura em **UML** e o código com **JavaDoc** e Markdown.

Objetivos funcionais do AstroTrace. Cada cadastro existe nos dois lados: uma aba no desktop e
os cinco endpoints de CRUD na API. A tabela mostra a consulta própria de cada entidade.

| # | Objetivo | Regras principais | Consulta própria na API |
|---|---|---|---|
| F1 | Cadastrar **pesquisadores** | e-mail único, guardado em minúsculas; não excluir quem participa de uma investigação | `GET /api/pesquisadores?instituicao=` |
| F2 | Cadastrar **estações** de câmera | código único, em maiúsculas; latitude e longitude válidas; não excluir estação com observações | `GET /api/estacoes/proximas?lat&lon&raioKm` |
| F3 | Registrar **observações** visuais e de câmera | cada tipo com seus campos; vídeo só por http ou https; do observador, só um apelido público | `GET /api/observacoes/proximas?lat&lon&raioKm&de&ate`: relatos próximos no espaço e no tempo, candidatos ao mesmo evento |
| F4 | Agrupar observações em **eventos** | código digitado e único (`AT-2026-0001`); fim não antes do início; não excluir evento com observações ou investigações | `GET /api/eventos?status&de&ate` |
| F5 | Conduzir **investigações** com uma equipe | evento e pesquisadores precisam existir; exatamente um líder | `GET /api/investigacoes?pesquisadorId=` |
| F6 | Emitir o **laudo** de uma investigação | no máximo um por investigação; confiança entre 0 e 1 | subrecurso `GET`, `PUT` e `DELETE` em `/api/investigacoes/{id}/laudo` |
| F7 | Manter os dois bancos coerentes *(etapa 2)* | uma gravação feita em um lado aparece no outro, sem laço e sem sobrescrever uma alteração mais nova | — |

Na API, uma referência a um registro inexistente devolve 422. Excluir um registro que ainda é
referenciado devolve 409. No desktop, as mesmas regras vêm das restrições do SQLite e da
validação das telas.

## 2.3 Tecnologias e ferramentas

| Camada | Tecnologia | Versão | Uso no projeto |
|---|---|---|---|
| Linguagem | Java | 17 | versão mínima, a mesma do tutorial do integrador |
| Build | Maven (Wrapper) | 3.10 | build multimódulo; não exige Maven instalado |
| Interface desktop | JavaFX | 21 (LTS) | telas em FXML, padrão MVC |
| ORM | ORMLite | 6.1 | mapeamento das entidades por anotações, DAOs, transações |
| Banco relacional | SQLite (sqlite-jdbc) | 3.53 | banco embutido da aplicação desktop (BD1) |
| Framework web | Spring Boot | 4.2 | API REST, validação, Actuator |
| ODM | Spring Data MongoDB | 5.2 | repositórios, auditoria, `@Version` |
| Banco de documentos | MongoDB | 8 | banco da API (BD2) |
| Documentação da API | springdoc-openapi | 3.2 | OpenAPI 3 e Swagger UI |
| Mensageria | Redis | 8 | canal Pub/Sub `crud-channel` |
| Cliente Redis | Lettuce | 7.8 | publicação e assinatura |
| JSON | Gson | 2.14 | serialização do contrato de mensagem |
| Testes | JUnit Jupiter | 6.1 | testes de unidade e integração |
| Asserções e dublês | AssertJ, Mockito | 3.27, 5.24 | asserções legíveis; repositório simulado |
| Testes de integração | Testcontainers | 2.0 | MongoDB e Redis reais em Docker durante os testes |
| Cobertura | JaCoCo | 0.8.16 | relatório de cobertura por módulo |
| Diagramas | PlantUML | 1.2026 | diagramas UML versionados como texto |
| Contêineres | Docker / Docker Compose | — | MongoDB e Redis para desenvolvimento |
| Integração contínua | GitHub Actions | — | `mvnw verify` em todo push e pull request |
| Gestão | GitHub Issues e Projects | — | tarefas, responsáveis, prazos |

As versões das bibliotecas ficam em um só lugar, o [`pom.xml`](../pom.xml) da raiz. Lettuce,
Gson, MongoDB, sqlite-jdbc, JUnit, Mockito e Testcontainers seguem o BOM do Spring Boot, para
que os quatro módulos usem as mesmas versões.
