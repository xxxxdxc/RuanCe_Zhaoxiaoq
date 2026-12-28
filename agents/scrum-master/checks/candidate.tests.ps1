#Requires -Version 7.4
# Offline, synthetic Git history only. Keep snapshot and build outputs outside the checkout.
$ErrorActionPreference = 'Stop'
$temp = New-TemporaryFile
$lab = New-Item -ItemType Directory -Path "$temp.lab"
$repo = New-Item -ItemType Directory -Path "$lab/source"
$snapshot = "$lab/handoff.json"
$planFile = "$lab/plan.json"
$artifact = "$lab/package"
function Invoke-FixtureGit {
    $out = git -c user.name=Fixture -c user.email=fixture@example.invalid -c commit.gpgsign=false @args
    if ($LASTEXITCODE) { throw "fixture git failed: $args" }
    $out
}
function Add-FixtureCommit($Path, $Content) {
    Set-Content -LiteralPath $Path -Value $Content -NoNewline
    Invoke-FixtureGit add -- $Path
    Invoke-FixtureGit commit -qm fixture
    Invoke-FixtureGit rev-parse HEAD
}
function Get-FixtureHash($Path) { 'sha256:' + (Get-FileHash -LiteralPath $Path).Hash.ToLowerInvariant() }
function Set-FixtureHead($Sha) {
    $plan.head_sha = $plan.tested_sha = $handoff.current_head = $Sha
    $handoff.envelope.input_ref = $handoff.expected_input_ref = $Sha
}
function Test-Fixture($Expected, [switch]$Legacy, [string]$Gate='handoff') {
    $plan | ConvertTo-Json -Depth 16 | Set-Content $planFile
    $handoff.envelope.artifacts = @((Get-FixtureHash $planFile))
    $options = @{}
    if (!$Legacy) { $options.BuildPlan = $planFile }
    if ($handoff.envelope.stage -eq 'retest') {
        $options.BuildDir = $buildDir
        $options.Artifact = $artifact
        $candidate | ConvertTo-Json | Set-Content "$buildDir/candidate.json"
    }
    $handoff | ConvertTo-Json -Depth 16 | Set-Content $snapshot
    $result = & "$PSScriptRoot/check.ps1" -Gate $Gate -Snapshot $snapshot @options
    $blocked = $Expected -notin 'OFFLINE_PASS','VERSION_ONLY'
    if (($result -join ' ') -notmatch $Expected -or ($blocked -ne ($LASTEXITCODE -eq 1))) {
        throw "Expected $Expected, got $result"
    }
    Write-Host "OK $Expected"
}
Push-Location $repo
try {
    Invoke-FixtureGit init -q -b main
    $base = Add-FixtureCommit base start
    $r1 = Add-FixtureCommit tests r1
    $feature = Add-FixtureCommit feature implemented
    Invoke-FixtureGit switch -qc fix $base
    $fix = Add-FixtureCommit fix repaired
    $fixDigest = Get-FixtureHash fix
    Invoke-FixtureGit switch -qc qa $r1
    $r2 = Add-FixtureCommit tests r2
    $freeze = @{
        test_sha=$r2; files=@(@{path='tests'; digest=Get-FixtureHash tests})
        test_ids=@('TC01'); discovery_command='list'; run_command='run'; reference_version='fixture'
    }
    Invoke-FixtureGit switch -q main
    $plan = @{
        task_id='S2-015'; sprint='S2'; head_sha=$feature; base_sha=$base; tested_sha=$feature
        required_inputs=@(
            @{task_id='S2-008'; commit_sha=$feature; files=@(@{path='feature'; digest=Get-FixtureHash feature})}
            @{task_id='S2-013'; commit_sha=$fix; files=@(@{path='fix'; digest=$fixDigest})}
            @{task_id='S2-005'; revision='r2'; freeze=$freeze}
        )
        excluded_inputs=@(@{task_id='S2-017'; reason='deferred'; approval_ref='fixture/decision'})
    }
    $handoff = @{
        envelope=@{
            handoff_id='fixture'; stage='build'; producer='architect'; receiver='devops'
            requirement='PBI-999'; input_ref=$feature; done_when='fixture'; next_action='build'
            delivered_at='2026-01-01T00:00:00Z'
            receipt=@{by='devops'; first_action_at='2026-01-01T00:01:00Z'; conclusion='accepted'; note='fixture'}
        }
        expected_input_ref=$feature; evidence_verified=$true; current_head=$feature; current_base=$base
        build_task=@{task_id='S2-015'; dependencies=@(
            @{task_id='S2-008'; kind='development'; commit_sha=$feature}
            @{task_id='S2-013'; kind='development'; commit_sha=$fix; status='done'}
            @{task_id='S2-005'; kind='red'; revision='r2'; test_sha=$r2}
            @{task_id='S2-017'; kind='development'; approval_ref='fixture/decision'}
        )}
    }
    Test-Fixture 'BuildPlan' -Legacy
    Test-Fixture 'S2-013.*ancestor'
    Set-FixtureHead (Add-FixtureCommit fix repaired)
    Test-Fixture 'S2-013.*ancestor'
    Invoke-FixtureGit merge -q --no-edit fix
    $withoutQA = Invoke-FixtureGit rev-parse HEAD
    Set-FixtureHead $withoutQA
    Test-Fixture 'S2-005.*ancestor'
    Invoke-FixtureGit merge -q --no-edit qa
    $head = Invoke-FixtureGit rev-parse HEAD
    Set-FixtureHead $head
    $plan.head_sha = $handoff.current_head = $withoutQA
    Test-Fixture 'S2-005.*ancestor'
    Set-FixtureHead $head
    $receipt = $handoff.envelope.receipt
    $handoff.envelope.receipt = $null
    Test-Fixture 'VERSION_ONLY' -Gate candidate
    Test-Fixture 'receipt missing'
    $handoff.envelope.receipt = $receipt
    $deps = $handoff.build_task.dependencies
    $handoff.build_task.dependencies = @()
    Test-Fixture 'restore dependencies'
    $handoff.build_task.dependencies = $deps
    $required = $plan.required_inputs
    $plan.required_inputs = @()
    Test-Fixture 'required_inputs'
    $plan.required_inputs = $required[0,2]
    Test-Fixture 'S2-013.*missing'
    $plan.required_inputs = $required + $required[0]
    Test-Fixture 'duplicate'
    $plan.required_inputs = $required
    $files = $required[0].files
    $required[0].files = @()
    Test-Fixture 'nonempty files'
    $required[0].files = $files
    $plan.excluded_inputs[0].approval_ref = 'self'
    Test-Fixture 'S2-017.*approval'
    $plan.excluded_inputs[0].approval_ref = 'fixture/decision'
    $freeze.test_sha = $r1
    Test-Fixture 'S2-005.*revision'
    $freeze.test_sha = $r2
    $digest = $freeze.files[0].digest
    $freeze.files[0].digest = 'sha256:' + ('0' * 64)
    Test-Fixture 'S2-005.*digest'
    $freeze.files[0].digest = $digest
    Set-FixtureHead (Add-FixtureCommit feature overwritten)
    Test-Fixture 'S2-008.*changed'
    Invoke-FixtureGit switch -q --detach $head
    Set-FixtureHead $head
    Test-Fixture 'OFFLINE_PASS'

    # Distinct main and reviewed head, with a real integration commit.
    Invoke-FixtureGit switch -qc target $base
    $handoff.current_base = $plan.base_sha = Add-FixtureCommit update latest
    Test-Fixture 'checkout'
    Invoke-FixtureGit switch -q --detach $head
    Test-Fixture 'base_sha.*ancestor'
    Invoke-FixtureGit merge -q --no-edit target
    $tested = $plan.tested_sha = Invoke-FixtureGit rev-parse HEAD
    $handoff.envelope.input_ref = $handoff.expected_input_ref = $tested
    Test-Fixture 'OFFLINE_PASS'
    $id = "S2-B1-$($tested.Substring(0,7))"
    $buildDir = (New-Item -ItemType Directory -Path "$lab/$id").FullName
    Set-Content $artifact 'synthetic build'
    $candidate = [ordered]@{
        sprint='S2'; pr=42; head_sha=$head; base_sha=$plan.base_sha; tested_sha=$tested
        build_id=$id; artifact_hash=Get-FixtureHash $artifact
    }
    $handoff.current_pr = 42
    $handoff.envelope.stage = 'retest'
    $handoff.envelope.producer = 'devops'
    $handoff.envelope.receiver = $handoff.envelope.receipt.by = 'qa'
    $handoff.envelope.input_ref = $handoff.expected_input_ref = $id
    Test-Fixture 'manifest.md'
    $manifest = @(
        "candidate_sha256: $(Get-FixtureHash "$buildDir/candidate.json")"
        "plan_sha256: $(Get-FixtureHash $planFile)"
        "tested_tree: $(Invoke-FixtureGit rev-parse 'HEAD^{tree}')"
    )
    $manifest | Set-Content "$buildDir/manifest.md"
    Test-Fixture 'OFFLINE_PASS'
    $manifest[0,1] + "tested_tree: $base" | Set-Content "$buildDir/manifest.md"
    Test-Fixture 'tested_tree'
    $manifest[1,2] | Set-Content "$buildDir/manifest.md"
    Test-Fixture 'candidate_sha256'
    $manifest | Set-Content "$buildDir/manifest.md"
    $candidate.pr = $null
    Test-Fixture 'Schema mismatch: candidate'
    $candidate.pr = 41
    Test-Fixture 'PR mismatch'
    $candidate.pr = 42
    $candidate.build_id = 'S2-015-B2'
    Test-Fixture 'build_id'
    $candidate.build_id = $id
    $candidate.tested_sha = $head
    Test-Fixture 'tested_sha'
    $candidate.tested_sha = $tested
    Set-Content $artifact 'replaced'
    Test-Fixture 'artifact_hash'
} finally {
    Pop-Location
    if ($lab.FullName -ceq "$($temp.FullName).lab") {
        Remove-Item -LiteralPath $lab.FullName -Recurse -Force
    }
    Remove-Item -LiteralPath $temp.FullName
}
