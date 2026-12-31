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
    tested_sha = 'c' * 40; build_id = 'S2-B1-ccccccc'; artifact_hash = 'sha256:' + ('d' * 64) }
Assert-SmRequest $request
Assert-SmPeer 'S-1-5-21-1-2-3-1001' 'S-1-5-21-1-2-3-1001'
Expect-Denial { Assert-SmPeer 'S-1-5-21-1-2-3-1002' 'S-1-5-21-1-2-3-1001' } 'peer_denied'
$invalid = $request.Clone()
$invalid.ci = 'passed'
Expect-Denial { Assert-SmRequest $invalid } 'request_invalid'
$invalid = $request.Clone()
$invalid.pr = '123'
Expect-Denial { Assert-SmRequest $invalid } 'request_invalid'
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

Expect-Denial { New-SmToken @{} $null $true } 'writes_disabled'
Expect-Denial { Invoke-SmDecision @{enable_merge=$true} '{}' $null } 'writes_disabled'
Expect-Denial { Invoke-SmGitHub 'fixture' '/merge' PUT @{} } 'writes_disabled'

# Mock only remote installation inventory and the signer. Verify exact
# repository, bot identity and the maximum installed permission set.
& {
    function New-SmJwt { 'fixture-jwt' }
    $installed = $permissions.Clone()
    $actor = @{ type = 'Bot'; id = 77; login = 'sm[bot]' }
    function Invoke-SmGitHub($Token, $Path, $Method = 'GET', $Body) {
        switch -CaseSensitive ($Path) {
            '/repos/xxxxdxc/RuanCe_Zhaoxiaoq/installation' {
                return @{ id=9; app_id=90; app_slug='sm'; account=@{login='xxxxdxc'}
                    repository_selection='selected'; permissions=$installed }
            }
            '/app/installations/9/access_tokens' {
                if ($Method -cne 'POST' -or $Body.permissions.contents -cne 'read') { throw 'bad grant' }
                return @{ token='fixture'; expires_at=[DateTimeOffset]::UtcNow.AddMinutes(55).ToString('o')
                    permissions=$permissions; repositories=@(@{id=99;full_name=$script:SmRepository}) }
            }
            '/installation/repositories?per_page=2' {
                return @{ total_count=1; repositories=@(@{id=99;full_name=$script:SmRepository}) }
            }
            '/users/sm%5Bbot%5D' { return $actor }
            default { throw 'unexpected API path' }
        }
    }
    $cfg = @{ app_slug='sm'; github=@{installation_id=9; writer_app_id=90; repo_id=99; actor_id=77; actor='sm[bot]'} }
    if ((New-SmToken $cfg $null $false) -cne 'fixture') { throw 'token mismatch' }
    $actor.id = 78
    Expect-Denial { New-SmToken $cfg $null $false } 'installation_denied'
    $actor.id = 77
    $installed.contents = 'write'
    Expect-Denial { New-SmToken $cfg $null $false } 'installation_denied'
}

# Exercise the actual Python child and its input framing. An incomplete
# deployment fails before any network or original record can be read.
function New-SmToken($Config, $Certificate, [bool]$Write) {
    if ($Write) { throw 'unexpected write grant' }
    return 'fixture'
}
$python = (Get-Command python.exe -CommandType Application | Select-Object -First 1).Source
$cfg = @{ enable_merge = $false; python = $python; pwsh = (Get-Process -Id $PID).Path }
$result = Invoke-SmDecision $cfg (ConvertTo-Json $request -Compress) $null
if ($result.status -cne 'denied' -or $result.reason -cne 'verification_failed') {
    throw 'unconfigured child did not reject request'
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
