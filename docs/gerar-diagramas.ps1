<#
.SYNOPSIS
    Gera os SVG de docs\diagramas a partir dos arquivos .puml (PlantUML).

.DESCRIPTION
    Baixa o PlantUML do Maven Central pelo Maven Wrapper (uma vez, para target\ferramentas)
    e converte todos os .puml. Nao precisa de Graphviz: o PlantUML 1.2026.10 desenha todos os
    diagramas sem ele, inclusive as linhas retas ("linetype ortho") do diagrama de componentes.
    Rode de novo sempre que alterar um .puml e versione o .svg junto.

.EXAMPLE
    .\docs\gerar-diagramas.ps1
#>
$ErrorActionPreference = "Stop"

$raiz = Split-Path -Parent $PSScriptRoot
$versao = "1.2026.10"
$ferramentas = Join-Path $raiz "target\ferramentas"
$jar = Join-Path $ferramentas "plantuml-$versao.jar"

if (-not (Test-Path $jar)) {
    & (Join-Path $raiz "mvnw.cmd") -B -q -ntp -N -f (Join-Path $raiz "pom.xml") dependency:copy `
        "-Dartifact=net.sourceforge.plantuml:plantuml:$versao" "-DoutputDirectory=$ferramentas"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

$diagramas = Join-Path $PSScriptRoot "diagramas"
& java -jar $jar -tsvg -charset UTF-8 -failfast2 (Join-Path $diagramas "*.puml")
exit $LASTEXITCODE
