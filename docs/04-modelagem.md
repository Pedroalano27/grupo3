# 4. Modelagem

## 4.1 Arquitetura: diagrama de componentes

![Diagrama de componentes](diagramas/componentes.svg)

Fonte: [`diagramas/componentes.puml`](diagramas/componentes.puml)

| Componente | Responsabilidade | Depende de |
|---|---|---|
| **desktop** | interface JavaFX (View em FXML, Controller) e persistência com ORMLite | SQLite; `comum` |
| **api** | endpoints REST, regras de CRUD, persistência com Spring Data | MongoDB; `comum` |
| **comum** | contrato `CrudOperation`, serialização JSON, publicação no Redis | Redis |
| **integrador** | assina o canal, valida e processa as operações | Redis; `comum` |

**Como ler o diagrama.** As linhas cheias mostram o que já funciona na etapa 1: cada lado
grava no próprio banco (desktop no SQLite por JDBC, API no MongoDB pelo driver) e o
`RedisListenerServer` recebe as mensagens do canal `crud-channel` e as entrega ao
`ProcessadorDeOperacao`. Por enquanto a única implementação é o `ProcessadorDeLog`, que só
registra cada operação no log. As linhas tracejadas são de dois tipos:

- **dependências do contrato:** o `RedisPublisher` serializa a operação e o integrador a valida,
  os dois com o `CrudOperationCodec`;
- **etapa 2:** a publicação depois de cada gravação (pelo `OuvintePersistencia` no desktop e
  pelo `ServicoCrud` na API) e a aplicação da operação no banco de destino.

Os dois sistemas de origem nunca se chamam diretamente: só se comunicam por mensagens no
Redis. Assim cada um continua funcionando se o outro estiver fora do ar.

## 4.2 Integração: diagrama de sequência

![Diagrama de sequência da integração](diagramas/sequencia-integracao.svg)

Fonte: [`diagramas/sequencia-integracao.puml`](diagramas/sequencia-integracao.puml)

Pontos do fluxo:

1. O `Repositorio` grava no SQLite **antes** de avisar os ouvintes. Se a gravação falha,
   nenhuma mensagem é publicada.
2. A mensagem leva o **UUID** da entidade (`entityId`), que é o mesmo nos dois bancos. O
   integrador grava no MongoDB com `_id = entityId`, sem tabela de correspondência.
3. O `RedisListenerServer` valida a mensagem antes de processá-la. Mensagem inválida é
   descartada e contada, e a assinatura continua ativa.
4. O campo `source` diz de onde veio a operação. O destino é sempre `source.oposta()`.

### Formato da mensagem

```json
{
  "entity": "Imovel",
  "operation": "UPDATE",
  "source": "BD1",
  "entityId": "3f2a8c1e-6b0d-4a43-9d0e-2a7c6f1b9e10",
  "data": "{\"titulo\":\"Casa\",\"preco\":350000}",
  "timestamp": "2026-11-25T23:10:00.123Z"
}
```

Os campos seguem o tutorial do integrador, mais o `entityId`. O motivo está em
[decisoes.md](decisoes.md#d2-entityid-no-contrato-de-mensagem).

## 4.3 Classes genéricas

![Diagrama de classes base](diagramas/classes-base.svg)

Fonte: [`diagramas/classes-base.puml`](diagramas/classes-base.puml)

`EntidadeBase` (SQLite) e `DocumentoBase` (MongoDB) têm os mesmos quatro campos: `id` (UUID),
`criadoEm`, `atualizadoEm` e `versao`. Toda entidade do domínio herda um deles, então
identidade, auditoria e controle de concorrência são iguais nos dois bancos.

## 4.4 Diagrama de classes do domínio

**[TEMA]** Criar `diagramas/classes-dominio.puml` com as entidades do tema. Requisitos:

- pelo menos uma relação **1:1**, uma **1:N** e uma **N:M**, com multiplicidades nas pontas;
- as entidades herdam de `EntidadeBase` (desktop) e `DocumentoBase` (API).

### Como cada relação é mapeada

| Relação | Relacional (ORMLite + SQLite) | Documentos (Spring Data MongoDB) |
|---|---|---|
| 1:1 | campo `@DatabaseField(foreign = true)` com `unique = true` | documento embutido |
| 1:N | campo estrangeiro no lado N; `@ForeignCollectionField` no lado 1 | lista embutida (N pequeno e lido junto) ou lista de ids (N grande) |
| N:M | entidade de associação com dois campos estrangeiros | lista de ids em um dos lados, ou nos dois |

No SQLite, a restrição `REFERENCES` precisa ser declarada em `columnDefinition`, porque o
ORMLite não a gera. O `BancoDeDados` liga `foreign_keys`, que o SQLite deixa desligado por
padrão. Os testes `RepositorioTest` mostram o banco recusando chave estrangeira inválida.

No MongoDB, **embutir ou referenciar** é a principal decisão de modelagem e deve ser justificada
para cada relação, com base em como os dados são lidos:

- **embutir** quando o filho só existe com o pai e é lido junto com ele (uma consulta, gravação
  atômica);
- **referenciar** quando o filho é compartilhado, cresce sem limite ou é consultado sozinho.
