# 4. Modelagem

## 4.1 Arquitetura: diagrama de componentes

![Diagrama de componentes](diagramas/componentes.svg)

Fonte: [`diagramas/componentes.puml`](diagramas/componentes.puml)

| Componente | Responsabilidade | Depende de |
|---|---|---|
| **desktop** | interface JavaFX (View em FXML, Controller), persistência com ORMLite e publicação das gravações depois do commit (`PublicadorDesktop`) | SQLite; `comum` |
| **api** | endpoints REST, regras de CRUD, persistência com Spring Data e publicação das gravações (`PublicadorApi`) | MongoDB; `comum` |
| **comum** | contrato `CrudOperation`, payload de cada raiz (`dados`), serialização JSON, publicação no Redis | Redis |
| **integrador** | assina o canal, converte cada operação para o modelo do outro banco, aplica no destino se for mais nova e reagenda as falhas | Redis; SQLite; MongoDB; `comum`, `desktop` e `api` (só os mapeamentos) |

**Como ler o diagrama.** As linhas cheias são chamadas e gravações; as tracejadas, o uso do
contrato do `comum`.

- **Origem:** cada lado grava no próprio banco (desktop no SQLite por JDBC, API no MongoDB pelo
  driver) e, depois, publica a operação no canal `crud-channel`. O desktop publica pelo
  `OuvintePersistencia` só depois do commit; a API, pelo evento `AfterSaveEvent` do Spring Data
  e pelo `ServicoCrud` na remoção. O envio é feito numa thread própria e não trava quem gravou
  ([D17](decisoes.md#d17-publicação-depois-do-commit-sem-travar-quem-grava)).
- **Integrador:** o `RedisListenerServer` valida cada mensagem e a entrega ao `Integrador`, que
  usa uma thread só. O `AplicadorDeOperacoes` converte o payload com o transformador da raiz e
  grava no destino (`DestinoSqlite` ou `DestinoMongo`) só se a operação for mais nova.
- **Filas no Redis:** `crud-retry` guarda as operações que falharam por um motivo passageiro
  (destino fora do ar, referência que ainda não chegou), `crud-dlq` as que não adianta repetir,
  e `crud-tombstone:*` as remoções das últimas 24 h.
- **Reconciliação:** na partida e a cada 5 minutos, o `Reconciliador` compara as chaves de
  versão dos dois bancos e reaplica, pelo mesmo `AplicadorDeOperacoes`, o que ficou para trás
  ([D18](decisoes.md#d18-reconciliação-pela-chave-de-versão)).

Os dois sistemas de origem nunca se chamam diretamente: só se comunicam por mensagens no
Redis. Assim cada um continua funcionando se o outro estiver fora do ar.

## 4.2 Integração: diagrama de sequência

![Diagrama de sequência da integração](diagramas/sequencia-integracao.svg)

Fonte: [`diagramas/sequencia-integracao.puml`](diagramas/sequencia-integracao.puml)

O caso do diagrama: uma estação de câmera envia uma observação pela API, e ela chega ao SQLite
do laboratório. O caminho inverso (uma gravação no desktop replicada no MongoDB) segue os mesmos
passos, com `source = BD1`.

Pontos do fluxo:

1. A API grava no MongoDB **antes** de publicar. Se a gravação falha, nenhuma mensagem é
   publicada. No desktop, a mensagem só sai depois do commit da transação; se ela for desfeita,
   nada é publicado.
2. A mensagem leva o **UUID** da entidade (`entityId`), que é o mesmo nos dois bancos. O
   integrador grava no SQLite com `id = entityId`, sem tabela de correspondência.
3. O `RedisListenerServer` valida a mensagem antes de processá-la. Mensagem inválida é
   descartada e contada, e a assinatura continua ativa.
4. O campo `source` diz de onde veio a operação. O destino é sempre `source.oposta()`.
5. A mensagem leva também a versão e as datas da origem. O destino só é alterado se a
   operação for **mais nova** que o que ele já tem, e que a remoção registrada no tombstone,
   se houver. Assim, uma mensagem repetida ou atrasada não desfaz uma alteração posterior nem
   recria o que foi apagado
   ([D14](decisoes.md#d14-versão-empate-e-remoção-tombstone)).
6. Se a estação da observação ainda não chegou ao SQLite, a chave estrangeira recusa a
   gravação. A operação vai para a fila `crud-retry` e é reprocessada mais tarde (1 s, 2 s,
   4 s... até 60 s). Um erro que não se resolve repetindo, como um e-mail duplicado, vai para
   `crud-dlq` ([D15](decisoes.md#d15-uma-thread-reprocessamento-e-crud-dlq)).
7. O integrador grava no destino sem passar pelo código da aplicação de lá. Por isso a
   gravação não dispara nova publicação, e a mensagem não volta em laço (**eco**)
   ([D13](decisoes.md#d13-o-integrador-grava-direto-com-os-mapeamentos-de-cada-lado)).
8. Se o Redis estiver fora do ar, a gravação na origem continua e a mensagem é perdida, com
   um aviso no log. O mesmo vale para o integrador parado: o Pub/Sub não guarda mensagens. A
   gravação chega ao outro banco na rodada seguinte da reconciliação
   ([D18](decisoes.md#d18-reconciliação-pela-chave-de-versão)).

### Formato da mensagem

```json
{
  "entity": "Observacao",
  "operation": "CREATE",
  "source": "BD2",
  "entityId": "3f2a8c1e-6b0d-4a43-9d0e-2a7c6f1b9e10",
  "data": "{\"id\":\"3f2a8c1e-6b0d-4a43-9d0e-2a7c6f1b9e10\",\"versao\":0,\"criadoEm\":\"2026-11-30T23:41:13.120Z\",\"atualizadoEm\":\"2026-11-30T23:41:13.120Z\",\"tipo\":\"CAMERA\",\"ocorridaEm\":\"2026-11-30T23:41:12.250Z\",\"latitude\":-15.8,\"longitude\":-47.9,\"estacaoId\":\"9b1d4e7a-2c3f-4b8e-a1d2-5e6f7a8b9c0d\",\"urlVideo\":\"https://videos.exemplo.org/bolido.mp4\",\"quadros\":240,\"fps\":29.97}",
  "timestamp": "2026-11-30T23:41:13.150Z"
}
```

Os campos seguem o tutorial do integrador, mais o `entityId`. O motivo está em
[decisoes.md](decisoes.md#d2-entityid-no-contrato-de-mensagem). O `data` leva o payload da raiz
([D12](decisoes.md#d12-payload-plano-por-raiz-no-campo-data)) em JSON plano, com os nomes de
campo da API e sem os campos nulos. As referências vão como ids (`estacaoId`, `eventoId`), e o
payload traz também `id`, `versao`, `criadoEm` e `atualizadoEm`, que o integrador usa para
comparar versões. Num `DELETE`, o `data` leva o último estado, de onde o integrador tira a
versão da remoção. A investigação vai inteira, com a equipe e o laudo:

```json
{"id":"…","versao":2,"criadoEm":"…","atualizadoEm":"…","titulo":"Bólido de 30/11",
 "eventoId":"…","status":"EM_ANDAMENTO","abertaEm":"…",
 "participantes":[{"id":"…","pesquisadorId":"…","papel":"LIDER"}],
 "laudo":{"id":"…","conclusao":"Bólido confirmado","classificacaoFinal":"BOLIDO",
          "confianca":0.9,"emitidoEm":"…"}}
```

## 4.3 Classes genéricas

![Diagrama de classes base](diagramas/classes-base.svg)

Fonte: [`diagramas/classes-base.puml`](diagramas/classes-base.puml)

`EntidadeBase` (SQLite) e `DocumentoBase` (MongoDB) têm os mesmos quatro campos: `id` (UUID),
`criadoEm`, `atualizadoEm` e `versao`. Toda entidade do domínio herda um deles, então
identidade, auditoria e controle de concorrência são iguais nos dois bancos.

## 4.4 Diagrama de classes do domínio

![Diagrama de classes do domínio](diagramas/classes-dominio.svg)

Fonte: [`diagramas/classes-dominio.puml`](diagramas/classes-dominio.puml)

As seis entidades do AstroTrace existem nos dois bancos, com o mesmo UUID. Todas herdam
`EntidadeBase` no desktop e `DocumentoBase` na API. A Participação é a classe de associação
da relação N:M e guarda o papel de cada pesquisador (líder ou analista). Os atributos e as
regras de cada entidade estão na [Seção 1.2](01-introducao.md#12-descrição-do-problema) e na
[Seção 2.2](02-plano.md#22-objetivos-específicos).

### Como cada relação é mapeada

| Relação | Relacional (ORMLite + SQLite) | Documentos (Spring Data MongoDB) |
|---|---|---|
| Investigação 1:1 Laudo | tabela `laudo` com `investigacao_id UNIQUE NOT NULL`, que apaga junto com a investigação (`ON DELETE CASCADE`) | `laudo` embutido no documento da investigação, com o próprio `id` |
| Evento 1:N Observação | `observacao.evento_id` opcional, `ON DELETE RESTRICT` | `eventoId` na observação, com índice |
| Estação 1:N Observação de câmera | `observacao.estacao_id`, `ON DELETE RESTRICT` | `estacaoId` na observação de câmera, com índice |
| Evento 1:N Investigação | `investigacao.evento_id NOT NULL`, `ON DELETE RESTRICT` | `eventoId` na investigação, com índice |
| Pesquisador N:M Investigação | tabela `participacao` com as duas chaves estrangeiras e o `papel`, índice único do par e índice único parcial de um só líder | lista `participantes` embutida na investigação, com `id`, `pesquisadorId` e `papel`, e índice em `participantes.pesquisadorId` |
| Observação visual e de câmera (herança) | tabela única `observacao` com o discriminador `tipo` e um `CHECK` por tipo | coleção `observacoes` com os dois tipos, distinguidos por `_class` (`VISUAL` ou `CAMERA`) |

O porquê de cada escolha está em [decisoes.md](decisoes.md): D8 (investigação como
agregado), D9 (observação polimórfica), D10 (integridade referencial) e D11 (regras comuns).

No SQLite, a restrição `REFERENCES` precisa ser declarada em `columnDefinition`, porque o
ORMLite não a gera. O `BancoDeDados` liga `foreign_keys`, que o SQLite deixa desligado por
padrão. Os testes `RepositorioTest` mostram o banco recusando chave estrangeira inválida.

No MongoDB, **embutir ou referenciar** é a principal decisão de modelagem e deve ser justificada
para cada relação, com base em como os dados são lidos:

- **embutir** quando o filho só existe com o pai e é lido junto com ele (uma consulta, gravação
  atômica);
- **referenciar** quando o filho é compartilhado, cresce sem limite ou é consultado sozinho.
