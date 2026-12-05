<#
.SYNOPSIS
    Compila o necessario e executa uma das aplicacoes do projeto.

.DESCRIPTION
    Primeiro instala no repositorio Maven local o POM pai e o modulo comum (sem rodar testes),
    porque o modulo executado depende deles. Depois inicia a aplicacao escolhida.

    - desktop    : janela JavaFX (banco SQLite em desktop\spd-desktop.db)
    - api        : http://localhost:8080/swagger-ui.html (precisa do MongoDB: docker compose up -d mongodb)
    - integrador : aplica no outro banco o que o desktop e a API publicam no canal crud-channel
                   (precisa do Redis, do MongoDB e do banco do desktop; o mesmo SPD_DB do desktop)

    Para ver a integracao, rode as tres aplicacoes ao mesmo tempo, cada uma em um terminal.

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

# As tres aplicacoes escrevem o log em UTF-8. Sem isto, o console do Windows (pagina 850)
# mostra os acentos dos logs trocados por outros simbolos.
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

# O integrador roda dentro da JVM do proprio Maven (exec:java). Mesmo ajuste do perfil
# "windows" do pom.xml: sockets AF_UNIX temporarios na pasta publica (ver README).
# O stdout.encoding faz o proprio Maven escrever em UTF-8, como as aplicacoes.
$env:MAVEN_OPTS = "$env:MAVEN_OPTS -Djdk.net.unixdomain.tmpdir=$env:PUBLIC -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8".Trim()

Write-Host "Preparando os modulos de que '$App' depende..."
# No Windows, uma aplicacao do projeto ja aberta trava os jars do repositorio Maven local, e o
# install falha ao substitui-los. Nesse caso (e so nele) segue com os modulos ja instalados.
# A saida (o Maven escreve os erros na saida padrao) so e mostrada se a falha for outra.
$saida = & .\mvnw.cmd -B -q -ntp -pl $App -am install -DskipTests | ForEach-Object { "$_" }
if ($LASTEXITCODE -ne 0) {
    if (($saida -join "`n") -match "Failed to install artifact") {
        Write-Warning ("Outra aplicacao do projeto esta aberta e usa os jars ja instalados; seguindo com eles. " +
            "Se voce alterou o codigo de comum, desktop ou api, feche as aplicacoes e rode de novo.")
    } else {
        $saida | Write-Host
        exit $LASTEXITCODE
    }
}

switch ($App) {
    "desktop"    { & .\mvnw.cmd -B -ntp -pl desktop javafx:run }
    "api"        { & .\mvnw.cmd -B -ntp -pl api spring-boot:run }
    "integrador" { & .\mvnw.cmd -B -ntp -pl integrador exec:java }
}
exit $LASTEXITCODE
