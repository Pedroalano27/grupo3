# 2. Plano

## 2.1 Objetivo geral

**[TEMA]** Desenvolver um sistema de *(domínio)* composto por uma aplicação desktop, uma API
RESTful e um integrador de entidades, que mantém os dados de *(entidades principais)*
sincronizados entre um banco relacional (SQLite) e um banco de documentos (MongoDB).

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

**[TEMA]** Acrescentar os objetivos funcionais (cadastros, consultas, relatórios do domínio).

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
