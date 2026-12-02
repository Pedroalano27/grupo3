<#
.SYNOPSIS
    Compila o necessario e executa uma das aplicacoes do projeto.

.DESCRIPTION
    Primeiro instala no repositorio Maven local o POM pai e o modulo comum (sem rodar testes),
    porque o modulo executado depende deles. Depois inicia a aplicacao escolhida.

    - desktop    : janela JavaFX (banco SQLite em desktop\spd-desktop.db)
    - api        : http://localhost:8080/swagger-ui.html (precisa do MongoDB: docker compose up -d mongodb)
    - integrador : escuta o canal crud-channel do Redis (precisa do Redis)

.EXAMPLE
    .\executar.ps1 desktop
.EXAMPLE
    .\executar.ps1 api
#>
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [ValidateSet("desktop", "api", "integrador")]
    [string]$App
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

# O integrador roda dentro da JVM do proprio Maven (exec:java). Mesmo ajuste do perfil
# "windows" do pom.xml: sockets AF_UNIX temporarios na pasta publica (ver README).
$env:MAVEN_OPTS = "$env:MAVEN_OPTS -Djdk.net.unixdomain.tmpdir=$env:PUBLIC".Trim()

Write-Host "Preparando os modulos de que '$App' depende..."
& .\mvnw.cmd -B -q -ntp -pl $App -am install -DskipTests
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

switch ($App) {
    "desktop"    { & .\mvnw.cmd -B -ntp -pl desktop javafx:run }
    "api"        { & .\mvnw.cmd -B -ntp -pl api spring-boot:run }
    "integrador" { & .\mvnw.cmd -B -ntp -pl integrador exec:java }
}
exit $LASTEXITCODE
