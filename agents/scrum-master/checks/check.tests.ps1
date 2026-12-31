#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/rules.ps1"

$skillNames = 'blocker-resolution','handoff-check','merge-check','sprint-planning','sprint-retrospective','task-dispatch'
$skillDirs = Get-ChildItem -LiteralPath "$PSScriptRoot/../skills" -Directory
if (Compare-Object $skillNames @($skillDirs.Name) -CaseSensitive) { throw 'Scrum Master skill list does not match' }

function Expect($Check, $Data, [string]$Expected = '') {
    $snapshot = ConvertTo-Json -InputObject $Data -Depth 20 | ConvertFrom-Json -AsHashtable
    $actual = ''
    try { & $Check $snapshot } catch { $actual = $_.Exception.Message }
    if ($actual -ne $Expected) { throw "Expected [$Expected], got [$actual]" }
    if ($Expected) { Write-Host "BLOCKED: $Expected" }
    else { Write-Host "PASS: $Check" }
}

$baseline = 'a' * 40
$plan = @{
    mode = 'rehearsal'; sprint = 'S1'; baseline_sha = $baseline
    baseline = @{sha = $baseline; decision = 'passed'; evidence_ref = 'run/base'}
}
Expect Assert-SmPlanning $plan
$plan.baseline.decision = 'failed'
Expect Assert-SmPlanning $plan 'baseline rerun unavailable or failed'
$plan.baseline.decision = 'passed'
$plan.mode = 'formal'
Expect Assert-SmPlanning $plan 'formal start evidence missing or mismatched'
$plan.mode = 'rehearsal'
$plan.sprint = 'S2'
Expect Assert-SmPlanning $plan 'prior sprint closure missing or mismatched'
$plan.prior = @{
    sprint = 'S1'; mode = 'rehearsal'; merge_sha = $baseline; main_verified_sha = $baseline
    acceptance = 'passed'; main_validation = 'passed'; retrospective = 'passed'
    acceptance_ref = 'run/accepted'; merge_ref = 'run/merge'; main_ref = 'run/main'; retrospective_ref = 'run/retro'
}
Expect Assert-SmPlanning $plan
$plan.mode = 'formal'
$plan.prior.mode = 'formal'
$plan.start_approval_ref = 'fixture/series'
$plan.d1_pass_ref = 'fixture/rehearsal-run'
Expect Assert-SmPlanning $plan
$plan.d1_pass_ref = $null
Expect Assert-SmPlanning $plan 'formal start evidence missing'
$plan.mode = 'rehearsal'
$plan.prior.mode = 'rehearsal'
$plan.prior.main_verified_sha = 'b' * 40
Expect Assert-SmPlanning $plan 'prior sprint closure missing or mismatched'

$formal = @{
    sprint = 'S1'; mode = 'formal'; baseline_sha = $baseline; board = 'isolated'
    policy = @{leader = 'fixture-leader'; approval_source = 'fixture-authority'; d1_evidence_source = 'fixture-runs';
        rules_version = 'fixture-v1'; rules_sha = 'c' * 40}
}
$formal.start_approval = @{
    by = 'fixture-leader'; source = 'fixture-authority'; ref = 'fixture/start'; decision = 'approved'
    scope = 'formal-sprint-start'; sprint = 'S1'; baseline_sha = $baseline; board = 'isolated'
    rules_version = 'fixture-v1'; rules_sha = 'c' * 40
}
$formal.d1 = @{
    by = 'fixture-leader'; source = 'fixture-authority'; ref = 'fixture/waiver'; decision = 'waived'
    scope = 's1-start-d1-prerequisite'; sprint = 'S1'; baseline_sha = $baseline
    rules_version = 'fixture-v1'; rules_sha = 'c' * 40
}
Expect Assert-SmBaselineStart $formal
Expect Assert-SmBaselineReview $formal 'DevOps baseline unavailable, failed or mismatched'
$formal.start_approval.source = 'untrusted'
Expect Assert-SmBaselineStart $formal 'formal start evidence missing or mismatched'
$formal.start_approval.source = 'fixture-authority'
$formal.start_approval.rules_version = 'stale'
Expect Assert-SmBaselineStart $formal 'formal start evidence missing or mismatched'
$formal.start_approval.rules_version = 'fixture-v1'
$formal.d1.decision = 'passed'
Expect Assert-SmBaselineStart $formal 'invalid D1 pass or S1 waiver'
$waiver = $formal.d1
$formal.d1 = @{
    source = 'fixture-runs'; ref = 'fixture/d1-pass'; decision = 'passed'; scope = 'd1-rehearsal'
    rules_version = 'fixture-v1'; rules_sha = 'c' * 40
}
Expect Assert-SmBaselineStart $formal
$formal.d1 = $waiver
$formal.d1.decision = 'waived'
$formal.devops = @{role = 'devops'; sha = $baseline; decision = 'passed'; evidence_ref = 'run/devops'; run_ref = 'card/run-1'}
Expect Assert-SmBaselineReview $formal
Expect Assert-SmPlanning $formal 'independent QA baseline unavailable, failed or mismatched'
$formal.qa = @{role = 'qa'; sha = $baseline; decision = 'passed'; evidence_ref = 'run/qa'; run_ref = 'card/run-2'; reviewed_run_ref = 'card/run-1'}
Expect Assert-SmPlanning $formal

