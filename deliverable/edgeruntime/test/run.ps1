$ErrorActionPreference = "Stop"

$moduleDir = Split-Path -Parent $PSScriptRoot
$moduleName = Split-Path -Leaf $moduleDir

Write-Host "[$moduleName] test"

$pom = $null
foreach ($candidate in @("$moduleDir\src\pom.xml", "$moduleDir\pom.xml")) {
    if (Test-Path $candidate) {
        $pom = $candidate
        break
    }
}

if ($pom) {
    mvn -f $pom test
    exit $LASTEXITCODE
}

if (Test-Path "$moduleDir\src\package.json") {
    npm --prefix "$moduleDir\src" test
    exit $LASTEXITCODE
}

Write-Host "No testable project found yet."
exit 1
