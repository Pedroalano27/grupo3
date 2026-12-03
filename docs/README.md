# Documentação do projeto

Cada seção pedida na etapa 1 tem um arquivo. O que já está escrito vale para qualquer tema.
Os trechos marcados com **[TEMA]** dependem do tema e ficam para depois da escolha.

| Seção | Arquivo | Situação |
|---|---|---|
| 1. Introdução | [01-introducao.md](01-introducao.md) | contexto técnico escrito; problema e motivação: **[TEMA]** |
| 2. Plano | [02-plano.md](02-plano.md) | tecnologias e objetivos técnicos escritos; objetivo geral: **[TEMA]** |
| 3. Divisão de tarefas | [03-divisao-de-tarefas.md](03-divisao-de-tarefas.md) | processo e backlog inicial escritos; responsáveis e prazos: grupo |
| 4. Modelagem | [04-modelagem.md](04-modelagem.md) | componentes, sequência e classes base prontos; classes do domínio: **[TEMA]** |
| 5. Documentação de código | [05-documentacao-de-codigo.md](05-documentacao-de-codigo.md) | pronto para o esqueleto |
| 6. Testes unitários | [06-testes.md](06-testes.md) | pronto para o esqueleto |
| Decisões de projeto | [decisoes.md](decisoes.md) | 11 decisões registradas |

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
