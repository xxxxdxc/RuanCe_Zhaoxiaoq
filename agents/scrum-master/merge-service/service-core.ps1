#Requires -Version 7.4
. "$PSScriptRoot/../checks/rules.ps1" 6>$null
$script:SmRepository = 'xxxxdxc/RuanCe_Zhaoxiaoq'
$script:SmRepoPath = "/repos/$script:SmRepository"

function Assert-SmPeer([string]$Peer, [string]$Allowed) {
    if (!$Peer -or $Peer -cne $Allowed) { throw 'peer_denied' }
}

function Assert-SmRequest($Request) {
    $fields = 'pr','head_sha','base_sha','tested_sha','build_id','artifact_hash'
    if ($Request -isnot [Collections.IDictionary] -or $Request.Count -ne $fields.Count -or
        @($Request.Keys | Where-Object { $_ -cnotin $fields }).Count -ne 0 -or
        ($Request.pr -isnot [int] -and $Request.pr -isnot [long]) -or
        $Request.pr -lt 1 -or $Request.pr -gt [int]::MaxValue) { throw 'request_invalid' }
    foreach ($field in $fields[1..5]) {
        if ($Request[$field] -isnot [string]) { throw 'request_invalid' }
    }
    foreach ($field in 'head_sha','base_sha','tested_sha') {
        if ($Request[$field] -cnotmatch '\A[0-9a-f]{40}\z') { throw 'request_invalid' }
    }
    if ($Request.build_id -cnotmatch '\AS[1-4]-B[1-9][0-9]*-[0-9a-f]{7}\z' -or
        $Request.artifact_hash -cnotmatch '\Asha256:[0-9a-f]{64}\z') { throw 'request_invalid' }
}

function Assert-SmGrant($Grant, $Permissions, [long]$RepositoryId) {
    $expiry = ConvertTo-SmInstant $Grant.expires_at
    $now = [DateTimeOffset]::UtcNow
    if (!$Grant.token -or $expiry -le $now.AddMinutes(2) -or $expiry -gt $now.AddMinutes(61) -or
        $Grant.repositories.Count -ne 1 -or $Grant.repositories[0].id -ne $RepositoryId -or
        $Grant.repositories[0].full_name -cne $script:SmRepository -or
        $Grant.permissions.Count -ne $Permissions.Count) { throw 'grant_denied' }
    foreach ($permission in $Permissions.Keys) {
        if ($Grant.permissions[$permission] -cne $Permissions[$permission]) { throw 'grant_denied' }
    }
}

function Invoke-SmJson($Uri, $Method = 'GET', $Headers = @{}, $Body = $null, $Certificate = $null) {
    $parameters = @{
        Uri = $Uri; Method = $Method; Headers = $Headers; MaximumRedirection = 0
        ConnectionTimeoutSeconds = 8; OperationTimeoutSeconds = 15; ErrorAction = 'Stop'
    }
    if ($null -ne $Body) {
        $parameters.ContentType = 'application/json'
        $parameters.Body = ConvertTo-Json -InputObject $Body -Depth 15 -Compress
    }
    if ($Certificate) { $parameters.Certificate = $Certificate }
    try {
        $response = Invoke-WebRequest @parameters
        if ($response.RawContentLength -gt 4000000) { throw 'oversize' }
        return ConvertFrom-Json -InputObject $response.Content -AsHashtable -DateKind String -Depth 30 -NoEnumerate
    } catch {
        throw 'source_unavailable'
    }
}

function Invoke-SmGitHub($Token, $Path, $Method = 'GET', $Body = $null) {
    if ($Method -cne 'GET' -and ($Method -cne 'POST' -or
        $Path -cnotmatch '\A/app/installations/[1-9][0-9]*/access_tokens\z')) { throw 'writes_disabled' }
    Invoke-SmJson "https://api.github.com$Path" $Method @{
        Authorization = "Bearer $Token"; Accept = 'application/vnd.github+json'
        'X-GitHub-Api-Version' = '2022-11-28'; 'Cache-Control' = 'no-cache'
    } $Body
}

function ConvertTo-SmBase64Url([byte[]]$Bytes) {
    [Convert]::ToBase64String($Bytes).TrimEnd('=').Replace('+','-').Replace('/','_')
}

