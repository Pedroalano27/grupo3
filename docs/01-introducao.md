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

**[TEMA]** Descrever o domínio escolhido: quem usa o sistema, quais dados são cadastrados e por
que eles precisam existir em dois sistemas (por exemplo: uma equipe interna cadastra no desktop e
um público externo consulta pela API).

Perguntas que esta seção deve responder:

- Qual processo ou organização o sistema atende?
- Quais entidades existem e como se relacionam (pelo menos uma relação 1:1, uma 1:N e uma N:M)?
- O que acontece hoje sem o sistema (planilhas, retrabalho, dados divergentes)?
- Por que a parte interna e a parte externa usam bancos diferentes?

## 1.3 Motivação e justificativa

**[TEMA]** Por que este tema é um bom caso para persistência poliglota: o que ganha com o modelo
relacional no desktop, o que ganha com documentos na API e o que se perde se os dois divergirem.

## 1.4 Organização deste documento

- **Seção 2:** objetivos e tecnologias.
- **Seção 3:** como o trabalho foi dividido entre os membros.
- **Seção 4:** modelagem UML (classes, componentes, sequência).
- **Seção 5:** como instalar, executar, testar e documentar o código.
- **Seção 6:** testes unitários e de integração.
