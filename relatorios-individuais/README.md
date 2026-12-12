# Relatórios individuais

A nota individual é avaliada por um relatório que cita os commits de cada membro. Cada membro
escreve o seu nesta pasta, num arquivo `relatorio-individual-<nome>.md` (issue
[#32](https://github.com/SPD-ES-2026-2/grupo3/issues/32)).

| Membro | Usuário GitHub | Relatório |
|---|---|---|
| Bruno Massahiro Watanabe | `BrunoWatanabe` | [Relatório Individual - Bruno](relatorio-individual-bruno.md) |
| Lucas | `lucsgrcia` | [Relatório Individual - Lucas](relatorio-individual-lucas.md) |
| Isabella Machado Doutor | `isadoutor` | [Relatório Individual - Isabella](relatorio-individual-isabella.md) |
| Jonatas | `jonatas-kalebe` | a escrever |
| Pedro Alano Vieira da Silva Portela | `Pedroalano27` | [Relatório Individual - Pedro](relatorio-individual-pedro.md) |

## O que cada relatório traz

1. **Identificação:** nome, usuário no GitHub e responsabilidades no grupo.
2. **Resumo:** o que você fez, em poucas linhas, e os números (commits, PRs, issues).
3. **Contribuições:** uma subseção por pull request ou por tarefa, com o que foi feito e a
   tabela dos commits com link.
4. **Issues:** as issues sob sua responsabilidade e onde cada uma foi resolvida.
5. **Como conferir:** o comando que lista os seus commits.

## Como gerar a tabela de commits

Na raiz do repositório, troque `SEU_USUARIO` pelo seu usuário no GitHub (ou pelo nome que
aparece no `git log`):

```powershell
git fetch origin
git log origin/main --author="SEU_USUARIO" --no-merges --reverse --date=short --format="| [``%h``](https://github.com/SPD-ES-2026-2/grupo3/commit/%H) | %ad | %s |"
```

Cada linha sai pronta para uma tabela com as colunas `| Commit | Data | Mensagem |`. Para separar
os commits de um pull request, use o merge do PR na `main` (por exemplo, `d08dfcc` é o merge do
PR #47):

```powershell
git log d08dfcc^1..d08dfcc^2 --author="SEU_USUARIO" --no-merges --reverse --date=short --format="| [``%h``](https://github.com/SPD-ES-2026-2/grupo3/commit/%H) | %ad | %s |"
```

`git log --first-parent --merges origin/main --oneline` lista os merges de cada PR.
