#Requires -Version 7.5
[CmdletBinding()]
param([Parameter(Mandatory)][string]$ConfigPath)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
. "$PSScriptRoot/service-core.ps1"

function Write-SmDurable([string]$Path, $Entry, [IO.FileMode]$Mode) {
    $bytes = [Text.Encoding]::UTF8.GetBytes((ConvertTo-Json $Entry -Compress) + [Environment]::NewLine)
    $file = [IO.FileStream]::new($Path, $Mode, [IO.FileAccess]::Write, [IO.FileShare]::Read)
    try { $file.Write($bytes); $file.Flush($true) } finally { $file.Dispose() }
}

function Get-SmCertificate($Thumbprint) {
    if ($Thumbprint -cnotmatch '\A[0-9A-F]{40}\z') { throw 'certificate_unavailable' }
    $cert = Get-Item -LiteralPath "Cert:\CurrentUser\My\$Thumbprint"
    if (!$cert.HasPrivateKey -or $cert.NotAfter -le [DateTime]::Now -or $cert.NotBefore -gt [DateTime]::Now) {
        throw 'certificate_unavailable'
    }
    return $cert
}

try {
    if (!$IsWindows) { throw 'windows_required' }
    $cfg = Get-Content -LiteralPath $ConfigPath -Raw | ConvertFrom-Json -AsHashtable
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent()
    Assert-SmPeer $identity.User.Value $cfg.service_sid
    if ($cfg.service_sid -ceq $cfg.client_sid -or $identity.User.Value -cnotmatch '\AS-1-5-21-' -or
        $cfg.client_sid -cnotmatch '\AS-1-5-21-' -or 'S-1-5-32-544' -in $identity.Groups.Value -or
        $cfg.enable_merge -isnot [bool] -or $cfg.app_slug -cnotmatch '\A[a-z0-9][a-z0-9-]*\z' -or
        $cfg.acceptance_reviewer -cnotmatch '\A[A-Za-z0-9_.:-]+\z' -or
        $cfg.qa_reviewer -cnotmatch '\A[A-Za-z0-9_.:-]+\z' -or $cfg.acceptance_reviewer -ceq $cfg.qa_reviewer) {
        throw 'configuration_denied'
    }
    foreach ($field in 'app_id','installation_id','repository_id','architect_id') {
        if ($cfg[$field] -isnot [long] -or $cfg[$field] -le 0) { throw 'configuration_denied' }
    }
    $uri = [Uri]$cfg.evidence_url
    if (!$uri.IsAbsoluteUri -or $uri.Scheme -cne 'https' -or $uri.IsLoopback -or
        $uri.UserInfo -or $uri.Query -or $uri.Fragment -or $cfg.signing_thumbprint -ceq $cfg.evidence_thumbprint) {
        throw 'configuration_denied'
    }
    $signer = Get-SmCertificate $cfg.signing_thumbprint
    $rsa = [Security.Cryptography.X509Certificates.RSACertificateExtensions]::GetRSAPrivateKey($signer)
    try {
        if ($rsa -isnot [Security.Cryptography.RSACng] -or $rsa.Key.IsMachineKey -or
            $rsa.Key.ExportPolicy -ne [Security.Cryptography.CngExportPolicies]::None -or $rsa.KeySize -lt 2048) {
            throw 'signer_isolation_denied'
        }
    } finally { if ($rsa) { $rsa.Dispose() } }
    $evidenceCert = Get-SmCertificate $cfg.evidence_thumbprint
    if ($cfg.state_directory -cnotmatch '\A[A-Za-z]:\\' -or
        !(Test-Path -LiteralPath $cfg.state_directory -PathType Container)) { throw 'state_unavailable' }
    $audit = Join-Path $cfg.state_directory 'audit.jsonl'
    $intent = Join-Path $cfg.state_directory 'pending.json'
    Add-Type -Path "$PSScriptRoot/LocalPipe.cs"
    $pipe = [SmLocalPipe]::Create('SConnect.SM.Merge.v1', $cfg.service_sid, $cfg.client_sid)
    Write-SmDurable $audit @{ at = [DateTimeOffset]::UtcNow.ToString('o'); status = 'started' } Append
} catch {
    [Console]::Error.WriteLine('SM service startup denied. Check account, certificate, configuration and state ACL.')
    exit 1
}

try {
    while ($true) {
        $pipe.WaitForConnection()
        $requestId = [guid]::NewGuid().ToString('N')
        $entry = @{ id = $requestId; at = [DateTimeOffset]::UtcNow.ToString('o') }
        $response = @{ status = 'denied'; reason = 'verification_failed' }
        try {
            $json = [SmLocalPipe]::Read($pipe, 5)
            Assert-SmPeer ([SmLocalPipe]::PeerSid($pipe)) $cfg.client_sid
            $req = ConvertFrom-Json -InputObject $json -AsHashtable -DateKind String -Depth 3
            Assert-SmRequest $req
            $entry.pr = $req.pr
            $entry.head_sha = $req.head_sha
            $entry.base_sha = $req.base_sha
            $entry.tested_sha = $req.tested_sha
            $entry.artifact_hash = $req.artifact_hash
            $entry.build_id_hash = [Convert]::ToHexString(
                [Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($req.build_id))
            ).ToLowerInvariant()
            Write-SmDurable $audit ($entry + @{ status = 'checking' }) Append
            if (Test-Path -LiteralPath $intent) { throw 'reconciliation_required' }
            $response = Invoke-SmDecision $cfg $req $signer $evidenceCert {
                Write-SmDurable $intent ($entry + @{ status = 'merge_intent' }) CreateNew
            }
        } catch {
            $reason = $_.Exception.Message
            if (Test-Path -LiteralPath $intent) { $reason = 'reconciliation_required' }
            if ($reason -cin 'peer_denied','request_invalid','version_drift','evidence_stale','candidate_mismatch',
                'pr_blocked','protection_denied','source_unavailable','grant_denied','installation_denied',
                'test_lineage_denied','integration_denied','review_denied','ci_denied','evidence_denied',
                'snapshot_denied','reconciliation_required') { $response.reason = $reason }
        }
        try {
            Write-SmDurable $audit ($entry + $response) Append
            if ($response.status -ceq 'merged') { Remove-Item -LiteralPath $intent }
            $response.id = $requestId
            try { [SmLocalPipe]::Write($pipe, (ConvertTo-Json $response -Compress)) } catch { }
        } finally { if ($pipe.IsConnected) { $pipe.Disconnect() } }
    }
} catch {
    [Console]::Error.WriteLine('SM service stopped. Check protected audit and pending intent.')
    exit 1
} finally { $pipe.Dispose() }
