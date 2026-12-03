# Shared helpers for xinfra.ps1 / xcontainers.ps1 / xdev.ps1 (PowerShell mirror
# of script/_deploy-common.sh). Dot-source it, never run it.

$SxRoot      = Split-Path -Parent $PSScriptRoot
$SxDeploy    = Join-Path $SxRoot 'script/deploy'
$SxEnvDir    = Join-Path $SxDeploy 'env'
$SxGenerated = Join-Path $SxDeploy '.generated/env'
$SxRuntime   = Join-Path $SxDeploy '.runtime'
$SxModeFile  = Join-Path $SxRuntime 'mode'
$SxLogDir    = Join-Path $SxDeploy 'logs'
$SxPidDir    = Join-Path $SxDeploy 'pids'

foreach ($dir in @($SxGenerated, $SxRuntime, $SxLogDir, $SxPidDir)) {
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
}

function Write-Log  { param([string]$Message) Write-Host "[$($env:SX_TAG)] $Message" }
function Write-Warn { param([string]$Message) Write-Warning "[$($env:SX_TAG)] $Message" }
function Stop-WithError { param([string]$Message) Write-Error "[$($env:SX_TAG)] $Message"; exit 1 }

# Expands bash-style defaults, including the nested ones used in env/*.env:
#   ${CORE_HTTP_PORT:-28080}
#   ${INFRA_KAFKA_HOSTS:-localhost:${INFRA_KAFKA1_PORT:-9092},...}
function Expand-BashDefault {
    param([string]$Value)
    $pattern = '\$\{([A-Za-z_][A-Za-z0-9_]*):-([^${}]*)\}'
    for ($i = 0; $i -lt 10; $i++) {
        $next = [regex]::Replace($Value, $pattern, {
            param($m)
            $name = $m.Groups[1].Value
            $default = $m.Groups[2].Value
            $current = [Environment]::GetEnvironmentVariable($name)
            if ([string]::IsNullOrEmpty($current)) { $default } else { $current }
        })
        if ($next -eq $Value) { break }
        $Value = $next
    }
    return $Value
}

function Import-EnvFile {
    param([string]$Path)
    if (-not (Test-Path $Path)) { Stop-WithError "missing env file: $Path" }
    foreach ($line in Get-Content $Path) {
        if ($line -match '^\s*#') { continue }
        if ($line -match '^([A-Za-z_][A-Za-z0-9_]*)=(.*)$') {
            $value = Expand-BashDefault $Matches[2]
            [Environment]::SetEnvironmentVariable($Matches[1], $value)
        }
    }
}

$SxAccountFile = Join-Path $SxRoot 'script/xaccount'

function Import-Account {
    if (-not (Test-Path $SxAccountFile)) {
        Stop-WithError 'missing script/xaccount - run: cp script/xaccount.example script/xaccount'
    }
    Import-EnvFile $SxAccountFile
}

function Import-Config {
    Import-Account
    Import-EnvFile (Join-Path $SxDeploy 'deploy.env')
}

# Two independent instances: containers (282xx, project sconnect) and dev
# (292xx, project sconnect_dev). Each has its own complete infrastructure.
function Set-Profile {
    param([ValidateSet('containers', 'dev')][string]$Profile)
    $prefix = if ($Profile -eq 'containers') { 'C' } else { 'D' }
    $env:SX_PROFILE = $Profile
    $env:COMPOSE_PROJECT_NAME = [Environment]::GetEnvironmentVariable("${prefix}_PROJECT")
    $env:INFRA_NETWORK = [Environment]::GetEnvironmentVariable("${prefix}_NETWORK")
    foreach ($name in @('CORE_HTTP_PORT', 'WEBCONSOLE_PORT', 'TRANSPORT_HTTP_PORT',
                        'TRANSPORT_MQTT1_HTTP_PORT', 'TRANSPORT_COAP_HTTP_PORT',
                        'TRANSPORT_LWM2M_HTTP_PORT', 'TRANSPORT_SNMP_HTTP_PORT',
                        'TRANSPORT_MQTT2_HTTP_PORT', 'SWAGGER_PORT', 'EDGE_HTTP_PORT',
                        'EXECUTOR_HTTP_PORT', 'REPORT_HTTP_PORT', 'MQTT1_BIND_PORT',
                        'MQTT2_BIND_PORT', 'EDGE_MQTT_BIND_PORT', 'INFRA_PG_PORT',
                        'INFRA_REDIS_PORT', 'INFRA_ZOOKEEPER_PORT', 'INFRA_CASSANDRA_PORT',
                        'INFRA_KAFKA1_PORT', 'INFRA_KAFKA2_PORT', 'INFRA_KAFKA3_PORT',
                        'INFRA_SMTP_PORT', 'INFRA_MAILPIT_UI_PORT')) {
        $value = [Environment]::GetEnvironmentVariable("${prefix}_$name")
        if ($value) { [Environment]::SetEnvironmentVariable($name, $value) }
    }
}

