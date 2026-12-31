#Requires -Version 7.4
. "$PSScriptRoot/../../../script/governance/check.ps1"
# Missing snapshot fields are handled as missing evidence by the predicates below.
Set-StrictMode -Off

function Test-SmText($Value) {
    return $Value -is [string] -and $Value -match '\S'
}

function ConvertTo-SmInstant($Value) {
    if ($Value -is [datetimeoffset]) { return $Value }
    if ($Value -is [datetime] -and $Value.Kind -ne 'Unspecified') { return [datetimeoffset]$Value }
    $instant = [datetimeoffset]::MinValue
    if ($Value -is [string] -and $Value -cmatch '^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d+)?(?:Z|[+-]\d\d:\d\d)$' -and
        [datetimeoffset]::TryParse($Value, [cultureinfo]::InvariantCulture, [Globalization.DateTimeStyles]::None, [ref]$instant)) {
        return $instant
    }
    throw 'timestamp missing or invalid'
}

function Assert-SmStartAuthorization($Data) {
    if ($Data.sprint -cnotmatch '^S[1-4]$' -or $Data.baseline_sha -cnotmatch '^[0-9a-f]{40}$' -or
        $Data.mode -cnotin 'rehearsal','formal') { throw 'invalid planning context' }
    if ($Data.mode -ceq 'rehearsal') { return }
    if ($Data.sprint -cne 'S1') {
        if (!(Test-SmText $Data.start_approval_ref) -or !(Test-SmText $Data.d1_pass_ref)) {
            throw 'formal start evidence missing'
        }
        return
    }

    $approval = $Data.start_approval
    $policy = $Data.policy
    if (!(Test-SmText $policy.leader) -or !(Test-SmText $policy.approval_source) -or
        !(Test-SmText $policy.rules_version) -or $policy.rules_sha -cnotmatch '^[0-9a-f]{40}$' -or
        $approval.by -cne $policy.leader -or $approval.source -cne $policy.approval_source -or
        !(Test-SmText $approval.ref) -or $approval.decision -cne 'approved' -or
        $approval.scope -cne 'formal-sprint-start' -or $approval.sprint -cne $Data.sprint -or
        $approval.baseline_sha -cne $Data.baseline_sha -or $approval.rules_version -cne $policy.rules_version -or
        $approval.rules_sha -cne $policy.rules_sha) { throw 'formal start evidence missing or mismatched' }

    $d1 = $Data.d1
    if (!(Test-SmText $d1.ref) -or $d1.ref -ceq $approval.ref -or
        $d1.rules_sha -cne $policy.rules_sha -or $d1.rules_version -cne $policy.rules_version) {
        throw 'D1 evidence missing or mismatched'
    }
    if ($d1.decision -ceq 'passed' -and $d1.scope -ceq 'd1-rehearsal' -and
        $d1.source -ceq $policy.d1_evidence_source -and (Test-SmText $d1.source)) { return }
    if ($d1.decision -ceq 'waived' -and
        $d1.scope -ceq 's1-start-d1-prerequisite' -and $d1.by -ceq $policy.leader -and
        $d1.source -ceq $policy.approval_source -and $d1.sprint -ceq $Data.sprint -and
        $d1.baseline_sha -ceq $Data.baseline_sha) { return }
    throw 'invalid D1 pass or S1 waiver'
}

function Assert-SmBaselineStart($Data) {
    Assert-SmStartAuthorization $Data
    if ($Data.sprint -cne 'S1' -or $Data.mode -cne 'formal') { throw 'formal S1 baseline context required' }
    if (!(Test-SmText $Data.board) -or $Data.start_approval.board -cne $Data.board) {
        throw 'S1 board outside approved scope'
    }
}

function Assert-SmBaselineReview($Data) {
    Assert-SmBaselineStart $Data
    $run = $Data.devops
    if ($run.role -cne 'devops' -or $run.sha -cne $Data.baseline_sha -or $run.decision -cne 'passed' -or
        !(Test-SmText $run.evidence_ref) -or !(Test-SmText $run.run_ref)) {
        throw 'DevOps baseline unavailable, failed or mismatched'
    }
}

