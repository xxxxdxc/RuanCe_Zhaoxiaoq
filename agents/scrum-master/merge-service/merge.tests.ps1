#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/service-core.ps1"

function Expect-Denial([scriptblock]$Action, [string]$Reason) {
    try { & $Action | Out-Null } catch {
        if ($_.Exception.Message -ceq $Reason) { return }
        throw
    }
    throw "Expected denial: $Reason"
}

$request = @{ pr = 123; head_sha = 'a' * 40; base_sha = 'b' * 40
    tested_sha = 'c' * 40; build_id = 'build-1'; artifact_hash = 'sha256:' + ('d' * 64) }
$pr = @{ number = 123; state = 'open'; draft = $false; mergeable = $true; mergeable_state = 'clean'
    head = @{ sha = $request.head_sha; ref = 'feat/s1-01-example'; repo = @{ id = 99 } }
    base = @{ sha = $request.base_sha; ref = 'main'; repo = @{ id = 99 } } }
Assert-SmRequest $request
Assert-SmPeer 'S-1-5-21-1-2-3-1001' 'S-1-5-21-1-2-3-1001'
Expect-Denial { Assert-SmPeer 'S-1-5-21-1-2-3-1002' 'S-1-5-21-1-2-3-1001' } 'peer_denied'
$invalid = $request.Clone()
$invalid.ci = 'passed'
Expect-Denial { Assert-SmRequest $invalid } 'request_invalid'
$invalid = $request.Clone()
$invalid.pr = '123'
Expect-Denial { Assert-SmRequest $invalid } 'request_invalid'
Assert-SmLiveVersion $request $pr $request.base_sha 99
Expect-Denial { Assert-SmLiveVersion $request $pr ('f' * 40) 99 } 'version_drift'
$pr.head.sha = 'f' * 40
Expect-Denial { Assert-SmLiveVersion $request $pr $request.base_sha 99 } 'version_drift'

$permissions = @{ metadata = 'read'; contents = 'read'; pull_requests = 'read'
    checks = 'read'; administration = 'read' }
$grant = @{ token = 'synthetic'; expires_at = [DateTimeOffset]::UtcNow.AddMinutes(55).ToString('o')
    repositories = @(@{ id = 99; full_name = 'xxxxdxc/RuanCe_Zhaoxiaoq' })
    permissions = $permissions.Clone() }
Assert-SmGrant $grant $permissions 99
$grant.permissions.contents = 'write'
Expect-Denial { Assert-SmGrant $grant $permissions 99 } 'grant_denied'
$grant.permissions.contents = 'read'
$grant.repositories += @{ id = 100; full_name = 'synthetic/other' }
Expect-Denial { Assert-SmGrant $grant $permissions 99 } 'grant_denied'

Assert-SmFresh ([DateTimeOffset]::UtcNow.ToString('o'))
Expect-Denial { Assert-SmFresh ([DateTimeOffset]::UtcNow.AddMinutes(-5).ToString('o')) } 'evidence_stale'

