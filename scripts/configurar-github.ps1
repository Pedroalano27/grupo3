<#
.SYNOPSIS
    Cria as labels e os marcos (milestones) do projeto no repositorio do GitHub.

.DESCRIPTION
    Rode uma vez, depois de criar o repositorio, de dentro do clone (o gh descobre o
    repositorio pelo remote "origin"). Requer o GitHub CLI autenticado: gh auth login.
    Pode ser executado de novo sem duplicar nada.

.EXAMPLE
    .\scripts\configurar-github.ps1
#>
$ErrorActionPreference = "Stop"

$labels = @(
    @{ Nome = "tarefa";        Cor = "1d76db"; Descricao = "Unidade de trabalho planejada" },
    @{ Nome = "bug";           Cor = "d73a4a"; Descricao = "Algo nao funciona como deveria" },
    @{ Nome = "documentacao";  Cor = "0075ca"; Descricao = "Secoes 1 a 5 do relatorio, README, JavaDoc" },
    @{ Nome = "modelagem";     Cor = "5319e7"; Descricao = "Diagramas UML (classes, componentes, sequencia)" },
    @{ Nome = "testes";        Cor = "0e8a16"; Descricao = "Testes JUnit e cobertura" },
    @{ Nome = "desktop";       Cor = "fbca04"; Descricao = "JavaFX + ORMLite + SQLite" },
    @{ Nome = "api";           Cor = "c5def5"; Descricao = "Spring Boot + MongoDB" },
    @{ Nome = "integrador";    Cor = "f9d0c4"; Descricao = "Redis + Lettuce + Pub/Sub" },
    @{ Nome = "infra";         Cor = "bfdadc"; Descricao = "Build, CI, Docker" }
)

foreach ($l in $labels) {
    gh label create $l.Nome --color $l.Cor --description $l.Descricao --force
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

$marcos = @("Etapa 1", "Etapa 2")
$existentes = @(gh api "repos/{owner}/{repo}/milestones?state=all" --jq ".[].title")
foreach ($m in $marcos) {
    if ($existentes -contains $m) {
        Write-Host "Marco '$m' ja existe"
        continue
    }
    gh api "repos/{owner}/{repo}/milestones" -f "title=$m" | Out-Null
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host "Marco '$m' criado"
}
