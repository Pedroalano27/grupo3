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
avisos e publicá-los só depois do commit.

## D7. Testes de integração com Testcontainers

**Decisão.** Os testes que precisam de MongoDB ou Redis sobem contêineres próprios durante o
teste, com `@Testcontainers(disabledWithoutDocker = true)`.

**Por quê.** O teste não depende de um banco já instalado e configurado em cada máquina, nem
de dados deixados por execuções anteriores. Sem Docker, esses testes são pulados em vez de
falhar, e o CI do GitHub, que tem Docker, sempre os executa.
