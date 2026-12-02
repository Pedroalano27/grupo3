# Como contribuir

A nota individual é avaliada por um relatório que **cita os commits de cada membro**. Por isso
este guia é também sobre deixar o seu trabalho rastreável.

## 1. Configuração do Git (uma vez)

Use o mesmo e-mail da sua conta do GitHub. Commits com outro e-mail não aparecem no seu perfil
e ficam difíceis de atribuir a você.

```powershell
git config --global user.name  "Seu Nome"
git config --global user.email "email-da-conta@github.com"
git config --global core.autocrlf true     # só no Windows
```

Confira depois do primeiro commit: `git log -1 --format="%an <%ae>"`.

## 2. Fluxo de trabalho

1. **Issue.** Toda tarefa começa como issue (modelo *Tarefa*), com responsável, prazo e o
   marco (*Etapa 1* ou *Etapa 2*). As issues alimentam a Seção 3 do relatório.
2. **Branch** a partir da `main` atualizada, com o número da issue:
   `feat/12-cadastro-de-imovel`, `docs/7-diagrama-de-classes`, `test/15-repositorio-imovel`.
3. **Commits pequenos**, cada um com uma mudança que se explica sozinha, no formato
   [Conventional Commits](https://www.conventionalcommits.org/pt-br/), em português:

   ```
   feat(desktop): tela de cadastro de imóvel (#12)
   fix(api): preservar criadoEm ao atualizar (#18)
   test(desktop): conflito de versão no Repositorio (#15)
   docs: diagrama de sequência da integração (#7)
   ```

   Tipos: `feat`, `fix`, `test`, `docs`, `refactor`, `build`, `ci`, `chore`.
   Escopos: `desktop`, `api`, `integrador`, `comum`.
4. **Antes de abrir o PR:** `.\mvnw.cmd verify` passando.
5. **Pull request** para a `main`, com `Closes #12` na descrição. Outro membro revisa.
6. **Merge** com *Create a merge commit* ou *Rebase and merge*. **Não use *Squash and merge***:
   ele junta todos os commits do PR em um só e apaga o histórico que o relatório individual
   precisa citar.

Sugestão para o dono do repositório: em *Settings → Branches*, proteja a `main` exigindo PR e
o check **CI** passando.

## 3. Convenções de código

- **Pacotes:** `br.ufg.inf.spd.<módulo>.<camada>`. Entidades em `...desktop.modelo` e
  `...api.modelo`.
- **Idioma:** o contrato de integração (`comum`) usa os nomes em inglês do tutorial do
  professor (`CrudOperation`, `RedisPublisher`...). O restante do código é em português.
- **JavaDoc** em toda classe e todo método público. O CI gera o JavaDoc a cada PR e falha se
  houver erro nele (link quebrado, `@param` com nome errado, HTML inválido).
- **Testes** para toda classe nova com lógica. Nome do método de teste descreve o
  comportamento, e `@DisplayName` em português.
- **Nada de credenciais no repositório.** Configuração local vai em variável de ambiente.

## 4. Como adicionar uma entidade

Exemplo com uma entidade `Imovel`. O mesmo UUID identifica o imóvel nos dois bancos.

### No desktop (ORMLite + SQLite)

```java
@DatabaseTable(tableName = "imovel")
public class Imovel extends EntidadeBase {

    @DatabaseField(canBeNull = false)
    private String titulo;

    // N:1 com restrição de chave estrangeira de verdade no SQLite
    @DatabaseField(foreign = true, columnName = "proprietario_id",
            columnDefinition = "VARCHAR(36) NOT NULL REFERENCES proprietario(id) ON DELETE RESTRICT")
    private Proprietario proprietario;

    Imovel() { }   // exigido pelo ORMLite
}
```

```java
Repositorio<Imovel> imoveis = banco.repositorio(Imovel.class);   // cria a tabela se preciso
imoveis.inserir(new Imovel(...));
```

Modelos prontos para copiar: `CategoriaTeste` e `ItemTeste` em
`desktop/src/test/java/.../persistencia` (relação 1:N com chave estrangeira).

Cuidados no desktop:

- **`columnDefinition`.** Quando um campo tem `columnDefinition`, o ORMLite ignora `canBeNull`,
  `unique` e `width`. Escreva `NOT NULL`, `UNIQUE`, `CHECK` e `REFERENCES` dentro do próprio
  `columnDefinition`, sem o nome da coluna ([D10](docs/decisoes.md)).
- **Entidade nova do domínio.** Ela entra na lista `EsquemaDominio.ENTIDADES`, depois das
  tabelas que referencia.
- **Modelo mudou.** O ORMLite cria tabelas, mas não altera colunas. Apague
  `desktop/spd-desktop.db` antes de abrir o desktop de novo.

### Na API (Spring Data MongoDB)

Quatro arquivos, todos curtos. Modelos em `api/src/test/java/.../exemplo`:

```java
@Document("imoveis")
public class Imovel extends DocumentoBase { @NotBlank private String titulo; /* get/set */ }

public interface RepositorioImovel extends MongoRepository<Imovel, String> { }

@Service
public class ServicoImovel extends ServicoCrud<Imovel> {
    public ServicoImovel(RepositorioImovel r) { super(r, "Imovel"); }
}

@RestController
@RequestMapping("/api/imoveis")
public class ControladorImovel extends ControladorCrud<Imovel> {
    public ControladorImovel(ServicoImovel s) { super(s); }
}
```

Com isso a API ganha `GET/POST /api/imoveis` e `GET/PUT/DELETE /api/imoveis/{id}`, com
validação, controle de versão e erros padronizados.

## 5. Para o relatório individual

```powershell
git log --author="email-da-conta@github.com" --no-merges --format="%h %ad %s" --date=short
git shortlog -sn --no-merges          # commits por pessoa
```

Link de um commit: `https://github.com/<organizacao>/<repositorio>/commit/<hash>`.
