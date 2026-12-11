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
versão também serve ao integrador para descartar operações antigas que chegam fora de ordem
(D14).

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
publicação é um ouvinte (`PublicadorDesktop`). Exceções de ouvintes são registradas no log e
não desfazem a gravação, já confirmada no banco.

**Cuidado com transações.** Dentro de `BancoDeDados.emTransacao`, o aviso sai antes do commit.
Por isso o ouvinte não publica na hora: agenda a publicação com `BancoDeDados.aposConfirmar`,
que só a executa depois do commit e a descarta se a transação for desfeita (D17).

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

## D12. Payload plano por raiz no campo `data`

**Decisão.** O `data` da mensagem leva um registro (`record`) do pacote `comum.dados`, um por
raiz: `PesquisadorDados`, `EstacaoDados`, `EventoDados`, `ObservacaoDados` e
`InvestigacaoDados`. Todos têm `id`, `versao`, `criadoEm` e `atualizadoEm`; as referências vão
como ids, e a investigação vai inteira, com `participantes` e `laudo`. O desktop monta o
payload com `DadosDoDesktop`, a API com `DadosDaApi`.

**Por quê.** Nenhum dos dois modelos serve como formato de troca:

- o JSON da API tem campos só de leitura (`criadoEm`, `atualizadoEm`, `laudo`) e uma classe
  abstrata (`Observacao`);
- a entidade do desktop guarda objetos referenciados, e a raiz não carrega as partes do
  agregado.

Um registro no `comum` é o contrato: se um lado muda um campo, o outro deixa de compilar.

**Custo.** Cada campo novo de uma raiz passa por três lugares: o registro, o `DadosDo...` de
cada lado e o transformador do integrador. O teste de ida e volta (`TransformadoresTest`)
aponta o que faltou.

## D13. O integrador grava direto, com os mapeamentos de cada lado

**Decisão.** O integrador depende dos módulos `desktop` (sem JavaFX) e `api` e grava com as
mesmas classes mapeadas:

- **SQLite:** os DAOs do ORMLite (`GravadorSqlite`), sem o `Repositorio`;
- **MongoDB:** um `MongoTemplate` próprio, com o mapeamento da API (`FabricaMongo`), sem o
  contexto Spring da API.

Os `Transformador`es, um por raiz, convertem o payload na entidade de cada lado. Na Estação e
na Observação, o `GeoJsonPoint` é recalculado.

**Por quê.** Com as mesmas classes, o documento que o integrador grava é igual ao que a API
grava: mesmos nomes de campo, `_class`, `tipo` e GeoJSON (o `GravadorMongoTest` confere). E,
como a gravação não passa pelo `Repositorio` nem pelo contexto da API, nenhum publicador é
avisado: o integrador **nunca publica**, e a mensagem não volta ao canal (**sem eco**).

**Custo.** O integrador precisa ser recompilado quando o modelo de um lado muda. É o mesmo
acoplamento que a D12 já assume.

## D14. Versão, empate e remoção (tombstone)

**Decisão.** Cada gravação é comparada pela chave (`versao`, `atualizadoEm`): primeiro a versão
e, no empate, a data mais recente (`ChaveDeVersao`).

- **CREATE e UPDATE** são *upserts* condicionais: o destino só muda se a chave da mensagem for
  maior. No empate total, o SQLite aceita (`<=`) e o MongoDB recusa (exige `>`), ou seja, o BD2
  prevalece.
- **DELETE** leva no `data` o último estado. O destino só apaga se a sua chave for menor ou
  igual à da remoção.
- Toda remoção deixa um **tombstone** no Redis, `crud-tombstone:{entidade}:{id}`, com a chave
  e validade de 24 h. Um CREATE ou UPDATE atrasado só passa se a chave dele for maior que a do
  tombstone.
- Na Investigação, a raiz é gravada primeiro. Só se ela for aplicada, a equipe e o laudo são
  apagados e regravados, na mesma transação e com a versão da raiz.

**Por quê.** As versões dos dois bancos são independentes (D3), mas a mensagem carrega a versão
da origem, que o integrador grava no destino. Assim uma mensagem repetida ou atrasada não
desfaz uma alteração mais nova. O tombstone impede que um UPDATE atrasado "ressuscite" o que
foi apagado.

**Custo.** Duas edições simultâneas, uma em cada sistema e com a mesma versão, são decididas
pela data, e a perdedora é descartada sem aviso ao usuário. Depois de 24 h sem tombstone, uma
mensagem muito atrasada poderia recriar o registro.

## D15. Uma thread, reprocessamento e `crud-dlq`

**Decisão.** O `Integrador` processa tudo numa única thread: as mensagens do canal e, a cada
1 s, as operações vencidas da fila de reprocessamento. Cada falha é classificada:

| Tipo | Exemplos | O que acontece |
|---|---|---|
| indisponível | banco ocupado (`SQLITE_BUSY`), MongoDB ou Redis fora do ar | novas tentativas sem limite |
| temporária | chave estrangeira (a referência ainda não chegou), erro desconhecido | até 8 tentativas, depois `crud-dlq` |
| definitiva | mensagem inválida, `UNIQUE` ou `CHECK` | direto para `crud-dlq` |

As novas tentativas esperam 1 s, 2 s, 4 s e assim por diante, até 60 s. A fila `crud-retry` é
um ZSET com a mensagem e o horário da próxima tentativa; as tentativas e o último erro ficam em
dois hashes. A `crud-dlq` é uma lista com a mensagem, o erro, as tentativas e o horário.

**Por quê.** Com uma thread só, duas mensagens da mesma entidade nunca são aplicadas ao mesmo
tempo, e a ordem do canal é mantida. A operação só sai da fila depois de aplicada, então uma
queda do integrador no meio não a perde. A observação que chega antes da sua estação é o caso
típico de falha temporária.

