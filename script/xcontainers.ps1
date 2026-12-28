# SConnect - application layer in containers (PowerShell mirror of
# script/xcontainers.sh).
#
#   pwsh script/xcontainers.ps1 check
#   pwsh script/xcontainers.ps1 render      # regenerate .generated/env/*.env
#   pwsh script/xcontainers.ps1 build       # jars -> app image, dist -> console image
#   pwsh script/xcontainers.ps1 up [-Build] [-Seed]
#   pwsh script/xcontainers.ps1 status | logs [service] | smoke | down

[CmdletBinding()]
param(
    [Parameter(Position = 0)][string]$Command = 'check',
    [Parameter(Position = 1)][string]$Target = '',
    [switch]$Build,
    [switch]$Seed
)

$env:SX_TAG = 'xcontainers'
. (Join-Path $PSScriptRoot '_deploy-common.ps1')

# Always the demo instance: 282xx, project sconnect.
Import-Config
Set-Profile 'containers'

$Services = @('core', 'edge', 'integration-executor', 'report', 'transport-http',
              'transport-mqtt-1', 'transport-mqtt-2', 'transport-coap',
              'transport-lwm2m', 'transport-snmp')

$JarDirs = @{
    'core'                 = 'deliverable/core/src/application/target'
    'integration-executor' = 'deliverable/core/src/integration/executor/target'
    'report'               = 'deliverable/core/src/report/target'
    'edge'                 = 'deliverable/edgeruntime/src/application/target'
    'transport-http'       = 'deliverable/connectivity/src/transport/http/target'
    'transport-mqtt-1'     = 'deliverable/connectivity/src/transport/mqtt/target'
    'transport-mqtt-2'     = 'deliverable/connectivity/src/transport/mqtt/target'
    'transport-coap'       = 'deliverable/connectivity/src/transport/coap/target'
    'transport-lwm2m'      = 'deliverable/connectivity/src/transport/lwm2m/target'
    'transport-snmp'       = 'deliverable/connectivity/src/transport/snmp/target'
}

function Test-JarsReady {
    foreach ($svc in $Services) {
        $dir = Join-Path $SxRoot $JarDirs[$svc]
        if (-not (Get-ChildItem -Path $dir -Filter '*-boot.jar' -ErrorAction SilentlyContinue)) { return $false }
    }
    return $true
}

function Invoke-Render {
    Import-Config
    foreach ($svc in $Services) {
        $saved = @{}
        foreach ($override in @{ INFRA_DB_HOST = 'postgres'; INFRA_CASSANDRA_HOST = 'cassandra'
                                 INFRA_REDIS_HOST = 'redis'; INFRA_ZOOKEEPER_HOST = 'zookeeper'
                                 INFRA_KAFKA_HOSTS = 'kafka-1:29092,kafka-2:29092,kafka-3:29092'
                                 CORE_RPC_HOST = 'core' }.GetEnumerator()) {
            $saved[$override.Key] = [Environment]::GetEnvironmentVariable($override.Key)
            [Environment]::SetEnvironmentVariable($override.Key, $override.Value)
        }
        Import-EnvFile (Join-Path $SxEnvDir "$svc.env")
        $lines = [Environment]::GetEnvironmentVariables().GetEnumerator() |
            Where-Object { $_.Name -notin @('PWD', 'HOME', 'HOSTNAME', 'PATH', 'SHELL', 'USER', 'LOGNAME') } |
            Sort-Object Name |
            ForEach-Object { "$($_.Name)=$($_.Value)" }
        $lines | Set-Content -Path (Join-Path $SxGenerated "$svc.env")
        foreach ($k in $saved.Keys) { [Environment]::SetEnvironmentVariable($k, $saved[$k]) }
        Write-Log "env rendered: .generated/env/$svc.env"
    }
}

function Invoke-Check {
    Assert-Docker
    Import-Config
    if (Test-JarsReady) { Write-Log 'boot jars:      present' }
    else { Write-Warn "boot jars:      MISSING - run 'bash script/build.sh' first" }

    foreach ($image in @($env:APP_IMAGE, $env:WEBCONSOLE_IMAGE)) {
        & docker image inspect $image *> $null
        if ($LASTEXITCODE -eq 0) { Write-Log "image ok:       $image" }
        else { Write-Log "image build:    $image (see 'build')" }
    }
    if (Test-InfraHealthy) { Write-Log 'infrastructure: healthy' }
    elseif (Test-InfraRunning) { Write-Warn 'infrastructure: starting or unhealthy' }
    else { Write-Warn "infrastructure: NOT running - run 'pwsh script/xinfra.ps1 up' first" }
    Write-Log "current application mode: $(Get-Mode)"
}

