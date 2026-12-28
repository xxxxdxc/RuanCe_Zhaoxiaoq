# Starts or stops one SConnect process. Mirrors script/deploy/run.sh.
#
#   .\run.ps1 start core
#   .\run.ps1 stop core
#   .\run.ps1 status
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [ValidateSet("start", "stop", "status")]
    [string]$Action,
    [Parameter(Position = 1)]
    [string]$Name
)

$ErrorActionPreference = "Stop"

$deployDir = $PSScriptRoot
$root = Split-Path -Parent (Split-Path -Parent $deployDir)
$logDir = Join-Path $deployDir "logs"
$pidDir = Join-Path $deployDir "pids"
New-Item -ItemType Directory -Force -Path $logDir, $pidDir | Out-Null

function Get-ProcessSpec([string]$processName) {
    switch ($processName) {
        "core"             { return @{ Pom = "$root\deliverable\core\src\pom.xml"; Module = "application"; Heap = "-Xms1g -Xmx2g" } }
        "edge"             { return @{ Pom = "$root\deliverable\edgeruntime\src\pom.xml"; Module = "application"; Heap = "-Xms512m -Xmx1g" } }
        "transport-http"   { return @{ Pom = "$root\deliverable\connectivity\src\pom.xml"; Module = "transport/http"; Heap = "-Xms256m -Xmx512m" } }
        "transport-mqtt-1" { return @{ Pom = "$root\deliverable\connectivity\src\pom.xml"; Module = "transport/mqtt"; Heap = "-Xms256m -Xmx512m" } }
        "transport-mqtt-2" { return @{ Pom = "$root\deliverable\connectivity\src\pom.xml"; Module = "transport/mqtt"; Heap = "-Xms256m -Xmx512m" } }
        "transport-coap"   { return @{ Pom = "$root\deliverable\connectivity\src\pom.xml"; Module = "transport/coap"; Heap = "-Xms256m -Xmx512m" } }
        "transport-lwm2m"  { return @{ Pom = "$root\deliverable\connectivity\src\pom.xml"; Module = "transport/lwm2m"; Heap = "-Xms256m -Xmx512m" } }
        "transport-snmp"   { return @{ Pom = "$root\deliverable\connectivity\src\pom.xml"; Module = "transport/snmp"; Heap = "-Xms256m -Xmx512m" } }
        default            { return $null }
    }
}

if ($Action -eq "status") {
    Get-ChildItem -Path $pidDir -Filter *.pid -ErrorAction SilentlyContinue | ForEach-Object {
        $processId = Get-Content $_.FullName
        $state = if (Get-Process -Id $processId -ErrorAction SilentlyContinue) { "running" } else { "stale" }
        Write-Host "$($_.BaseName) $state"
    }
    exit 0
}

$spec = Get-ProcessSpec $Name
if (-not $spec) {
    Write-Host "unknown process: $Name"
    exit 1
}

$pidFile = Join-Path $pidDir "$Name.pid"

if ($Action -eq "start") {
    if ((Test-Path $pidFile) -and (Get-Process -Id (Get-Content $pidFile) -ErrorAction SilentlyContinue)) {
        Write-Host "[$Name] already running"
        exit 0
    }

    $envFile = Join-Path $deployDir "env\$Name.env"
    if (-not (Test-Path $envFile)) {
        Write-Host "missing env file: $envFile"
        exit 1
    }

    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*#' -or $_ -notmatch '=') { return }
        $line = $_.Trim()
        $idx = $line.IndexOf('=')
        Set-Item -Path "Env:$($line.Substring(0, $idx))" -Value $line.Substring($idx + 1)
    }

    Write-Host "[$Name] starting (module $($spec.Module))"
    # git-commit-id cannot resolve HEAD in a linked worktree checkout (S1-004
    # run 8, defect D4b) and aborts the start. Skip the plugin there;
    # $env:MAVEN_GITCOMMITID_SKIP (true|false) overrides the detection.
    $gitcommitidArgs = @()
    if ($env:MAVEN_GITCOMMITID_SKIP -eq 'true') {
        $gitcommitidArgs = @('-Dmaven.gitcommitid.skip=true')
    } elseif ($null -eq $env:MAVEN_GITCOMMITID_SKIP -or $env:MAVEN_GITCOMMITID_SKIP -eq '') {
        $gitDir = & git -C $root rev-parse --absolute-git-dir 2>$null
        $commonDir = & git -C $root rev-parse --git-common-dir 2>$null
        if ($LASTEXITCODE -eq 0 -and $gitDir -and $commonDir) {
            if ([System.IO.Path]::IsPathRooted($commonDir)) {
                $commonPath = $commonDir
            } else {
                $commonPath = (Resolve-Path (Join-Path $root $commonDir)).Path
            }
            if (($gitDir -replace '/', '\') -ne ($commonPath -replace '/', '\')) {
                $gitcommitidArgs = @('-Dmaven.gitcommitid.skip=true')
            }
        }
    }
    $arguments = @(
        "-f", $spec.Pom, "-pl", $spec.Module, "spring-boot:run"
    ) + $gitcommitidArgs + @(
        "-Dspring-boot.run.jvmArguments=-XX:+UseZGC -XX:+ExitOnOutOfMemoryError $($spec.Heap)"
    )
    $proc = Start-Process -FilePath "mvn" -ArgumentList $arguments -NoNewWindow -PassThru `
        -RedirectStandardOutput (Join-Path $logDir "$Name.log") `
        -RedirectStandardError (Join-Path $logDir "$Name.err.log")
    Set-Content -Path $pidFile -Value $proc.Id
} else {
    if (-not (Test-Path $pidFile)) {
        Write-Host "[$Name] not running"
        exit 0
    }
    Stop-Process -Id (Get-Content $pidFile) -Force -ErrorAction SilentlyContinue
    Remove-Item $pidFile -Force
    Write-Host "[$Name] stopped"
}
