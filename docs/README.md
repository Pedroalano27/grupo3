# Documentação do projeto

Cada seção pedida na etapa 1 tem um arquivo. O tema é o **AstroTrace**: registro e
investigação de meteoros, bólidos e reentradas de detritos espaciais.

| Seção | Arquivo | Situação |
|---|---|---|
| 1. Introdução | [01-introducao.md](01-introducao.md) | contexto técnico, problema do AstroTrace, entidades e motivação |
| 2. Plano | [02-plano.md](02-plano.md) | objetivo geral, objetivos técnicos e funcionais, tecnologias |
| 3. Divisão de tarefas | [03-divisao-de-tarefas.md](03-divisao-de-tarefas.md) | membros, issues com responsáveis e prazos, cronograma |
| 4. Modelagem | [04-modelagem.md](04-modelagem.md) | componentes, sequência (observação de câmera da API ao SQLite), classes base e classes do domínio com o mapeamento de cada relação |
| 5. Documentação de código | [05-documentacao-de-codigo.md](05-documentacao-de-codigo.md) | instalação, pacotes do domínio, JavaDoc e erros da API |
| 6. Testes unitários | [06-testes.md](06-testes.md) | estratégia, testes de cada módulo e resultados da etapa 1 (233 testes) e da etapa 2 (318 testes, com a reconciliação), sem falhas |
| Decisões de projeto | [decisoes.md](decisoes.md) | 18 decisões registradas |
| Relatórios individuais | [relatorios-individuais/](../relatorios-individuais) | um relatório por membro, citando os próprios commits |

## Diagramas

As fontes ficam em [`diagramas/`](diagramas) em PlantUML (`.puml`), com os `.svg` gerados ao
lado. Depois de alterar um `.puml`, regenere com:

```powershell
.\docs\gerar-diagramas.ps1
```

O script baixa o PlantUML pelo Maven Wrapper e não precisa de Graphviz. Extensões do VS Code e
do IntelliJ para PlantUML também mostram a prévia enquanto você edita. Sem instalar nada, dá para
colar o código no editor online do PlantUML (<https://www.plantuml.com/plantuml>) e ver o
desenho na hora; o `.svg` gravado no repositório continua saindo do script.
