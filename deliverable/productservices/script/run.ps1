$ErrorActionPreference = "Stop"

$moduleDir = Split-Path -Parent $PSScriptRoot
$moduleName = Split-Path -Leaf $moduleDir

Write-Host "[$moduleName] development mode"
Write-Host "config: $moduleDir\config\dev"

if (Test-Path "$moduleDir\pom.xml") {
    mvn -f "$moduleDir\pom.xml" spring-boot:run
    exit $LASTEXITCODE
}

if (Test-Path "$moduleDir\src\package.json") {
    npm --prefix "$moduleDir\src" run dev
    exit $LASTEXITCODE
}

Write-Host "No runnable project found yet."
exit 1
