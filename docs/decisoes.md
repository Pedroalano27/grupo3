# Decisões de projeto

Registro curto das decisões que afetam mais de um módulo: o que foi decidido, por quê e o
que custa.

## D1. UUID como identificador nos dois bancos

**Decisão.** Toda entidade tem `id` texto com um UUID, gerado pela aplicação. É a chave
primária no SQLite e o `_id` no MongoDB.

**Por quê.** Com chaves geradas pelos bancos (autoincremento no SQLite, `ObjectId` no MongoDB),
a mesma entidade teria dois ids, e o integrador precisaria de uma tabela de correspondência,
consultada em toda mensagem. Com UUID, quem cria a entidade já define a identidade dela nos
dois lados, e uma operação vinda de qualquer banco é aplicada direto no outro.

**Custo.** Chave de 36 caracteres em vez de um inteiro: índices maiores, irrelevante neste
volume de dados.

**Onde.** `EntidadeBase` (gerado no `Repositorio.inserir`), `DocumentoBase` e `GeradorDeId`.

## D2. `entityId` no contrato de mensagem

**Decisão.** A `CrudOperation` do tutorial ganhou o campo `entityId`.

**Por quê.** Em um `DELETE` não há estado da entidade para enviar em `data`, mas o integrador
precisa saber qual documento remover. Com o id fora de `data`, o integrador também roteia e
registra a mensagem sem desserializar a entidade.

## D3. Controle de versão otimista nos dois bancos

**Decisão.** Campo `versao` em toda entidade: `version = true` no ORMLite e `@Version` no
Spring Data. Começa em 0 e cada gravação só é aceita se a versão enviada for a atual.

**Por quê.** Sem isso, duas edições simultâneas da mesma entidade resultam em "a última
gravação vence" sem aviso. Com versão, a segunda gravação é recusada
(`ConflitoDeVersaoException` no desktop, HTTP 409 na API) e o usuário recarrega os dados. A
versão também vai servir ao integrador na etapa 2, para descartar operações antigas que
chegarem fora de ordem.

## D4. Datas em `Instant` UTC com precisão de milissegundos

**Decisão.** `criadoEm` e `atualizadoEm` são `Instant`, truncados em milissegundos. No SQLite
são gravados como texto ISO-8601 de largura fixa (`InstantPersister`); no MongoDB, como `Date`.

**Por quê.** O ORMLite 6.1 não suporta `java.time`. Texto ISO de largura fixa é legível, ordena
corretamente com `ORDER BY` e converte direto para o `Date` do BSON, que tem precisão de
milissegundos. Truncar os dois lados garante que a mesma data seja igual nos dois bancos.

## D5. Módulo `comum` com o contrato

**Decisão.** `CrudOperation`, o codec JSON e o publicador ficam em um módulo próprio, do qual
os outros três dependem.

**Por quê.** Se cada sistema tivesse sua cópia da classe de mensagem, uma mudança de campo em
um deles quebraria a integração só em tempo de execução. Com um módulo único, a mudança quebra
a compilação, e os testes do codec valem para todos.

## D6. Avisos de gravação por ouvintes (`OuvintePersistencia`)

**Decisão.** O `Repositorio` do desktop avisa ouvintes registrados depois de cada gravação, em
vez de publicar no Redis diretamente.

**Por quê.** Mantém o ORM sem dependência do Redis e testável com um banco em memória. A
publicação vira um ouvinte, ligado na etapa 2. Exceções de ouvintes são registradas no log e
não desfazem a gravação, já confirmada no banco.

**Limitação conhecida.** Dentro de `BancoDeDados.emTransacao`, o aviso sai antes do commit. Se
a transação for desfeita, a mensagem já terá sido publicada. Tratar na etapa 2: acumular os
avisos e publicá-los só depois do commit. O agregado da investigação (D8), gravado numa
transação, é o primeiro caso.

## D7. Testes de integração com Testcontainers

**Decisão.** Os testes que precisam de MongoDB ou Redis sobem contêineres próprios durante o
teste, com `@Testcontainers(disabledWithoutDocker = true)`.

**Por quê.** O teste não depende de um banco já instalado e configurado em cada máquina, nem
de dados deixados por execuções anteriores. Sem Docker, esses testes são pulados em vez de
falhar, e o CI do GitHub, que tem Docker, sempre os executa.

## D8. Investigação como agregado, com participantes e laudo

**Decisão.** A investigação é a raiz de um agregado com as participações (N:M com
pesquisador, papel LÍDER ou ANALISTA) e o laudo (1:1).

- **No SQLite**, são três tabelas. `participacao` e `laudo` apontam para `investigacao` com
  `ON DELETE CASCADE`.
- **No MongoDB**, `participantes` e `laudo` ficam embutidos no documento de `investigacoes`.
- **Na sincronização (etapa 2)**, só a raiz vira mensagem, com as partes dentro de `data`.

**Por quê.** Laudo e participações não existem sem a investigação e são lidos junto com ela.
Embutidos, são gravados de uma vez, num documento só. Mandando só a raiz, nenhuma mensagem de
uma parte chega antes da investigação a que pertence.

**Já no modelo de domínio.**

- Cada parte guarda o UUID da sua linha no SQLite (`laudo.id`, `participantes[].id`), para o
  integrador não criar linhas novas a cada mensagem. No BSON esse campo se chama `_id`, como
  na raiz. O `GeradorDeId` completa os ids em branco (`AgregadoComPartes`).
- O laudo é somente leitura no JSON de `/api/investigacoes`.
- No SQLite, um índice único parcial garante no máximo um LÍDER por investigação, e apagar a
  investigação apaga em cascata o laudo e as participações.

**Como ficou na etapa 1.**

