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
    if ($Request.build_id -cnotmatch '\A[A-Za-z0-9][A-Za-z0-9_.-]{0,79}\z' -or
        $Request.artifact_hash -cnotmatch '\Asha256:[0-9a-f]{64}\z') { throw 'request_invalid' }
}

function Assert-SmLiveVersion($Request, $Pr, [string]$Main, [long]$RepositoryId) {
    if ($Pr.number -ne $Request.pr -or $Pr.base.ref -cne 'main' -or
        $Pr.base.repo.id -ne $RepositoryId -or $Pr.head.repo.id -ne $RepositoryId -or
        $Pr.head.ref -cnotmatch '\Afeat/[a-z0-9-]+\z' -or
        $Pr.head.sha -cne $Request.head_sha -or $Pr.base.sha -cne $Request.base_sha -or
        $Main -cne $Request.base_sha) { throw 'version_drift' }
    if ($Pr.state -cne 'open' -or $Pr.draft -cne $false -or $Pr.mergeable -cne $true -or
        $Pr.mergeable_state -cne 'clean' -or $null -ne $Pr.auto_merge) { throw 'pr_blocked' }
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

function Assert-SmFresh($Value) {
    $now = [DateTimeOffset]::UtcNow
    $at = ConvertTo-SmInstant $Value
    if ($at -lt $now.AddSeconds(-90) -or $at -gt $now.AddSeconds(5)) { throw 'evidence_stale' }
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
    $claims = @{ iat = $epoch - 30; exp = $epoch + 300; iss = [string]$Config.app_id }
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
    $jwt = New-SmJwt $Config $Certificate
    $installation = Invoke-SmGitHub $jwt "$script:SmRepoPath/installation"
    if ($installation.id -ne $Config.installation_id -or $installation.app_id -ne $Config.app_id -or
        $installation.app_slug -cne $Config.app_slug -or
        $installation.repository_selection -cne 'selected' -or $installation.suspended_at) {
        throw 'installation_denied'
    }
    $permissions = @{ metadata = 'read'; contents = 'read'; pull_requests = 'read'
        administration = 'read'; checks = 'read' }
    if ($Write) { $permissions = @{ metadata = 'read'; contents = 'write' } }
    $grant = Invoke-SmGitHub $jwt "/app/installations/$($Config.installation_id)/access_tokens" POST @{
        repository_ids = @($Config.repository_id); permissions = $permissions
    }
    Assert-SmGrant $grant $permissions $Config.repository_id
    $scope = Invoke-SmGitHub $grant.token '/installation/repositories?per_page=2'
    if ($scope.total_count -ne 1 -or $scope.repositories.Count -ne 1 -or
        $scope.repositories[0].id -ne $Config.repository_id -or
        $scope.repositories[0].full_name -cne $script:SmRepository) { throw 'grant_denied' }
    return $grant.token
}

function Get-SmMain($Token) {
    $branch = Invoke-SmGitHub $Token "$script:SmRepoPath/branches/main"
    if ($branch.name -cne 'main' -or $branch.protected -isnot [bool] -or !$branch.protected) {
        throw 'protection_denied'
    }
    return $branch.commit.sha
}

function Get-SmProtection($Config, $Token) {
    $p = Invoke-SmGitHub $Token "$script:SmRepoPath/branches/main/protection"
    $repo = Invoke-SmGitHub $Token $script:SmRepoPath
    $rules = Invoke-SmGitHub $Token "$script:SmRepoPath/rules/branches/main"
    $review = $p.required_pull_request_reviews
    $bypass = $review.bypass_pull_request_allowances
    $restrictions = $p.restrictions
    if ($repo.id -ne $Config.repository_id -or $repo.allow_merge_commit -cne $true -or
        $repo.allow_auto_merge -cne $false -or $null -eq $rules -or $rules.Count -ne 0 -or
        $p.enforce_admins.enabled -cne $true -or $p.allow_force_pushes.enabled -cne $false -or
        $p.allow_deletions.enabled -cne $false -or $p.required_linear_history.enabled -cne $false -or
        $p.required_status_checks.strict -cne $true -or $review.required_approving_review_count -lt 1 -or $review.dismiss_stale_reviews -cne $true -or
        $review.require_last_push_approval -cne $true -or $p.required_conversation_resolution.enabled -cne $true -or
        $bypass.apps.Count -or $bypass.users.Count -or $bypass.teams.Count -or
        $null -eq $restrictions -or $restrictions.apps.Count -ne 1 -or
        $restrictions.apps[0].id -ne $Config.app_id -or $restrictions.users.Count -or
        $restrictions.teams.Count -or $p.required_status_checks.checks.Count -lt 1) { throw 'protection_denied' }
    return $p
}

function Get-SmVerifiedSnapshot($Config, $Request, $Token, $EvidenceCertificate) {
    $number = $Request.pr
    $prPath = "$script:SmRepoPath/pulls/$number"
    $pr = Invoke-SmGitHub $Token $prPath
    Assert-SmLiveVersion $Request $pr (Get-SmMain $Token) $Config.repository_id
    $protection = Get-SmProtection $Config $Token
    # The mTLS broker must read original evidence on every call. Its configuration
    # is controlled by the host administrator and never supplied over the pipe.
    $data = Invoke-SmJson $Config.evidence_url POST @{ 'Cache-Control' = 'no-store' } $Request $EvidenceCertificate
    Assert-SmFresh $data.observed_at
    foreach ($field in $Request.Keys) {
        if ($data.candidate[$field] -cne $Request[$field]) { throw 'candidate_mismatch' }
    }
    if ($data.acceptance.reviewer_ref -cne $Config.acceptance_reviewer -or
        $data.qa.reviewer_ref -cne $Config.qa_reviewer -or
        $data.qa.blocking_defects_open -cne 0 -or $data.qa.smoke -cne 'passed' -or $data.qa.regression -cne 'passed' -or
        $data.exclusive_writer_installation_id -ne $Config.installation_id -or
        $data.exclusive_host_verified -isnot [bool] -or !$data.exclusive_host_verified) { throw 'evidence_denied' }

    $testRef = $data.test_branch
    if ($testRef -cnotmatch '\Atest/[a-z0-9-]+\z' -or $data.test_sha -cnotmatch '\A[0-9a-f]{40}\z') {
        throw 'test_lineage_denied'
    }
    $test = Invoke-SmGitHub $Token "$script:SmRepoPath/git/ref/heads/$testRef"
    $testSha = $test.object.sha
    $head = $Request.head_sha
    $base = $Request.base_sha
    $tested = $Request.tested_sha
    if ($testSha -cne $data.test_sha) { throw 'test_lineage_denied' }
    $before = Invoke-SmGitHub $Token "$script:SmRepoPath/compare/$base...$testSha"
    $after = Invoke-SmGitHub $Token "$script:SmRepoPath/compare/$testSha...$head"
    if ($before.status -cne 'ahead' -or $after.status -cne 'ahead') { throw 'test_lineage_denied' }
    $integration = Invoke-SmGitHub $Token "$script:SmRepoPath/git/commits/$tested"
    if ($pr.merge_commit_sha -cne $tested -or $integration.sha -cne $tested -or
        $integration.parents.Count -ne 2 -or $integration.parents[0].sha -cne $base -or
        $integration.parents[1].sha -cne $head -or $integration.tree.sha -cnotmatch '\A[0-9a-f]{40}\z' -or
        $integration.tree.sha -cne $data.integration.tree_sha) { throw 'integration_denied' }

    $reviews = Invoke-SmGitHub $Token "$prPath/reviews?per_page=100"
    $actor = "$($Config.app_slug)[bot]"
    $architectReviews = @($reviews | Where-Object { $_.user.id -eq $Config.architect_id -and
        $_.state -in 'APPROVED','CHANGES_REQUESTED','DISMISSED' } | Sort-Object id)
    $approval = $architectReviews | Select-Object -Last 1
    if ($reviews.Count -ge 100 -or !$approval -or $approval.state -cne 'APPROVED' -or
        $approval.commit_id -cne $head -or $approval.id -ne $data.review.github_review_id -or
        $approval.user.id -eq $pr.user.id -or $approval.user.login -ieq $actor -or $pr.user.login -ieq $actor -or
        @($reviews | Group-Object { $_.user.id } | ForEach-Object {
            $_.Group | Where-Object state -in 'APPROVED','CHANGES_REQUESTED','DISMISSED' |
                Sort-Object id | Select-Object -Last 1
        } | Where-Object state -eq 'CHANGES_REQUESTED').Count) { throw 'review_denied' }

    $threads = Invoke-SmGitHub $Token '/graphql' POST @{
        query = 'query($n:Int!){repository(owner:"xxxxdxc",name:"RuanCe_Zhaoxiaoq"){pullRequest(number:$n){reviewThreads(first:100){pageInfo{hasNextPage} nodes{isResolved}}}}}'
        variables = @{ n = $number }
    }
    $threadList = $threads.data.repository.pullRequest.reviewThreads
    if ($threads.errors -or $null -eq $threadList.nodes -or $threadList.pageInfo.hasNextPage -cne $false -or
        @($threadList.nodes | Where-Object { $_.isResolved -cne $true }).Count) { throw 'review_denied' }

    $checks = $protection.required_status_checks.checks
    if ($checks.Count -ne $data.required_checks.Count -or $checks.Count -ne $data.ci.Count -or
        @($protection.required_status_checks.contexts | Where-Object { $_ -cnotin $checks.context }).Count) {
        throw 'ci_denied'
    }
    foreach ($check in $checks) {
        $policy = @($data.required_checks | Where-Object name -ceq $check.context)
        $run = @($data.ci | Where-Object name -ceq $check.context)
        if ($policy.Count -ne 1 -or $run.Count -ne 1 -or $check.app_id -le 0 -or
            $run[0].github_check_sha -cnotin @($head, $tested)) { throw 'ci_denied' }
        $sha = $run[0].github_check_sha
        $runs = Invoke-SmGitHub $Token "$script:SmRepoPath/commits/$sha/check-runs?filter=latest&per_page=100"
        $matching = @($runs.check_runs | Where-Object { $_.name -ceq $check.context -and $_.app.id -eq $check.app_id })
        if ($runs.total_count -ge 100 -or $matching.Count -ne 1 -or $matching[0].id -ne $run[0].github_check_id -or
            $matching[0].head_sha -cne $sha -or $matching[0].status -cne 'completed' -or
            $matching[0].conclusion -cne 'success') { throw 'ci_denied' }
    }
    $data.kind = 'formal'
    $data.target = 'main'
    $data.current_pr = $number
    $data.current_head = $head
    $data.current_base = $base
    $data.expected_reviewer = $Config.acceptance_reviewer
    $data.expected_architect = $approval.user.login
    $data.review.reviewer_ref = $approval.user.login
    $data.review.at = $approval.submitted_at
    $data.actor = $actor
    $data.authorized_actor = $actor
    $data.pr_author = $pr.user.login
    $data.test_ancestor = $true
    $data.has_implementation = $true
    $data.state = 'open'
    $data.mergeable = $true
    $data.unresolved_reviews = 0
    $data.protected = $true
    $data.base_locked = $true
    $data.expected_head_enforced = $true
    $data.merge_method = 'merge'
    try { Assert-SmMerge $data } catch { throw 'snapshot_denied' }
    return $data
}

function Invoke-SmDecision($Config, $Request, $Signer, $EvidenceCertificate, $BeforeMerge) {
    Assert-SmRequest $Request
    $readToken = New-SmToken $Config $Signer $false
    $snapshot = Get-SmVerifiedSnapshot $Config $Request $readToken $EvidenceCertificate
    if (!$Config.enable_merge) { return @{ status = 'verified_dry_run' } }
    $writeToken = New-SmToken $Config $Signer $true
    Get-SmProtection $Config $readToken | Out-Null
    $prPath = "$script:SmRepoPath/pulls/$($Request.pr)"
    $pr = Invoke-SmGitHub $readToken $prPath
    Assert-SmLiveVersion $Request $pr (Get-SmMain $readToken) $Config.repository_id
    if ($pr.merge_commit_sha -cne $Request.tested_sha) { throw 'version_drift' }
    Assert-SmFresh $snapshot.observed_at
    & $BeforeMerge
    # An ambiguous result leaves the durable intent in place for manual reconciliation.
    $result = Invoke-SmGitHub $writeToken "$prPath/merge" PUT @{ sha = $Request.head_sha; merge_method = 'merge' }
    if ($result.merged -isnot [bool] -or !$result.merged -or $result.sha -cnotmatch '\A[0-9a-f]{40}\z') {
        throw 'merge_unconfirmed'
    }
    $commit = Invoke-SmGitHub $readToken "$script:SmRepoPath/git/commits/$($result.sha)"
    if ($commit.sha -cne $result.sha -or (Get-SmMain $readToken) -cne $result.sha -or
        $commit.parents.Count -ne 2 -or $commit.parents[0].sha -cne $Request.base_sha -or
        $commit.parents[1].sha -cne $Request.head_sha -or $commit.tree.sha -cne $snapshot.integration.tree_sha) {
        throw 'merge_unconfirmed'
    }
    return @{ status = 'merged'; merge_sha = $result.sha }
}
