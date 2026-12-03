$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

foreach ($module in @("core", "connectivity", "webconsole", "edgeruntime")) {
    Write-Host "=== $module ==="
    & "$root\deliverable\$module\script\package.ps1"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