function Assert-SmPlanning($Data) {
    if ($Data.sprint -ceq 'S1' -and $Data.mode -ceq 'formal') {
        Assert-SmBaselineReview $Data
        $qa = $Data.qa
        if ($qa.role -cne 'qa' -or $qa.sha -cne $Data.baseline_sha -or $qa.decision -cne 'passed' -or
            $qa.reviewed_run_ref -cne $Data.devops.run_ref -or !(Test-SmText $qa.run_ref) -or
            !(Test-SmText $qa.evidence_ref) -or $qa.run_ref -ceq $Data.devops.run_ref -or
            $qa.evidence_ref -ceq $Data.devops.evidence_ref) {
            throw 'independent QA baseline unavailable, failed or mismatched'
        }
        return
    }
    Assert-SmStartAuthorization $Data
    if ($Data.sprint -ceq 'S1') {
        if ($Data.baseline.sha -cne $Data.baseline_sha -or $Data.baseline.decision -cne 'passed' -or
            !(Test-SmText $Data.baseline.evidence_ref)) { throw 'baseline rerun unavailable or failed' }
        return
    }
    $previous = 'S' + ([int]$Data.sprint.Substring(1) - 1)
    $prior = $Data.prior
    if ($prior.sprint -cne $previous -or $prior.mode -cne $Data.mode -or
        $prior.merge_sha -cne $Data.baseline_sha -or $prior.main_verified_sha -cne $Data.baseline_sha -or
        $prior.acceptance -cne 'passed' -or $prior.main_validation -cne 'passed' -or
        $prior.retrospective -cne 'passed' -or !(Test-SmText $prior.acceptance_ref) -or
        !(Test-SmText $prior.merge_ref) -or !(Test-SmText $prior.main_ref) -or !(Test-SmText $prior.retrospective_ref)) {
        throw 'prior sprint closure missing or mismatched'
    }
}

function Assert-SmDispatch($Data) {
    $roles = @{design = 'architect'; environment = 'devops'; red = 'qa'; development = 'developer';
        review = 'architect'; build = 'devops'; retest = 'qa'}
    if (!(Test-SmText $Data.kind) -or $Data.kind -cnotin $roles.Keys -or $roles[$Data.kind] -cne $Data.role -or
        $Data.allowed -isnot [bool] -or !$Data.allowed -or
        $Data.dependencies_ready -isnot [bool] -or !$Data.dependencies_ready -or !(Test-SmText $Data.evidence_ref)) {
        throw 'role, scope or dependency evidence missing'
    }
    if ($Data.kind -cne 'development') { return }
    Assert-SmFrozenRed $Data
}

function Get-SmDispatchAction($Data) {
    if ($Data.lookup_complete -isnot [bool] -or !$Data.lookup_complete -or !(Test-SmText $Data.lookup_ref) -or
        $Data.matching_card_ids -isnot [array]) { throw 'dispatch lookup unavailable' }
    if ($Data.matching_card_ids.Count -gt 1) { throw 'duplicate dispatch matches' }
    if ($Data.matching_card_ids.Count -eq 1) {
        if (!(Test-SmText $Data.matching_card_ids[0])) { throw 'dispatch lookup unavailable' }
        return 'REUSE_EXISTING'
    }
    return 'CREATE_ELIGIBLE'
}

function Assert-SmHandoffInputs($Data, $BuildPlan, $BuildDir, $Artifact) {
    $envelope = $Data.envelope
    if (!(Test-SmText $Data.expected_input_ref) -or $envelope.input_ref -cne $Data.expected_input_ref -or
        $Data.evidence_verified -isnot [bool] -or !$Data.evidence_verified) { throw 'handoff input or evidence mismatch' }
    if ($envelope.stage -ceq 'red') { Assert-SmFrozenRed $Data }
    else { Assert-D1Handoff $envelope $null }
    if ($envelope.stage -cin 'build','retest') {
        . "$PSScriptRoot/../../devops/checks/candidate.ps1"
        Assert-CandidateInputs $Data $BuildPlan $BuildDir $Artifact
    }
}