function New-SmJwt($Config, $Certificate) {
    $epoch = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    $header = ConvertTo-SmBase64Url ([Text.Encoding]::UTF8.GetBytes('{"alg":"RS256","typ":"JWT"}'))
    $claims = @{ iat = $epoch - 30; exp = $epoch + 300; iss = [string]$Config.github.writer_app_id }
    $payload = ConvertTo-SmBase64Url ([Text.Encoding]::UTF8.GetBytes((ConvertTo-Json $claims -Compress)))
    $message = "$header.$payload"
    $rsa = [Security.Cryptography.X509Certificates.RSACertificateExtensions]::GetRSAPrivateKey($Certificate)
    if ($null -eq $rsa) { throw 'signer_unavailable' }
    try {
        $signature = $rsa.SignData([Text.Encoding]::ASCII.GetBytes($message),
            [Security.Cryptography.HashAlgorithmName]::SHA256, [Security.Cryptography.RSASignaturePadding]::Pkcs1)
        return "$message.$(ConvertTo-SmBase64Url $signature)"
    } finally { $rsa.Dispose() }
}

function New-SmToken($Config, $Certificate, [bool]$Write) {
    if ($Write) { throw 'writes_disabled' }
    $jwt = New-SmJwt $Config $Certificate
    $installation = Invoke-SmGitHub $jwt "$script:SmRepoPath/installation"
    if ($installation.id -ne $Config.github.installation_id -or $installation.app_id -ne $Config.github.writer_app_id -or
        $installation.app_slug -cne $Config.app_slug -or
        $installation.account.login -cne 'xxxxdxc' -or
        $installation.repository_selection -cne 'selected' -or $installation.suspended_at) {
        throw 'installation_denied'
    }
    $permissions = @{ metadata = 'read'; contents = 'read'; pull_requests = 'read'
        administration = 'read'; checks = 'read' }
    if ($installation.permissions.Count -ne $permissions.Count) { throw 'installation_denied' }
    foreach ($name in $permissions.Keys) {
        if ($installation.permissions[$name] -cne $permissions[$name]) { throw 'installation_denied' }
    }
    $grant = Invoke-SmGitHub $jwt "/app/installations/$($Config.github.installation_id)/access_tokens" POST @{
        repository_ids = @($Config.github.repo_id); permissions = $permissions
    }
    Assert-SmGrant $grant $permissions $Config.github.repo_id
    $scope = Invoke-SmGitHub $grant.token '/installation/repositories?per_page=2'
    if ($scope.total_count -ne 1 -or $scope.repositories.Count -ne 1 -or
        $scope.repositories[0].id -ne $Config.github.repo_id -or
        $scope.repositories[0].full_name -cne $script:SmRepository) { throw 'grant_denied' }
    $bot = Invoke-SmGitHub $grant.token ("/users/" + [Uri]::EscapeDataString($Config.github.actor))
    if ($bot.type -cne 'Bot' -or $bot.id -ne $Config.github.actor_id -or
        $bot.login -cne "$($Config.app_slug)[bot]" -or $bot.login -cne $Config.github.actor) {
        throw 'installation_denied'
    }
    return $grant.token
}

function Invoke-SmDecision($Config, [string]$Json, $Signer) {
    if ($Config.enable_merge -isnot [bool] -or $Config.enable_merge) { throw 'writes_disabled' }
    $token = New-SmToken $Config $Signer $false
    $info = [Diagnostics.ProcessStartInfo]::new($Config.python)
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.WorkingDirectory = $PSScriptRoot
    $info.RedirectStandardInput = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.StandardInputEncoding = [Text.UTF8Encoding]::new($false)
    foreach ($arg in '-I','-B',"$PSScriptRoot/merge_service.py") { $info.ArgumentList.Add($arg) }
    $process = [Diagnostics.Process]::Start($info)
    try {
        $output = $process.StandardOutput.ReadToEndAsync()
        $errors = $process.StandardError.ReadToEndAsync()
        $process.StandardInput.Write((ConvertTo-Json -Depth 15 -Compress -InputObject @{
            request = $Json; config = $Config; read_token = $token
        }))
        $process.StandardInput.Close()
        if (!$process.WaitForExit(540000)) { $process.Kill($true); throw 'source_unavailable' }
        if ($process.ExitCode -ne 0 -or $errors.Result -or $output.Result.Length -gt 4096) { throw 'source_unavailable' }
        $result = ConvertFrom-Json -InputObject $output.Result -AsHashtable
        if ($result.status -cnotin 'denied','verified_dry_run','merged') { throw 'source_unavailable' }
        return $result
    } finally { $process.Dispose() }
}