**Custo.** A vazão é limitada a uma operação por vez, mais do que suficiente aqui.

## D16. SQLite usado por dois processos

**Decisão.** O desktop e o integrador abrem o **mesmo arquivo**. O `BancoDeDados` acrescenta à
URL `busy_timeout=5000`, `transaction_mode=IMMEDIATE` e, em arquivo, `journal_mode=WAL`. O
arquivo vem de `-Dspd.db` ou da variável `SPD_DB`, que os dois processos leem; os dois
registram no log o caminho absoluto. O integrador não inicia se o arquivo não existir.

**Por quê.**

- No modo WAL, leitores não bloqueiam o escritor.
- Com `IMMEDIATE`, cada transação reserva a escrita logo no início, o que evita o impasse entre
  dois processos que começaram lendo.
- O `busy_timeout` espera o outro processo terminar, em vez de falhar na hora.
- Se o integrador criasse um banco novo num caminho errado, a integração "funcionaria" sem
  nunca chegar à tela. Por isso ele exige o arquivo existente.

**Custo.** A tela não se atualiza sozinha quando o integrador grava: o usuário clica em
"Recarregar".

## D17. Publicação depois do commit, sem travar quem grava

**Decisão.**

- **Desktop:** o `PublicadorDesktop` ouve os repositórios das cinco raízes e agenda a
  publicação com `aposConfirmar`. Depois do commit, relê a raiz (e, na Investigação, a equipe e
  o laudo) e publica uma mensagem por raiz, com o estado final da transação.
- **API:** o `PublicadorApi` ouve o `AfterSaveEvent` do Spring Data, emitido depois de cada
  `insert` e `save`. Versão 0 vira CREATE e as demais, UPDATE. O DELETE sai do
  `ServicoCrud.remover`, que lê o documento antes de apagar.
- **Nos dois:** o envio é feito pela `PublicacaoEmSegundoPlano`, numa thread própria. A conexão
  só é aberta no primeiro envio, com 2 s de limite, e comandos são recusados enquanto ela estiver
  caída. Nenhuma falha chega à tela ou à requisição. `spd.publicar=false` desliga a publicação,
  e os testes fazem isso.

**Por quê.** Publicar antes do commit espalharia dados de uma transação desfeita. Esperar o
Redis na thread da tela ou da requisição travaria o usuário quando o Redis estivesse fora do ar.

**Custo.** Com o Redis fora do ar, a operação é perdida: fica gravada só no banco de origem, e
o log registra o aviso. O mesmo acontece se a aplicação fechar entre o commit e o envio, e
se o integrador estiver parado: o Pub/Sub do Redis entrega só a quem está inscrito naquele
momento e não guarda a mensagem. O
ensaio de 04/12 confirmou: com o Redis parado, a API respondeu em 5 ms e as duas gravações
ficaram só no MongoDB. Recuperar essa diferença é papel da reconciliação (D18).

## D18. Reconciliação pela chave de versão

**Decisão.** O integrador compara os dois bancos na partida, logo depois de assinar o canal, e
depois a cada 5 minutos (`SPD_RECONCILIACAO_MINUTOS`; com 0, só na partida). Para cada raiz, o
`Reconciliador` lê o `id`, a `versao` e o `atualizadoEm` dos dois lados (`LeitorSqlite` e
`LeitorMongo`) e decide por id:

| Situação | O que faz |
|---|---|
| mesma chave nos dois | nada |
| chaves diferentes | `UPDATE` com o payload do lado de chave maior |
| só de um lado, sem tombstone (ou com um mais antigo) | `CREATE` no outro lado |
| só de um lado, com tombstone de chave igual ou maior | `DELETE` no lado onde ainda existe |

As operações passam pelo mesmo `AplicadorDeOperacoes` das mensagens (D14), na thread do
integrador (D15), e não são publicadas, então não há eco. As gravações seguem a ordem das
raízes (Pesquisador, Estação, Evento, Observação, Investigação), por causa das chaves
estrangeiras do SQLite; as remoções vêm depois, na ordem inversa. O payload é montado pelos
mesmos conversores dos publicadores (`DadosDoDesktop` e `DadosDaApi`).

Uma operação que falha por causa do dado (o mesmo e-mail criado nos dois lados, por exemplo)
vai para o log e é tentada de novo na rodada seguinte, sem passar pela `crud-dlq`. Se um banco
ou o Redis estiver fora do ar, a rodada para e o resto fica para a próxima. Os comandos no Redis
esperam no máximo 5 s, como o MongoDB.

**Por quê.** O Pub/Sub não guarda mensagens (D17): o que foi gravado com o Redis ou o integrador
fora do ar ficava só no banco de origem. A chave de versão já diz qual lado é o mais novo, e a
gravação condicional torna a rodada segura mesmo com mensagens chegando ao mesmo tempo: uma
operação repetida ou atrasada é descartada. O plano de 03/12 previa só um relatório das
diferenças; aplicar passou a caber porque as regras da D14 já resolvem cada caso.

**Custo.**

- Uma remoção feita com o integrador fora do ar não deixa tombstone, e a reconciliação recria o
  registro a partir do outro banco. Na dúvida, o dado é preservado. Para remover de vez, basta
  remover de novo com o integrador no ar.
- Cada rodada lê as chaves de todos os registros dos dois bancos. É barato no volume deste
  trabalho, mas cresce com o tamanho das tabelas.
- Um conflito de valor único (o mesmo e-mail com ids diferentes nos dois lados) não se resolve
  sozinho: aparece no log a cada rodada até alguém corrigir um dos lados.
