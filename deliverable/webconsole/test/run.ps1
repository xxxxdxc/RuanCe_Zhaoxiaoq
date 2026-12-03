$ErrorActionPreference = "Stop"

$moduleDir = Split-Path -Parent $PSScriptRoot
$moduleName = Split-Path -Leaf $moduleDir

Write-Host "[$moduleName] test"

if (Test-Path "$moduleDir\pom.xml") {
    mvn -f "$moduleDir\pom.xml" test
    exit $LASTEXITCODE
}

if (Test-Path "$moduleDir\src\package.json") {
    npm --prefix "$moduleDir\src" test
    exit $LASTEXITCODE
}

Write-Host "No testable project found yet."
exit 1
