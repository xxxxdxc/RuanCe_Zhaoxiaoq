# SConnect - infrastructure layer (PowerShell mirror of script/xinfra.sh).
#
#   pwsh script/xinfra.ps1 check
#   pwsh script/xinfra.ps1 up [-AdoptLegacy]
#   pwsh script/xinfra.ps1 status | logs [service] | down | reset [-Up] [-Seed] | seed

[CmdletBinding()]
param(
    [Parameter(Position = 0)][string]$Command = 'check',
    [Parameter(Position = 1)][string]$Target = '',
    [ValidateSet('containers', 'dev')][string]$Profile = 'containers',
    [switch]$AdoptLegacy,
    [switch]$Up,
    [switch]$Seed
)

$env:SX_TAG = 'xinfra'
. (Join-Path $PSScriptRoot '_deploy-common.ps1')

Import-Config
Set-Profile $Profile

function Invoke-LegacyAdoption {
    $legacy = 'sconnect-stack'
    $containers = & docker ps -aq --filter "label=com.docker.compose.project=$legacy"
    $volumes = & docker volume ls -q --filter "label=com.docker.compose.project=$legacy"
    $networks = & docker network ls -q --filter "label=com.docker.compose.project=$legacy"
    if (-not $containers -and -not $volumes -and -not $networks) {
        Write-Log "no legacy '$legacy' project found"
        return
    }
    Write-Warn "removing legacy project '$legacy' (containers + volumes + network)"
    if ($containers) { & docker rm -f @containers *> $null }
    if ($volumes) { & docker volume rm @volumes *> $null }
    if ($networks) { & docker network rm @networks *> $null }
}

function Invoke-Check {
    Assert-Docker
    Import-Config
    Write-Log "compose project: $($env:COMPOSE_PROJECT_NAME)"
    Write-Log "network:         $($env:INFRA_NETWORK)"

    foreach ($image in @('postgres:16-alpine', 'redis:7-alpine', 'zookeeper:3.9', 'cassandra:4.1',
                         'apache/kafka:3.9.0', 'axllent/mailpit:v1.20')) {
        & docker image inspect $image *> $null
        if ($LASTEXITCODE -eq 0) { Write-Log "image ok:        $image" }
        else { Write-Warn "image missing (pulled by 'up'): $image" }
    }
    if (Test-InfraRunning) { Write-Log 'state:           running' } else { Write-Log 'state:           stopped' }
}

function Invoke-Up {
    if ($AdoptLegacy) { Invoke-LegacyAdoption }
    Invoke-Check
    Write-Log 'starting infrastructure'
    Invoke-ComposeInfra up -d --wait --wait-timeout 300
    Invoke-ComposeInfra ps
}

function Invoke-Status {
    Import-Config
    Invoke-ComposeInfra ps
    if (Test-InfraHealthy) { Write-Log 'infrastructure: healthy' }
    elseif (Test-InfraRunning) { Write-Log 'infrastructure: starting or unhealthy' }
    else { Write-Log 'infrastructure: not running' }
    Write-Log "application mode: $(Get-Mode)"
}

function Invoke-Seed {
    Import-Config
    Assert-Infra
    $appDir = Join-Path $SxRoot 'deliverable/core/src/application'
    if (-not (Test-Path (Join-Path $appDir 'target/classes'))) {
        Write-Log 'core is not compiled yet - building it first'
        & bash (Join-Path $SxRoot 'deliverable/core/script/build.sh')
        if ($LASTEXITCODE -ne 0) { Stop-WithError 'core build failed' }
    }
    Write-Log "running installer (schema + demo data) against localhost:$($env:INFRA_PG_PORT)"
    $env:SC_ENV_FILE = Join-Path $SxEnvDir 'core.env'
    & bash (Join-Path $SxDeploy 'install.sh')
}

switch ($Command) {
    'check'  { Invoke-Check }
    'up'     { Invoke-Up }
    'status' { Invoke-Status }
    'logs'   { Import-Config; if ($Target) { Invoke-ComposeInfra logs -f --tail=50 $Target } else { Invoke-ComposeInfra logs -f --tail=50 } }
    'down'   { Import-Config; Invoke-ComposeInfra down; Clear-Mode 'containers'; Clear-Mode 'dev' }
    'reset'  {
        Import-Config
        Write-Warn 'deleting data volumes - the database will be empty'
        Invoke-ComposeInfra down -v --remove-orphans
        Clear-Mode 'containers'; Clear-Mode 'dev'
        if ($Up) { Invoke-Up; if ($Seed) { Invoke-Seed } }
        else { Write-Log 'next: pwsh script/xinfra.ps1 up ; pwsh script/xinfra.ps1 seed' }
    }
    'seed'   { Invoke-Seed }
    default  { Show-Layers }
}