function Assert-SmHandoff($Data, $BuildPlan, $BuildDir, $Artifact) {
    Assert-SmHandoffInputs $Data $BuildPlan $BuildDir $Artifact
    $envelope = $Data.envelope
    $receipt = $envelope.receipt
    if (!$receipt -or $receipt.conclusion -cne 'accepted' -or $receipt.by -cne $envelope.receiver -or
        (ConvertTo-SmInstant $receipt.first_action_at) -lt (ConvertTo-SmInstant $envelope.delivered_at)) {
        throw 'handoff receipt missing or invalid'
    }
    if ($envelope.stage -ceq 'report') {
        try {
            Assert-D1Schema candidate $Data.candidate
            if ((ConvertTo-SmInstant $receipt.first_action_at) -gt [datetimeoffset]::UtcNow) {
                throw 'reread QA report receipt from source'
            }
            $gate = "$PSScriptRoot/../../qa/checks/acceptance.py"
            $inputData = @{candidate=$Data.candidate; test_sha=$Data.test_sha; envelope=$envelope}
            $result = $inputData | ConvertTo-Json -Depth 20 -Compress | & python -I -B $gate
            if ($LASTEXITCODE -ne 0 -or !$result) { throw "QA probe failed. $result" }
            Write-Output "REPORT_RECHECK: $result"
        } catch {
            throw "WITHDRAW: restore approved QA evidence and recheck on lab host. $($_.Exception.Message)"
        }
    }
}

function Assert-SmFrozenRed($Data) {
    if ($Data.failure_kind -ceq 'environment') { throw 'environment failure: return to DevOps' }
    if ($Data.failure_kind -cne 'functional' -or !$Data.envelope -or !$Data.red -or !$Data.freeze -or
        !(Test-SmText $Data.reproduction_ref)) { throw 'frozen RED or developer reproduction missing' }
    Assert-D1Handoff $Data.envelope $Data.red
    Assert-D1Schema 'freeze' $Data.freeze
    if ($Data.envelope.stage -cne 'red' -or $Data.baseline_sha -cne $Data.red.baseline_sha -or
        $Data.envelope.input_ref -cne $Data.red.test_sha -or
        $Data.red.test_sha -cne $Data.freeze.test_sha -or $Data.red.test_sha -cne $Data.reproduced_test_sha -or
        $Data.red.test_case -cnotin $Data.freeze.test_ids) { throw 'RED and freeze identifiers do not match' }
}

function Assert-SmBlocker($Data) {
    if (!(Test-SmText $Data.task_id) -or !(Test-SmText $Data.owner) -or !(Test-SmText $Data.input_ref) -or
        !(Test-SmText $Data.incident_ref) -or $Data.status -cnotin 'blocked','returned' -or
        $Data.cause -cnotin 'environment','quota','timeout','offline','notification','evidence','permission','criteria' -or
        $Data.action -cnotin 'record','resume') { throw 'incident record incomplete' }
    if ($Data.action -ceq 'record') { return }
    if ($Data.recovered_input_ref -cne $Data.input_ref -or !(Test-SmText $Data.recovery_ref) -or
        !(Test-SmText $Data.readback_ref)) { throw 'recovery evidence missing or changed input' }
    if ($Data.cause -cin 'environment','offline' -and (!(Test-SmText $Data.environment_check_ref) -or
        !(Test-SmText $Data.replay_ref) -or $Data.replay_decision -cne 'passed')) {
        throw 'environment recovery or QA replay missing'
    }
    if ($Data.cause -cin 'notification','permission','criteria' -and !(Test-SmText $Data.decision_ref)) {
        throw 'authorized decision or delivery readback missing'
    }
    if ($Data.cause -ceq 'quota' -and (!(Test-SmText $Data.probe_ref) -or $Data.budget_covers_next -isnot [bool] -or
        !$Data.budget_covers_next)) { throw 'quota recovery evidence missing' }
}