function Assert-Docker {
    & docker info *> $null
    if ($LASTEXITCODE -ne 0) { Stop-WithError 'docker engine unreachable (is Docker Desktop running?)' }
}

function Invoke-ComposeInfra {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    & docker compose --project-directory $SxDeploy -f (Join-Path $SxDeploy 'infra.yml') @Arguments
}

function Invoke-ComposeApp {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    & docker compose --project-directory $SxDeploy -f (Join-Path $SxDeploy 'app.yml') @Arguments
}

# --- mode lock -------------------------------------------------------------
function Get-Mode { if (Test-Path $SxModeFile) { (Get-Content $SxModeFile -Raw).Trim() } else { '' } }
function Set-Mode { param([string]$Mode) Set-Content -Path $SxModeFile -Value $Mode -NoNewline }
function Clear-Mode { param([string]$Mode) if ((Get-Mode) -eq $Mode) { Remove-Item $SxModeFile -Force -ErrorAction SilentlyContinue } }
function Assert-Not-Mode { param([string]$Mode, [string]$Message) if ((Get-Mode) -eq $Mode) { Stop-WithError $Message } }

# --- probes ----------------------------------------------------------------
function Test-Port {
    param([int]$Port, [int]$TimeoutMs = 500)
    try {
        $client = New-Object System.Net.Sockets.TcpClient
        $task = $client.ConnectAsync('127.0.0.1', $Port)
        if (-not $task.Wait($TimeoutMs)) { $client.Dispose(); return $false }
        $client.Dispose(); return $true
    } catch { return $false }
}

function Test-Http {
    param([string]$Url, [int]$TimeoutSec = 5)
    try {
        $r = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec $TimeoutSec
        return $r.StatusCode -ge 200 -and $r.StatusCode -lt 400
    } catch { return $false }
}

function Wait-Http {
    param([string]$Url, [int]$Tries = 60, [int]$GapSec = 2)
    for ($i = 0; $i -lt $Tries; $i++) {
        if (Test-Http -Url $Url -TimeoutSec 3) { return $true }
        Start-Sleep -Seconds $GapSec
    }
    return $false
}

function Get-InfraContainer { param([string]$Name) "{0}-{1}-1" -f $env:COMPOSE_PROJECT_NAME, $Name }

function Test-InfraRunning {
    $names = @('postgres', 'redis', 'zookeeper', 'cassandra', 'kafka-1', 'kafka-2', 'kafka-3') |
        ForEach-Object { Get-InfraContainer $_ }
    $running = & docker ps --format '{{.Names}}'
    foreach ($n in $names) { if ($running -notcontains $n) { return $false } }
    return $true
}

function Test-InfraHealthy {
    foreach ($name in @('postgres', 'redis', 'zookeeper', 'cassandra', 'kafka-1', 'kafka-2', 'kafka-3')) {
        $c = Get-InfraContainer $name
        $status = (& docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' $c 2>$null)
        if ($LASTEXITCODE -ne 0) { return $false }
        if ($status -and $status.Trim() -notin @('healthy', 'none')) { return $false }
    }
    return $true
}

function Assert-Infra {
    if (-not (Test-InfraRunning)) { Stop-WithError "infrastructure is not up - run: pwsh script/xinfra.ps1 up" }
    for ($i = 0; $i -lt 60; $i++) {
        if (Test-InfraHealthy) { return }
        Start-Sleep -Seconds 2
    }
    Stop-WithError "infrastructure is not healthy - run: pwsh script/xinfra.ps1 status"
}

function Show-Layers {
    @'
layers:
  infrastructure  pwsh script/xinfra.ps1       check|up|status|logs|down|reset|seed
  containers      pwsh script/xcontainers.ps1  check|render|build|up|status|logs|smoke|down
  development     pwsh script/xdev.ps1         check|up|status|logs|down
'@ | Write-Host
}