# Mock the remote boundaries. No process contacts GitHub or an evidence broker.
$script:pr = $pr
$pr.head.sha = $request.head_sha
$pr.merge_commit_sha = $request.tested_sha
$script:main = $request.base_sha
$script:mergeCalls = 0
$script:tree = 'e' * 40
$script:mergeSha = 'f' * 40
$script:wrongTree = $false
$script:writeGrants = 0
function New-SmToken($Config, $Certificate, [bool]$Write) {
    if ($Write) { $script:writeGrants++; return 'write-fixture' }
    return 'read-fixture'
}
function Get-SmVerifiedSnapshot($Config, $Request, $Token, $EvidenceCertificate) {
    return @{ observed_at = [DateTimeOffset]::UtcNow.ToString('o'); integration = @{ tree_sha = $script:tree } }
}
function Get-SmProtection($Config, $Token) { return @{} }
function Get-SmMain($Token) { return $script:main }
function Invoke-SmGitHub($Token, $Path, $Method = 'GET', $Body = $null) {
    if ($Path.EndsWith('/pulls/123') -and $Token -ceq 'read-fixture') { return $script:pr }
    if ($Path.EndsWith('/pulls/123/merge')) {
        if ($Token -cne 'write-fixture' -or $Method -cne 'PUT' -or $Body.sha -cne $request.head_sha -or
            $Body.merge_method -cne 'merge' -or !(Test-Path -LiteralPath $intent)) { throw 'unexpected write' }
        $script:mergeCalls++
        $script:main = $script:mergeSha
        return @{ merged = $true; sha = $script:mergeSha }
    }
    if ($Path.EndsWith("/git/commits/$script:mergeSha") -and $Token -ceq 'read-fixture') {
        $tree = $script:tree
        if ($script:wrongTree) { $tree = 'c' * 40 }
        return @{ sha = $script:mergeSha; tree = @{ sha = $tree }
            parents = @(@{ sha = $request.base_sha }, @{ sha = $request.head_sha }) }
    }
    throw 'unexpected API call'
}
$temp = Join-Path ([IO.Path]::GetTempPath()) ("sconnect-sm-" + [guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory($temp) | Out-Null
$intent = Join-Path $temp 'intent'
try {
    $config = @{ enable_merge = $false; repository_id = 99 }
    $persist = { [IO.File]::WriteAllText($intent, 'test intent') }
    $dry = Invoke-SmDecision $config $request $null $null $persist
    if ($dry.status -cne 'verified_dry_run' -or $script:writeGrants -or $script:mergeCalls -or
        (Test-Path -LiteralPath $intent)) { throw 'dry-run attempted a mutation' }
    $config.enable_merge = $true
    $script:main = '0' * 40
    Expect-Denial { Invoke-SmDecision $config $request $null $null $persist } 'version_drift'
    if ($script:mergeCalls -or (Test-Path -LiteralPath $intent)) { throw 'base drift reached mutation' }
    $script:main = $request.base_sha
    $result = Invoke-SmDecision $config $request $null $null $persist
    if ($result.status -cne 'merged' -or $result.merge_sha -cne $script:mergeSha -or $script:mergeCalls -ne 1) {
        throw 'merge did not record the verified result'
    }
    $script:main = $request.base_sha
    $script:wrongTree = $true
    Expect-Denial { Invoke-SmDecision $config $request $null $null $persist } 'merge_unconfirmed'
    if (!(Test-Path -LiteralPath $intent)) { throw 'missing reconciliation intent' }
} finally {
    if (Test-Path -LiteralPath $intent) { Remove-Item -LiteralPath $intent }
    [IO.Directory]::Delete($temp)
}

if ($IsWindows) {
    Add-Type -Path "$PSScriptRoot/LocalPipe.cs"
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    $name = "SConnect.SM.Test.$([guid]::NewGuid().ToString('N'))"
    $server = [SmLocalPipe]::Create($name, $sid, $sid)
    try {
        $duplicateBlocked = $false
        try { [SmLocalPipe]::Create($name, $sid, $sid).Dispose() } catch { $duplicateBlocked = $true }
        if (!$duplicateBlocked) { throw 'duplicate pipe server accepted' }
        $rights = [IO.Pipes.PipeAccessRights]::ReadWrite -bor [IO.Pipes.PipeAccessRights]::Synchronize
        $client = [IO.Pipes.NamedPipeClientStream]::new('.', $name, $rights, [IO.Pipes.PipeOptions]::Asynchronous,
            [Security.Principal.TokenImpersonationLevel]::Identification, [IO.HandleInheritability]::None)
        try {
            $pending = $server.WaitForConnectionAsync()
            $client.Connect(3000)
            $pending.GetAwaiter().GetResult()
            Assert-SmPeer ([SmLocalPipe]::ServerOwnerSid($client)) $sid
            Expect-Denial { Assert-SmPeer ([SmLocalPipe]::ServerOwnerSid($client)) 'S-1-5-18' } 'peer_denied'
            [SmLocalPipe]::Write($client, 'fixture')
            if ([SmLocalPipe]::Read($server, 3) -cne 'fixture') { throw 'unexpected pipe frame' }
            Assert-SmPeer ([SmLocalPipe]::PeerSid($server)) $sid
        } finally { $client.Dispose() }
    } finally { $server.Dispose() }
}
Write-Output 'SM merge service tests passed'