- O subrecurso `GET/PUT/DELETE /api/investigacoes/{id}/laudo` lê a investigação, troca o laudo
  e chama `save()`, então a alteração passa pela versão e pela auditoria da raiz. O `PUT` da
  investigação preserva o laudo e reaproveita o id de cada participante pelo `pesquisadorId`.
- A regra "exatamente um LÍDER, sem pesquisador repetido": na API, no próprio modelo
  (`@AssertTrue` em `Investigacao`, verificado pelo Bean Validation, com erro 400 no campo
  `liderUnico`); no desktop, no `ServicoInvestigacao`, antes de gravar. O índice parcial do
  SQLite continua como última garantia.
- No desktop, o `ServicoInvestigacao` grava raiz, equipe e laudo numa única transação e sempre
  atualiza a raiz, o que sobe a versão. A equipe é sincronizada por diferença e o líder antigo
  é rebaixado antes de o novo ser promovido; na ordem inversa, o índice parcial recusaria.
- Fica para a etapa 2: publicar essas gravações só depois do commit, como pede D6.

**Custo.** O integrador precisa de um transformador entre linhas e documento.

**Atenção na etapa 2.** Como `laudo` é somente leitura no JSON, desserializar o `data` de uma
mensagem como `Investigacao` descarta o laudo. O integrador precisa tratar isso de propósito.

## D9. Observação polimórfica: tabela única no SQLite, coleção polimórfica no MongoDB

**Decisão.**

- **No SQLite**, a tabela única `observacao` tem o discriminador `tipo` e as colunas dos dois
  tipos, anuláveis. Um `CHECK` na coluna `tipo` obriga cada tipo a preencher só as suas
  colunas.
- **No MongoDB**, a coleção única `observacoes` guarda as subclasses `ObservacaoVisual` e
  `ObservacaoCamera`.
  - `_class` recebe um apelido curto, com `@TypeAlias`.
  - O JSON traz o campo `tipo`, com `@JsonTypeInfo` e `EXISTING_PROPERTY`.
  - Um índice composto `{localizacao: "2dsphere", ocorridaEm: 1}` atende às buscas por raio e
    período.

**Por quê.**

- A consulta "relatos perto deste ponto, nesta janela de tempo" precisa dos dois tipos juntos,
  e uma coleção só permite um único índice para isso.
- O ORMLite não mapeia herança, por isso a tabela única com discriminador.
- O apelido curto não quebra os documentos gravados se a classe Java mudar de pacote.

**Custo.**

- No SQLite: colunas vazias e um `CHECK` longo.
- O ORMLite devolve sempre `Observacao`, com `isVisual()` e `isCamera()`, e não subclasses.

**GeoJSON.** `new GeoJsonPoint(longitude, latitude)`: a ordem é [longitude, latitude],
conferida no teste com MongoDB real.

## D10. Integridade referencial: no banco no SQLite, nos serviços no MongoDB

**Decisão.**

**No SQLite**, as regras ficam no próprio banco:

- chaves estrangeiras com `RESTRICT` entre agregados e `CASCADE` dentro do agregado;
- `CHECK` e `UNIQUE`.

Dois cuidados com o ORMLite:

- Quando há `columnDefinition`, ele substitui o tipo e as opções da coluna (`canBeNull`,
  `unique` e `width` são ignorados). Por isso `NOT NULL`, `UNIQUE`, `CHECK` e `REFERENCES` vão
  dentro do `columnDefinition`, sem o nome da coluna.
- O SQLite aceita criar uma tabela com `REFERENCES` para uma tabela que ainda não existe, mas
  recusa gravar nela ("no such table"). O `EsquemaDominio.inicializar` cria as tabelas na
  ordem das dependências, e também os índices que as anotações não expressam: os únicos de
  `participacao` e os das chaves estrangeiras, que o SQLite não cria sozinho.

**No MongoDB**, que não confere referências, quem confere é o `ServicoCrud`, com três ganchos:

- `validarReferencias`, antes de gravar: lança `ReferenciaInexistenteException`, e a API
  responde 422;
- `prepararAtualizacao`, para preservar o que o cliente não envia (por exemplo, o laudo);
- `verificarRemocao`: lança `RecursoEmUsoException`, e a API responde 409.

As verificações usam os métodos `existsBy...` dos repositórios.

**Por quê.** O usuário vê a mesma regra nos dois sistemas: não se apaga o que está em uso e não
se aponta para o que não existe.

**Custo.** Na API, a verificação e a gravação não são atômicas: outra requisição pode apagar a
referência entre as duas. Aceitável no volume deste trabalho.

**Índices.** O MongoDB cria os índices na partida (`spring.data.mongodb.auto-index-creation`).
O `ApiApplicationTest`, que sobe sem MongoDB, desliga essa opção.

## D11. Regras de domínio comuns aos dois lados e dados pessoais

**Decisão.**

- **Normalização no setter** (`comum.dominio.Normalizacao`): e-mail em minúsculas e códigos em
  maiúsculas, com `Locale.ROOT`. Assim o índice único vale sem diferença de caixa, nos dois
  bancos.
- **Código do evento** (por exemplo, `AT-2026-0001`): digitado pelo usuário e único. Não é
  gerado, porque duas sequências, uma em cada sistema, produziriam o mesmo código para eventos
  diferentes.
- **Enumerações** no módulo `comum`, gravadas como texto. Os dois bancos aceitam os mesmos
  valores.
- **Dados pessoais (LGPD).**
  - A observação visual guarda só um apelido público do observador, sem nome, e-mail ou
    telefone (minimização).
  - O pesquisador tem e-mail institucional, necessário ao cadastro.
- **`urlVideo` só com `http://` ou `https://`**: `CHECK` no SQLite e `@Pattern` na API. A tela
  nunca abre um endereço `javascript:` ou um caminho local.
