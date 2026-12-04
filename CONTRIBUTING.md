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
   `feat/12-cadastro-de-estacao`, `docs/7-diagrama-de-classes`, `test/15-repositorio-evento`.
3. **Commits pequenos**, cada um com uma mudança que se explica sozinha, no formato
   [Conventional Commits](https://www.conventionalcommits.org/pt-br/), em português:

   ```
   feat(desktop): tela de cadastro de estações (#12)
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

Exemplo com uma versão reduzida da `Investigacao`, que referencia um `Evento`. O mesmo UUID
identifica a investigação nos dois bancos. As classes completas estão em
`desktop/.../modelo` e `api/.../modelo`.

### No desktop (ORMLite + SQLite)

```java
@DatabaseTable(tableName = "investigacao")
public class Investigacao extends EntidadeBase {

    @DatabaseField(canBeNull = false)
    private String titulo;

    // N:1 com restrição de chave estrangeira de verdade no SQLite
    @DatabaseField(foreign = true, columnName = "evento_id",
            columnDefinition = "VARCHAR(36) NOT NULL REFERENCES evento(id) ON DELETE RESTRICT")
    private Evento evento;

    public Investigacao() { }   // exigido pelo ORMLite
}
```

```java
Repositorio<Investigacao> investigacoes = banco.repositorio(Investigacao.class);
investigacoes.inserir(new Investigacao("Bólido de 30/11", evento, Instant.now()));
```

As regras que dependem de outras tabelas (por exemplo "a investigação tem exatamente um líder")
ficam no serviço da entidade, em `desktop/.../servico`, e a aba da tela é uma subclasse de
`ControladorCrudFx` em `desktop/.../controller`.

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
@Document("pesquisadores")
public class Pesquisador extends DocumentoBase { @NotBlank private String nome; /* get/set */ }

public interface RepositorioPesquisador extends MongoRepository<Pesquisador, String> { }

@Service
public class ServicoPesquisador extends ServicoCrud<Pesquisador> {
    public ServicoPesquisador(RepositorioPesquisador r) { super(r, "Pesquisador"); }
}

@RestController
@RequestMapping("/api/pesquisadores")
public class ControladorPesquisador extends ControladorCrud<Pesquisador> {
    public ControladorPesquisador(ServicoPesquisador s) { super(s); }
}
```

Com isso a API ganha `GET/POST /api/pesquisadores` e `GET/PUT/DELETE /api/pesquisadores/{id}`,
com validação, controle de versão e erros padronizados. Consultas próprias entram na subclasse
do controlador (veja `ControladorEstacao`, com `/api/estacoes/proximas`), e as regras que
olham outras coleções, no serviço (veja `ServicoPesquisador.verificarRemocao`).

## 5. Para o relatório individual

```powershell
git log --author="email-da-conta@github.com" --no-merges --format="%h %ad %s" --date=short
git shortlog -sn --no-merges          # commits por pessoa
```

Link de um commit: `https://github.com/<organizacao>/<repositorio>/commit/<hash>`.