function Assert-SmRetrospective($Data) {
    if ($Data.sprint -cnotmatch '^S[1-4]$' -or !(Test-SmText $Data.retrospective_ref) -or
        !(Test-SmText $Data.report_ref)) { throw 'sprint closure reports missing' }
    $improvement = $Data.improvement
    foreach ($field in 'id','owner','issue_ref','baseline_version','changed_version','baseline_input',
        'baseline_environment','before_ref','after_ref') {
        if (!$improvement -or !(Test-SmText $improvement[$field])) {
            throw 'improvement comparison evidence missing or incompatible'
        }
    }
    if ($improvement.baseline_input -cne $improvement.changed_input -or
        $improvement.baseline_environment -cne $improvement.changed_environment -or
        $improvement.baseline_version -ceq $improvement.changed_version -or
        $improvement.before_ref -ceq $improvement.after_ref -or
        $improvement.decision -cnotin 'adopted','reverted','redesign') {
        throw 'improvement comparison evidence missing or incompatible'
    }
    if ($Data.sprint -ceq 'S4') {
        if (!(Test-SmText $Data.final_review_ref)) { throw 'final sprint experiment review missing' }
        return
    }
    $next = 'S' + ([int]$Data.sprint.Substring(1) + 1)
    if ($Data.next_sprint -cne $next -or $improvement.followup_sprint -cne $next -or
        !(Test-SmText $improvement.followup_ref)) { throw 'next sprint improvement follow-up missing' }
}

