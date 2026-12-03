# Stops the dependency layer. Volumes are kept; pass -RemoveVolumes to drop the
# state as well.
param(
    [switch]$RemoveVolumes
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$compose = Join-Path $root "script\deploy\compose.yml"

Write-Host "[deploy] stopping dependency layer"

if ($RemoveVolumes) {
    docker compose -f $compose down --remove-orphans --volumes
} else {
    docker compose -f $compose down --remove-orphans
}

exit $LASTEXITCODE
