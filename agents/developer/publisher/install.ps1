# Provision a new, disabled service only. Never grants access to Agent worktrees.
#Requires -RunAsAdministrator
#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Python,
    [Parameter(Mandatory)][string]$LeaderSid,
    [Parameter(Mandatory)][string]$DispatcherSid,
    [Parameter(Mandatory)][string]$ObserverSid
)
$ErrorActionPreference = 'Stop'
$root = 'C:\SConnectDevelopment'
$name = 'SConnectDevelopment'
$account = "NT SERVICE\$name"
$Python = (Resolve-Path -LiteralPath $Python).Path
$script = Join-Path $PSScriptRoot 'windows_service.py'
if ((Test-Path -LiteralPath $root) -or (Get-Service -Name $name -ErrorAction SilentlyContinue)) {
    throw 'Existing service or host directory. Stop and inspect before proceeding.'
}
$owners = @{leader=$LeaderSid; dispatcher=$DispatcherSid; observer=$ObserverSid}
if (($owners.Values | Sort-Object -Unique).Count -ne 3) { throw 'Separate principals required' }
foreach ($sid in $owners.Values) {
    if ($sid -notmatch '^S-1-5-21-[0-9-]+$') { throw 'Expected dedicated user SID' }
    [void]([System.Security.Principal.SecurityIdentifier]::new($sid).Translate([System.Security.Principal.NTAccount]))
}
& $Python -I -B -c 'import win32pipe, win32serviceutil, servicemanager, cryptography'
if ($LASTEXITCODE) { throw 'Missing isolated machine runtime' }
function Invoke-CheckedNative([string]$Tool,[string[]]$Arguments) {
    & $Tool @Arguments
    if ($LASTEXITCODE) { throw "Failed $Tool. Keep disabled and inspect partial provisioning." }
}
$sc = "$env:SystemRoot\System32\sc.exe"
$acl = "$env:SystemRoot\System32\icacls.exe"
$command = '"{0}" -I -B "{1}"' -f $Python,$script
New-Service -Name $name -BinaryPathName $command -StartupType Disabled | Out-Null
Invoke-CheckedNative $sc @('config',$name,'obj=',$account,'password=','')
Invoke-CheckedNative $sc @('sidtype',$name,'unrestricted')
$svc = ([System.Security.Principal.NTAccount]::new($account)).Translate([System.Security.Principal.SecurityIdentifier]).Value
New-Item -ItemType Directory -Path $root | Out-Null
Invoke-CheckedNative $acl @($root,'/inheritance:r','/grant:r','*S-1-5-18:(OI)(CI)F','*S-1-5-32-544:(OI)(CI)F',"*$($svc):(OI)(CI)RX")
foreach ($folder in 'state','leader','observer','dispatcher') {
    $path = Join-Path $root $folder
    New-Item -ItemType Directory -Path $path | Out-Null
    $writer = if ($folder -eq 'state') { $svc } else { $owners[$folder] }
    Invoke-CheckedNative $acl @($path,'/grant:r',"*$($writer):(OI)(CI)M")
}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'host.example.json') -Destination "$root\host.json"
Invoke-CheckedNative $acl @($root,'/setowner','*S-1-5-32-544','/T')
Write-Output "Disabled service SID $svc. Inspect account, binaries, owners, inherited ACL and configuration before activation."