function Assert-SmMerge($Data) {
    if ($Data.kind -ceq 'preparation') {
        if ($Data.target -cne 'setup/d1-foundation') { throw 'preparation PR may only target setup/d1-foundation' }
        return
    }
    if ($Data.kind -cne 'formal' -or $Data.target -cne 'main') { throw 'invalid formal PR target or kind' }
    $candidate = $Data.candidate
    Assert-D1CandidateMatch $candidate $Data.acceptance
    if (($Data.current_pr -isnot [int] -and $Data.current_pr -isnot [long]) -or $Data.current_pr -ne $candidate.pr -or
        $Data.current_head -cne $candidate.head_sha -or $Data.current_base -cne $candidate.base_sha) {
        throw 'PR, head or base moved'
    }
    $qa = $Data.qa
    if (!(Test-SmText $qa.report_ref) -or $qa.independent -isnot [bool] -or !$qa.independent -or
        $qa.decision -cne 'passed' -or $qa.required_ac.Count -lt 1) { throw 'independent QA report missing' }
    Assert-D1Schema 'candidate' $qa.candidate
    foreach ($key in $candidate.Keys) {
        if ($qa.candidate[$key] -cne $candidate[$key]) { throw "QA candidate mismatch: $key" }
    }
    $acceptance = $Data.acceptance
    if ($acceptance.record_id -cnotmatch '^[0-9a-f]{64}$' -or
        $Data.original_acceptance_ref -cne ('dialogue/' + $acceptance.record_id) -or
        $acceptance.record_id -cne $Data.latest_record_id -or
        $acceptance.reviewer_ref -cne $Data.expected_reviewer -or
        $acceptance.reviewer_ref -cin @($Data.actor, $Data.pr_author)) { throw 'acceptance source or reviewer mismatch' }
    foreach ($item in $acceptance.checks) {
        if ($item.evidence_ref -cne $Data.original_acceptance_ref) { throw 'acceptance dialogue mismatch' }
    }
    foreach ($ac in $qa.required_ac) {
        if (!(Test-SmText $ac) -or $ac -cnotin $acceptance.checks.ac) { throw 'required AC missing from acceptance' }
    }
    $observedAt = ConvertTo-SmInstant $Data.observed_at
    $builtAt = ConvertTo-SmInstant $Data.candidate_at
    $qaAt = ConvertTo-SmInstant $qa.at
    $signedAt = ConvertTo-SmInstant $acceptance.at
    if ($qaAt -lt $builtAt -or $signedAt -lt $qaAt -or $signedAt -gt $observedAt) {
        throw 'acceptance is stale or out of order'
    }
    $testPrefix = 'test/' + $candidate.sprint.ToLowerInvariant() + '-'
    if ($Data.test_branch -cnotmatch ('^' + [regex]::Escape($testPrefix) + '[a-z0-9][a-z0-9-]*$') -or
        $Data.test_sha -cnotmatch '^[0-9a-f]{40}$' -or $Data.test_sha -cin @($candidate.head_sha, $candidate.base_sha) -or
        $Data.test_ancestor -isnot [bool] -or !$Data.test_ancestor -or
        $Data.has_implementation -isnot [bool] -or !$Data.has_implementation -or
        !(Test-SmText $Data.source_ref)) { throw 'test ancestry or implementation evidence missing' }
    $review = $Data.review
    if ($review.role -cne 'architect' -or !(Test-SmText $review.reviewer_ref) -or
        $review.reviewer_ref -cne $Data.expected_architect -or $review.reviewer_ref -cin @($Data.pr_author, $Data.actor) -or
        $review.decision -cne 'passed' -or
        $review.head_sha -cne $candidate.head_sha -or !(Test-SmText $review.evidence_ref) -or
        (ConvertTo-SmInstant $review.at) -gt $builtAt) { throw 'architect review missing or stale' }
    if ($Data.state -cne 'open' -or $Data.mergeable -isnot [bool] -or !$Data.mergeable -or
        ($Data.unresolved_reviews -isnot [long] -and $Data.unresolved_reviews -isnot [int]) -or
        $Data.unresolved_reviews -ne 0) { throw 'PR state, conflicts or unresolved review' }
    $integration = $Data.integration
    if ($integration.decision -cne 'passed' -or !(Test-SmText $integration.evidence_ref)) {
        throw 'integration verification missing'
    }
    Assert-D1Schema 'candidate' $integration.candidate
    foreach ($key in $candidate.Keys) {
        if ($integration.candidate[$key] -cne $candidate[$key]) { throw "integration candidate mismatch: $key" }
    }
    if (!(Test-SmText $Data.policy_ref) -or $Data.required_checks.Count -lt 1) {
        throw 'required CI policy unavailable'
    }
    $names = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    foreach ($check in $Data.required_checks) {
        if (!(Test-SmText $check.name) -or !$names.Add($check.name) -or !(Test-SmText $check.rules_version) -or
            $check.checkout -cnotin 'head_sha','tested_sha') { throw 'invalid required CI policy' }
        $runs = @($Data.ci | Where-Object { $_.name -ceq $check.name })
        if ($runs.Count -ne 1 -or $runs[0].result -cne 'success' -or
            $runs[0].checkout_sha -cne $candidate[$check.checkout] -or
            $runs[0].rules_version -cne $check.rules_version -or !(Test-SmText $runs[0].evidence_ref)) {
            throw "required CI blocked: $($check.name)"
        }
    }
    if (!(Test-SmText $Data.actor) -or !(Test-SmText $Data.pr_author) -or
        !(Test-SmText $Data.merge_authorization_ref) -or $Data.actor -cne $Data.authorized_actor -or
        $Data.actor -ceq $Data.pr_author -or $Data.merge_method -cne 'merge') { throw 'merge identity or method denied' }
    foreach ($key in 'protected','base_locked','expected_head_enforced') {
        if ($Data[$key] -isnot [bool] -or !$Data[$key]) { throw "merge safeguard unavailable: $key" }
    }
}