$dispatch = @{kind = 'design'; role = 'architect'; allowed = $true; dependencies_ready = $true; evidence_ref = 'card/design'}
Expect Assert-SmDispatch $dispatch
$dispatch.kind = 'development'
$dispatch.role = 'developer'
Expect Assert-SmDispatch $dispatch 'frozen RED or developer reproduction missing'
$dispatch.red = @{}
$dispatch.failure_kind = 'environment'
Expect Assert-SmDispatch $dispatch 'environment failure: return to DevOps'
$testSha = 'e' * 40
$testRef = "https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/commit/$testSha"
$dispatch += @{
    baseline_sha = $baseline; reproduced_test_sha = $testSha; reproduction_ref = 'run/developer-red'
    envelope = @{
        handoff_id = 'handoff-example'; stage = 'red'; producer = 'qa'; receiver = 'developer'
        requirement = 'PBI-999'; input_ref = $testSha; artifacts = @($testRef)
        done_when = 'Reproduced'; next_action = 'Implement'; delivered_at = '2026-01-01T00:00:00Z'; receipt = $null
    }
    freeze = @{
        test_sha = $testSha; files = @(@{path = 'example.test'; digest = 'sha256:' + ('a' * 64)})
        test_ids = @('TC01'); discovery_command = 'example-discover'; run_command = 'example-test'; reference_version = 'v1'
    }
}
$dispatch.failure_kind = 'functional'
$dispatch.red = @{
    requirement = 'PBI-999'; criteria = @('AC01'); test_case = 'TC01'; producer = 'qa'; receiver = 'developer'
    baseline_sha = $baseline; test_sha = $testSha; environment = 'isolated-example'; reproduce = 'example-test'
    observed = 'Expected nine nodes; observed one'; evidence = $testRef; next_action = 'Implement'; return_to = $null
    recheck = @{conclusion = 'accepted'; by = 'developer'; at = '2026-01-01T00:01:00Z'; note = 'Same assertion failed'}
    artifacts = @(@{type = 'test_commit'; url = $testRef})
}
Expect Assert-SmDispatch $dispatch
$dispatch.reproduced_test_sha = 'f' * 40
Expect Assert-SmDispatch $dispatch 'RED and freeze identifiers do not match'
$handoff = @{
    envelope = @{
        handoff_id = 'design-example'; stage = 'design'; producer = 'architect'; receiver = 'qa'
        requirement = 'PBI-999'; input_ref = 'srs@1'; artifacts = @('run/design')
        done_when = 'Testable acceptance criteria'; next_action = 'Design tests'; delivered_at = '2026-01-01T00:00:00Z'
        receipt = @{by = 'qa'; first_action_at = '2026-01-01T00:01:00Z'; conclusion = 'accepted'; note = 'AC and API contract checked'}
    }
    expected_input_ref = 'srs@1'; evidence_verified = $true
}
Expect Assert-SmHandoff $handoff
$handoff.envelope.receipt.by = 'devops'
Expect Assert-SmHandoff $handoff 'handoff receipt missing or invalid'
$handoff.envelope.receipt.by = 'qa'
$handoff.expected_input_ref = 'srs@2'
Expect Assert-SmHandoff $handoff 'handoff input or evidence mismatch'
$dispatch.reproduced_test_sha = $testSha
$dispatch.expected_input_ref = $testSha
$dispatch.evidence_verified = $true
$dispatch.envelope.receipt = @{by = 'developer'; first_action_at = '2026-01-01T00:01:00Z'; conclusion = 'accepted'; note = 'Same assertion'}
Expect Assert-SmHandoff $dispatch
$dispatch.envelope.input_ref = $baseline
$dispatch.expected_input_ref = $baseline
Expect Assert-SmHandoff $dispatch 'RED and freeze identifiers do not match'
Expect Assert-SmDispatch $dispatch 'RED and freeze identifiers do not match'
$dispatch.envelope.input_ref = $testSha
$dispatch.expected_input_ref = $testSha
$dispatch.failure_kind = 'environment'
Expect Assert-SmHandoff $dispatch 'environment failure: return to DevOps'

