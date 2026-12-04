# 1. Introdução

## 1.1 Contexto técnico

Sistemas reais raramente guardam todos os dados em um único tipo de banco. Uma aplicação
interna de cadastro se beneficia das garantias do modelo relacional: esquema fixo, chaves
estrangeiras e transações. Já um serviço exposto na web costuma preferir um banco de documentos,
que devolve um agregado inteiro em uma leitura e aceita mudanças de esquema sem migração. Usar
modelos de dados diferentes para necessidades diferentes, no mesmo sistema, é chamado de
**persistência poliglota**.

O custo da persistência poliglota é manter os bancos coerentes entre si. Se a mesma entidade
existe no SQLite e no MongoDB, toda criação, alteração ou remoção em um deles precisa chegar ao
outro, mesmo que o outro esteja temporariamente fora do ar, e sem que a própria replicação gere
novas alterações em laço. Este projeto trata desse problema com um **integrador orientado a
eventos**: cada lado publica suas operações em um canal do Redis (Pub/Sub), e um middleware
assina o canal, converte a operação para o modelo do outro banco e a aplica.

O projeto põe em prática, em um único sistema, os três paradigmas da disciplina:

| Paradigma | Onde | Tecnologia |
|---|---|---|
| Mapeamento objeto-relacional (ORM) | aplicação desktop | ORMLite sobre SQLite |
| Mapeamento objeto-documento (ODM) | API RESTful | Spring Data MongoDB |
| Chave-valor / mensageria | integrador | Redis Pub/Sub com Lettuce |

## 1.2 Descrição do problema

O **AstroTrace** registra e investiga meteoros, bólidos (meteoros muito brilhantes) e
reentradas de detritos espaciais na atmosfera. Atende um laboratório de pesquisa que recebe
relatos de duas fontes:

- **Estações de câmera** apontadas para o céu, que gravam o rastro e enviam a observação com o
  endereço do vídeo, o número de quadros e a taxa de quadros.
- **Cidadãos** que viram o fenômeno a olho nu e informam onde, quando, a cor, a magnitude
  estimada e a duração.

As duas fontes chegam pela **API**, que fica exposta na internet. No **laboratório**, os
pesquisadores usam a **aplicação desktop** para:

- cadastrar pesquisadores e estações;
- agrupar as observações que descrevem o mesmo fenômeno em um **evento**;
- abrir uma **investigação** sobre o evento, com uma equipe;
- emitir o **laudo** com a classificação final.

**Entidades e relações.** Diagrama completo na
[Seção 4.4](04-modelagem.md#44-diagrama-de-classes-do-domínio).

| Entidade | O que guarda |
|---|---|
| Pesquisador | nome, e-mail (único), instituição e área de pesquisa |
| Estação | código (único), nome, posição, altitude, tipo de câmera e se está ativa |
| Evento | código (`AT-2026-0001`), classificação (meteoro, bólido, reentrada ou não identificado), início, fim, posição estimada, magnitude de pico e status |
| Observação | momento, posição e descrição; a **visual** tem observador, magnitude, cor e duração; a **de câmera** tem estação, vídeo, quadros e fps |
| Investigação | título, evento, status, data de abertura e participantes, cada um com o papel de líder ou analista |
| Laudo | conclusão, classificação final, confiança (de 0 a 1) e data de emissão |

| Relação | Multiplicidade |
|---|---|
| Investigação e Laudo | **1:1**: uma investigação tem no máximo um laudo |
| Evento e Observação | **1:N**: um evento reúne vários relatos |
| Estação e Observação de câmera | **1:N** |
| Evento e Investigação | **1:N** |
| Pesquisador e Investigação | **N:M**, pela associação **Participação**, que guarda o papel. Cada investigação tem exatamente um líder |
| Observação visual e de câmera | **herança**: dois tipos com campos próprios |

**Sem o sistema.** Os relatos chegam por canais soltos (formulários, mensagens, e-mails) e os
vídeos ficam em pastas das estações. Um mesmo bólido visto por dezenas de pessoas vira dezenas
de registros sem ligação entre si. As investigações ficam em planilhas, sem registro de quem
participou nem de qual laudo vale. Juntar as observações de um evento exige procurar à mão
por data e lugar.

**Por que dois bancos.** As duas partes do sistema têm necessidades diferentes:

- **Laboratório (desktop, SQLite):** a curadoria precisa de integridade garantida pelo banco.
  Isso inclui chaves estrangeiras, unicidade de e-mail e de código, `CHECK` nas faixas de
  valores e transações que gravam investigação, participantes e laudo juntos. O SQLite é um
  arquivo local e funciona mesmo sem rede.
- **Entrada externa (API, MongoDB):** recebe relatos de formatos diferentes e precisa responder
  a consultas geográficas ("quais observações aconteceram a menos de 50 km deste ponto, nesta
  janela de tempo?"). O MongoDB guarda os dois tipos de observação na mesma coleção e indexa a
  posição em GeoJSON. Também devolve a investigação inteira, com participantes e laudo, em uma
  única leitura.

## 1.3 Motivação e justificativa

O AstroTrace é um bom caso de persistência poliglota porque cada modelo resolve bem uma
parte do problema e mal a outra:

- **O relacional ganha no laboratório.** Regras como "no máximo um líder por investigação",
  "fim do evento não antes do início" e "confiança do laudo entre 0 e 1" viram restrições do
  próprio banco: índice único parcial e `CHECK`. Apagar uma estação que ainda tem observações é
  recusado pela chave estrangeira. No modelo de documentos essas regras ficariam só no código.
- **Documentos ganham na API.** A observação tem dois formatos (visual e de câmera). No SQLite
  isso vira uma tabela única com colunas vazias e um `CHECK` por tipo; no MongoDB cada documento
  tem só os campos do seu tipo. A busca por raio usa um índice `2dsphere` pronto, que o SQLite
  não oferece. A investigação, que no relacional ocupa três tabelas, é um único documento.
- **Os dois bancos precisam concordar.** Se divergirem, uma observação enviada por uma estação
  nunca chega aos pesquisadores, e um laudo emitido no laboratório não aparece para quem
  consulta a API. Pior ainda: duas versões diferentes da mesma investigação passam a valer em
  cada lado.

Por isso as mesmas entidades existem nos dois bancos, com o mesmo identificador (UUID), e o
integrador mantém os dois coerentes. As decisões de modelagem que saíram dessa análise estão
em [decisoes.md](decisoes.md), de D8 a D11.

## 1.4 Organização deste documento

- **Seção 2:** objetivos e tecnologias.
- **Seção 3:** como o trabalho foi dividido entre os membros.
- **Seção 4:** modelagem UML (classes, componentes, sequência).
- **Seção 5:** como instalar, executar, testar e documentar o código.
- **Seção 6:** testes unitários e de integração.
