$ErrorActionPreference = "Stop"

$moduleDir = Split-Path -Parent $PSScriptRoot
$moduleName = Split-Path -Leaf $moduleDir

Write-Host "[$moduleName] development mode"
Write-Host "config: $moduleDir\config\dev"

$pom = $null
foreach ($candidate in @("$moduleDir\src\pom.xml", "$moduleDir\pom.xml")) {
    if (Test-Path $candidate) {
        $pom = $candidate
        break
    }
}

if ($pom) {
    mvn -f $pom spring-boot:run
    exit $LASTEXITCODE
}

if (Test-Path "$moduleDir\src\package.json") {
    npm --prefix "$moduleDir\src" run dev
    exit $LASTEXITCODE
}

Write-Host "No runnable project found yet."
exit 1
