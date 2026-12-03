$ErrorActionPreference = "Stop"

$moduleDir = Split-Path -Parent $PSScriptRoot
$moduleName = Split-Path -Leaf $moduleDir

Write-Host "[$moduleName] package"

if (Test-Path "$moduleDir\script\Dockerfile") {
    docker build -t "$moduleName" "$moduleDir"
    exit $LASTEXITCODE
}

Write-Host "No Dockerfile found at script/Dockerfile."
exit 1
