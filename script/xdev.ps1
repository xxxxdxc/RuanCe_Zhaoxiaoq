# SConnect - development mode on the host (PowerShell mirror of
# script/xdev.sh).
#
#   pwsh script/xdev.ps1 check
#   pwsh script/xdev.ps1 up [-All] [-SkipWebconsole]
#   pwsh script/xdev.ps1 status | logs <process> | down
#
# Process control is delegated to script/deploy/run.sh, so the JVM command lines,
# pid files and logs stay defined in exactly one place. That means this script
# needs bash: on Windows use WSL (`wsl bash -lc ...`) or Git Bash.

[CmdletBinding()]
param(
    [Parameter(Position = 0)][string]$Command = 'check',
    [Parameter(Position = 1)][string]$Target = '',
    [switch]$All,
    [switch]$SkipWebconsole
)

$env:SX_TAG = 'xdev'
. (Join-Path $PSScriptRoot '_deploy-common.ps1')

# Always the development instance: 292xx, project sconnect_dev.
Import-Config
Set-Profile 'dev'

$RunScript = Join-Path $SxDeploy 'run.sh'
$ConsolePid = Join-Path $SxPidDir 'webconsole.pid'
$ConsoleLog = Join-Path $SxLogDir 'webconsole.log'

function Get-Processes {
    if ($All) {
        return @('core', 'transport-http', 'transport-mqtt-1', 'transport-mqtt-2', 'transport-coap',
                 'transport-lwm2m', 'transport-snmp',
                 'integration-executor', 'edge', 'report')
    }
    return @('core', 'transport-http', 'transport-mqtt-1', 'integration-executor')
}

function Invoke-Check {
    Assert-Docker
    Import-Config
    foreach ($tool in @('java', 'mvn', 'bash')) {
        if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) { Stop-WithError "$tool not found" }
    }
    if (Get-Command pnpm -ErrorAction SilentlyContinue) { Write-Log "pnpm: $(pnpm --version)" }
    else { Write-Warn 'pnpm not found - the web console dev server will be skipped' }

    if (Test-InfraHealthy) { Write-Log 'infrastructure: healthy' }
    elseif (Test-InfraRunning) { Write-Warn 'infrastructure: starting or unhealthy' }
    else { Write-Warn "infrastructure: NOT running - run 'pwsh script/xinfra.ps1 up' first" }
    Write-Log "current application mode: $(Get-Mode)"
}

function Start-Console {
    if ($SkipWebconsole) { return }
    if (-not (Get-Command pnpm -ErrorAction SilentlyContinue)) { Write-Warn 'pnpm missing - web console not started'; return }
    Write-Log "starting web console dev server on :$($env:WEBCONSOLE_PORT)"
    $env:VITE_XY_TARGET = "http://localhost:$($env:CORE_HTTP_PORT)"
    $env:PORT = $env:WEBCONSOLE_PORT
    Push-Location (Join-Path $SxRoot 'deliverable/webconsole/src')
    $proc = Start-Process -FilePath 'pnpm' -ArgumentList '-F', 'webconsole', 'dev' `
        -RedirectStandardOutput $ConsoleLog -RedirectStandardError "$ConsoleLog.err" -PassThru -WindowStyle Hidden
    Pop-Location
    Set-Content -Path $ConsolePid -Value $proc.Id -NoNewline
}

function Invoke-Up {
    Assert-Not-Mode 'containers' "container mode is running - stop it first: pwsh script/xcontainers.ps1 down"
    Invoke-Check
    Assert-Infra
    foreach ($name in Get-Processes) {
        Write-Log "starting $name"
        & bash $RunScript start $name
    }
    Start-Console
    Set-Mode 'dev'
    if (Wait-Http -Url "http://localhost:$($env:CORE_HTTP_PORT)/actuator/health" -Tries 120 -GapSec 3) {
        Write-Log "core is up: http://localhost:$($env:CORE_HTTP_PORT)"
    } else {
        Write-Warn "core did not answer yet - check: pwsh script/xdev.ps1 logs core"
    }
}

function Invoke-Down {
    Import-Config
    $list = Get-Processes
    [array]::Reverse($list)
    foreach ($name in $list) {
        & bash $RunScript stop $name
    }
    if (Test-Path $ConsolePid) {
        Stop-Process -Id (Get-Content $ConsolePid) -Force -ErrorAction SilentlyContinue
        Remove-Item $ConsolePid -Force -ErrorAction SilentlyContinue
        Write-Log 'webconsole stopped'
    }
    Clear-Mode 'dev'
}

switch ($Command) {
    'check'  { Invoke-Check }
    'up'     { Invoke-Up }
    'status' {
        Import-Config
        & bash $RunScript status
        if (Test-Path $ConsolePid) { Write-Log "webconsole running (pid $(Get-Content $ConsolePid))" }
        else { Write-Log 'webconsole stopped' }
        Write-Log "mode file says: $(Get-Mode)"
    }
    'logs'   {
        Import-Config
        if (-not $Target) { Stop-WithError 'usage: pwsh script/xdev.ps1 logs <process>' }
        if ($Target -eq 'webconsole') { Get-Content $ConsoleLog -Wait -Tail 50 }
        else { Get-Content (Join-Path $SxLogDir "$Target.log") -Wait -Tail 50 }
    }
    'down'   { Invoke-Down }
    default  { Show-Layers }
}
