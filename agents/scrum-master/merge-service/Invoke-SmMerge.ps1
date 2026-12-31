#Requires -Version 7.5
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$ServiceSid,
    [Parameter(Mandatory)][int]$Pr,
    [Parameter(Mandatory)][string]$HeadSha,
    [Parameter(Mandatory)][string]$BaseSha,
    [Parameter(Mandatory)][string]$TestedSha,
    [Parameter(Mandatory)][string]$BuildId,
    [Parameter(Mandatory)][string]$ArtifactHash
)

$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/service-core.ps1"
try {
    if (!$IsWindows) { throw 'windows_required' }
    $request = @{ pr = $Pr; head_sha = $HeadSha; base_sha = $BaseSha; tested_sha = $TestedSha
        build_id = $BuildId; artifact_hash = $ArtifactHash }
    Assert-SmRequest $request
    Add-Type -Path "$PSScriptRoot/LocalPipe.cs"
    $rights = [IO.Pipes.PipeAccessRights]::ReadWrite -bor [IO.Pipes.PipeAccessRights]::Synchronize
    $client = [IO.Pipes.NamedPipeClientStream]::new('.', 'SConnect.SM.Merge.v1', $rights,
        [IO.Pipes.PipeOptions]::Asynchronous, [Security.Principal.TokenImpersonationLevel]::Identification,
        [IO.HandleInheritability]::None)
    try {
        $client.Connect(3000)
        Assert-SmPeer ([SmLocalPipe]::ServerOwnerSid($client)) $ServiceSid
        [SmLocalPipe]::Write($client, (ConvertTo-Json $request -Compress))
        $result = [SmLocalPipe]::Read($client, 600) | ConvertFrom-Json -AsHashtable
    } finally { $client.Dispose() }
    if ($result.id -cnotmatch '\A[0-9a-f]{32}\z' -or
        $result.status -cnotin 'denied','verified_dry_run','merged' -or
        ($result.status -ceq 'merged' -and $result.merge_sha -cnotmatch '\A[0-9a-f]{40}\z')) { throw 'invalid_result' }
    $safe = @{ status = $result.status; id = $result.id }
    if ($result.status -ceq 'merged' -and $result.merge_sha -cmatch '\A[0-9a-f]{40}\z') {
        $safe.merge_sha = $result.merge_sha
    }
    if ($result.status -ceq 'denied' -and $result.reason -cmatch '\A[a-z_]{1,40}\z') {
        $safe.reason = $result.reason
    }
    ConvertTo-Json $safe -Compress
    if ($result.status -ceq 'denied') { exit 1 }
} catch {
    [Console]::Error.WriteLine('SM service request failed or result unavailable. Reconcile before retrying.')
    exit 1
}