function Invoke-Build {
    Import-Config
    if (-not (Test-JarsReady)) { Stop-WithError "boot jars missing - run 'bash script/build.sh' first" }

    Write-Log "building $($env:APP_IMAGE)"
    # JRE_IMAGE must be handed to the build explicitly: the Dockerfile default
    # is 21-jre, the configuration pins 25-jre (S1-004 run 8, defect D1).
    & docker build --build-arg "JRE_IMAGE=$($env:JRE_IMAGE)" -f (Join-Path $SxDeploy 'image/app.Dockerfile') -t $env:APP_IMAGE $SxRoot
    if ($LASTEXITCODE -ne 0) { Stop-WithError 'app image build failed' }

    $dist = Join-Path $SxRoot 'deliverable/webconsole/src/apps/console/dist'
    if (-not (Test-Path $dist)) {
        if (Get-Command pnpm -ErrorAction SilentlyContinue) {
            Write-Log 'building the web console (pnpm build:sconnect)'
            Push-Location (Join-Path $SxRoot 'deliverable/webconsole/src')
            & pnpm install --frozen-lockfile
            & pnpm run build:sconnect
            Pop-Location
        } else {
            Write-Warn 'pnpm not found - skipping the web console image'
            return
        }
    }
    Write-Log "building $($env:WEBCONSOLE_IMAGE)"
    & docker build -f (Join-Path $SxDeploy 'image/webconsole.Dockerfile') -t $env:WEBCONSOLE_IMAGE $SxRoot
}

function Invoke-Up {
    Assert-Not-Mode 'dev' "development mode is running - stop it first: pwsh script/xdev.ps1 down"
    Invoke-Check
    Assert-Infra

    & docker image inspect $env:APP_IMAGE *> $null
    if ($Build -or $LASTEXITCODE -ne 0) { Invoke-Build }

    Invoke-Render
    # schema first, otherwise core crash-loops and --wait fails
    if ($Seed) { & bash (Join-Path $PSScriptRoot 'xinfra.sh') seed }

    Write-Log 'starting application containers'
    Invoke-ComposeApp up -d --wait --wait-timeout 600
    Set-Mode 'containers'
    Invoke-ComposeApp ps

    if (Wait-Http -Url "http://localhost:$($env:CORE_HTTP_PORT)/actuator/health" -Tries 60 -GapSec 3) {
        Write-Log "core is up: http://localhost:$($env:CORE_HTTP_PORT)"
    } else {
        Write-Warn "core did not answer on http://localhost:$($env:CORE_HTTP_PORT)/actuator/health"
    }
}

function Invoke-Smoke {
    Import-Config
    $failed = 0
    $targets = @(
        @{ Url = "http://localhost:$($env:CORE_HTTP_PORT)/actuator/health"; Name = 'core health' },
        @{ Url = "http://localhost:$($env:TRANSPORT_HTTP_PORT)/actuator/health"; Name = 'http transport health' },
        @{ Url = "http://localhost:$($env:WEBCONSOLE_PORT)/healthz-web"; Name = 'web console front door' },
        @{ Url = "http://localhost:$($env:SWAGGER_PORT)/"; Name = 'swagger ui' }
    )
    foreach ($t in $targets) {
        if (Test-Http -Url $t.Url) { Write-Log "ok   $($t.Name)" }
        else { Write-Warn "fail $($t.Name) ($($t.Url))"; $failed = 1 }
    }
    if ($failed) { Stop-WithError 'smoke failed' }
    Write-Log 'smoke passed'
}

switch ($Command) {
    'check'  { Invoke-Check }
    'render' { Invoke-Render }
    'build'  { Invoke-Build }
    'up'     { Invoke-Up }
    'status' { Import-Config; Invoke-ComposeApp ps; Write-Log "mode file says: $(Get-Mode)" }
    'logs'   { Import-Config; if ($Target) { Invoke-ComposeApp logs -f --tail=50 $Target } else { Invoke-ComposeApp logs -f --tail=50 } }
    'smoke'  { Invoke-Smoke }
    'down'   { Import-Config; Invoke-ComposeApp down; Clear-Mode 'containers' }
    default  { Show-Layers }
}