$lookup = @{ lookup_ref = 'kanban/readback'; lookup_complete = $true; matching_card_ids = @() }
Expect { param($snapshot) if ((Get-SmDispatchAction $snapshot) -ne 'CREATE_ELIGIBLE') { throw 'unexpected action' } } $lookup
$lookup.matching_card_ids = @('card-01')
Expect { param($snapshot) if ((Get-SmDispatchAction $snapshot) -ne 'REUSE_EXISTING') { throw 'unexpected action' } } $lookup
$lookup.matching_card_ids += 'card-02'
Expect { param($snapshot) Get-SmDispatchAction $snapshot } $lookup 'duplicate dispatch matches'
$lookup.lookup_complete = $false
Expect { param($snapshot) Get-SmDispatchAction $snapshot } $lookup 'dispatch lookup unavailable'

$blocker = @{
    task_id = 'card-01'; owner = 'devops'; cause = 'environment'; status = 'blocked'; action = 'resume'
    input_ref = 'build@1'; recovered_input_ref = 'build@1'; incident_ref = 'run/incident'
    recovery_ref = 'run/recovery'; readback_ref = 'kanban/card-01'; environment_check_ref = 'run/health'
    replay_ref = 'run/qa-replay'; replay_decision = 'passed'
}
Expect Assert-SmBlocker $blocker
$blocker.replay_ref = $null
Expect Assert-SmBlocker $blocker 'environment recovery or QA replay missing'
$blocker.replay_ref = 'run/qa-replay'
$blocker.recovered_input_ref = 'build@2'
Expect Assert-SmBlocker $blocker 'recovery evidence missing or changed input'
$blocker.action = 'record'
Expect Assert-SmBlocker $blocker

$retro = @{
    sprint = 'S1'; next_sprint = 'S2'; retrospective_ref = 'retro/s1'; report_ref = 'report/s1'
    improvement = @{
        id = 'IMP-01'; owner = 'qa'; issue_ref = 'run/issue'; baseline_version = 'rules@1'; changed_version = 'rules@2'
        baseline_input = 'sample-v1'; changed_input = 'sample-v1'; baseline_environment = 'env-v1'; changed_environment = 'env-v1'
        before_ref = 'run/before'; after_ref = 'run/after'; decision = 'adopted'; followup_sprint = 'S2'; followup_ref = 'kanban/followup'
    }
}
Expect Assert-SmRetrospective $retro
$retro.improvement.followup_ref = $null
Expect Assert-SmRetrospective $retro 'next sprint improvement follow-up missing'
$retro.improvement.followup_ref = 'kanban/followup'
$retro.improvement.changed_input = 'sample-v2'
Expect Assert-SmRetrospective $retro 'improvement comparison evidence missing or incompatible'

