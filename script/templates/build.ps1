$ErrorActionPreference = "Stop"

$moduleDir = Split-Path -Parent $PSScriptRoot
$moduleName = Split-Path -Leaf $moduleDir

Write-Host "[$moduleName] build"

if (Test-Path "$moduleDir\pom.xml") {
    mvn -f "$moduleDir\pom.xml" -DskipTests package
    exit $LASTEXITCODE
}

if (Test-Path "$moduleDir\src\package.json") {
    npm --prefix "$moduleDir\src" run build
    exit $LASTEXITCODE
}

Write-Host "No buildable project found yet."
exit 1
