# Runs the end-to-end smoke test. Mirrors script/deploy/smoke.sh and delegates to
# bash when it is available, so both platforms share one assertion set.
param(
    [switch]$ProvisionEdge
)

$ErrorActionPreference = "Stop"

$smoke = Join-Path $PSScriptRoot "smoke.sh"
if (-not (Test-Path $smoke)) {
    Write-Host "missing $smoke"
    exit 1
}

$bash = Get-Command bash -ErrorAction SilentlyContinue
if (-not $bash) {
    Write-Host "bash not found; run script/deploy/smoke.sh from WSL instead"
    exit 1
}

$arguments = @($smoke)
if ($ProvisionEdge) { $arguments += "--provision-edge" }

& $bash.Source @arguments
exit $LASTEXITCODE