$candidate = @{
    sprint = 'S1'; pr = 123; head_sha = 'b' * 40; base_sha = $baseline
    tested_sha = 'c' * 40; build_id = 'example-build'; artifact_hash = 'sha256:' + ('d' * 64)
}
$acceptance = $candidate.Clone()
$acceptance += @{
    record_id = ('a' * 64); reviewer_ref = 'human-reviewer'; at = '2026-01-01T00:00:00Z'
    decision = 'passed'; defects = @()
    checks = @(@{ac = 'AC01'; steps = 'Open simulation results'; expected = 'Nine nodes'; actual = 'Nine nodes'; evidence_ref = ('dialogue/' + ('a' * 64))})
}
$merge = @{
    kind = 'formal'; target = 'main'; candidate = $candidate; acceptance = $acceptance
    current_head = $candidate.head_sha; current_base = $candidate.base_sha; current_pr = 123
    original_acceptance_ref = ('dialogue/' + ('a' * 64)); latest_record_id = ('a' * 64)
    expected_reviewer = 'human-reviewer'; observed_at = '2026-01-01T00:03:00Z'
    candidate_at = '2026-01-01T00:00:00Z'
    qa = @{candidate = $candidate.Clone(); decision = 'passed'; independent = $true; report_ref = 'qa/report'; at = '2026-01-01T00:00:00Z'; required_ac = @('AC01')}
    pr_author = 'developer'; actor = 'scrum-master'; authorized_actor = 'scrum-master'
    expected_architect = 'architect'; merge_authorization_ref = 'policy/authorization'
    protected = $true; base_locked = $true; expected_head_enforced = $true; merge_method = 'merge'
    mergeable = $true; unresolved_reviews = 0; state = 'open'
    test_branch = 'test/s1-example'; test_sha = 'e' * 40; test_ancestor = $true; has_implementation = $true; source_ref = 'git/ancestry'
    review = @{decision = 'passed'; role = 'architect'; reviewer_ref = 'architect'; head_sha = $candidate.head_sha; at = '2026-01-01T00:00:00Z'; evidence_ref = 'pr/review'}
    integration = @{decision = 'passed'; candidate = $candidate.Clone(); evidence_ref = 'ci/integration'}
    policy_ref = 'repo/branch-policy'; required_checks = @(@{name = 'integration'; checkout = 'tested_sha'; rules_version = 'v1'})
    ci = @(@{name = 'integration'; result = 'success'; checkout_sha = $candidate.tested_sha; evidence_ref = 'ci/job'; rules_version = 'v1'})
}
Expect Assert-SmMerge $merge
$merge.original_acceptance_ref = 'acceptance/old'
Expect Assert-SmMerge $merge 'acceptance source or reviewer mismatch'
$merge.original_acceptance_ref = 'dialogue/' + $acceptance.record_id
$acceptance.checks[0].evidence_ref = 'other'
Expect Assert-SmMerge $merge 'acceptance dialogue mismatch'
$acceptance.checks[0].evidence_ref = $merge.original_acceptance_ref
$merge.current_head = 'f' * 40
Expect Assert-SmMerge $merge 'PR, head or base moved'
$merge.current_head = $candidate.head_sha
$merge.current_base = 'f' * 40
Expect Assert-SmMerge $merge 'PR, head or base moved'
$merge.current_base = $candidate.base_sha
$acceptance.artifact_hash = 'sha256:' + ('e' * 64)
Expect Assert-SmMerge $merge 'Candidate mismatch: artifact_hash'
$acceptance.artifact_hash = $candidate.artifact_hash
$acceptance.at = '2025-12-31T23:59:59Z'
Expect Assert-SmMerge $merge 'acceptance is stale or out of order'
$acceptance.at = $merge.candidate_at
$merge.expected_reviewer = 'someone-else'
Expect Assert-SmMerge $merge 'acceptance source or reviewer mismatch'
$merge.expected_reviewer = $acceptance.reviewer_ref
$merge.actor = 'developer'
Expect Assert-SmMerge $merge 'merge identity or method denied'
$merge.actor = $merge.authorized_actor
$merge.protected = 'true'
Expect Assert-SmMerge $merge 'merge safeguard unavailable: protected'
$merge.protected = $true
$merge.base_locked = $false
Expect Assert-SmMerge $merge 'merge safeguard unavailable: base_locked'
$merge.base_locked = $true
$merge.unresolved_reviews = 1
Expect Assert-SmMerge $merge 'PR state, conflicts or unresolved review'
$merge.unresolved_reviews = 0
$merge.mergeable = $false
Expect Assert-SmMerge $merge 'PR state, conflicts or unresolved review'
$merge.mergeable = $true
$merge.ci[0].result = 'pending'
Expect Assert-SmMerge $merge 'required CI blocked: integration'
$merge.ci[0].result = 'failure'
Expect Assert-SmMerge $merge 'required CI blocked: integration'
$merge.ci[0].result = 'success'
$merge.qa.candidate.build_id = 'replaced'
Expect Assert-SmMerge $merge 'QA candidate mismatch: build_id'
$merge.qa.candidate.build_id = $candidate.build_id
$merge.acceptance = $null
Expect Assert-SmMerge $merge 'Schema mismatch: acceptance'
$merge.acceptance = $acceptance
$merge.Remove('qa')
Expect Assert-SmMerge $merge 'independent QA report missing'
$merge.acceptance = $null
$merge.kind = 'preparation'
Expect Assert-SmMerge $merge 'preparation PR may only target setup/d1-foundation'
$merge.target = 'setup/d1-foundation'
Expect Assert-SmMerge $merge
