# Starts the dependency layer. Mirrors script/deploy/up.sh; kept for parity with
# the shell entry point so both platforms expose the same commands.
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$compose = Join-Path $root "script\deploy\compose.yml"

Write-Host "[deploy] starting dependency layer"
docker compose -f $compose up -d --wait
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "[deploy] services"
docker compose -f $compose ps
exit $LASTEXITCODE
