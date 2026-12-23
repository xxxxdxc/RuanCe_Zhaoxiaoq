# Synthetic in-memory fixtures. Never use as Sprint evidence.
function Assert-D1Rejection([string]$Expected, [scriptblock]$Action) {
    try { & $Action }
    catch {
        if ($_.Exception.Message -cne $Expected) { throw }
        Write-Host "Rejected as expected: $Expected"
        return
    }
    throw "Expected rejection: $Expected"
}

$fixtureBacklog = @{
    schema_version = 1
    product_goals = $backlog.product_goals
    candidates = @()
}
Assert-D1Backlog $fixtureBacklog
$pbi = @{
    id='PBI-999'; parent_goal='GOAL-001'
    parent_goal_revision=($backlog.product_goals | Where-Object id -CEQ 'GOAL-001').revision
    revision=1; outcome='Synthetic behavior'; acceptance_draft=@('Given input A, observe output B')
}
$fixtureBacklog.candidates = @($pbi)
Assert-D1Backlog $fixtureBacklog
$duplicate = $pbi.Clone()
$duplicate.revision = 2
$fixtureBacklog.candidates = @($pbi, $duplicate)
Assert-D1Rejection 'Duplicate backlog candidate: PBI-999' { Assert-D1Backlog $fixtureBacklog }
$fixtureBacklog.candidates = @($pbi)
$goalId = $pbi.parent_goal
$pbi.parent_goal = 'missing-fixture-goal'
Assert-D1Rejection 'Invalid parent goal revision: PBI-999' { Assert-D1Backlog $fixtureBacklog }
$pbi.parent_goal = $goalId
$pbi.parent_goal_revision++
Assert-D1Rejection 'Invalid parent goal revision: PBI-999' { Assert-D1Backlog $fixtureBacklog }
$pbi.parent_goal_revision--
foreach ($draft in @(@(), @('  '))) {
    $pbi.acceptance_draft = $draft
    Assert-D1Rejection 'Schema mismatch: backlog' { Assert-D1Backlog $fixtureBacklog }
}

$card = @{
    handoff_id='demo-1'; stage='design'; producer='architect'; receiver='qa'
    requirement='demo'; input_ref='demo-1'; artifacts=@('srs.md'); done_when='reviewed'
    next_action='design tests'; delivered_at='2026-01-01T00:00:00Z'; receipt=$null
}
Assert-D1Handoff $card $null
$card.stage='red'
Assert-D1Rejection 'Incorrect handoff direction' { Assert-D1Handoff $card $null }
$card.producer='qa'
$card.receiver='developer'
Assert-D1Rejection 'Schema mismatch: red' { Assert-D1Handoff $card $null }
$link = 'https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/commit/' + ('b' * 40)
$red = @{
    requirement='demo'; criteria=@('AC01'); test_case='TC01'; producer='qa'; receiver='developer'
    baseline_sha='a' * 40; test_sha='b' * 40; environment='fixture'; reproduce='demo'
    observed='expected 2, got 1'; evidence=$link; next_action='implement'; return_to=$null
    recheck=@{conclusion='accepted'; by='developer'; at='2026-01-01T00:01:00Z'; note='reproduced'}
    artifacts=@(@{type='test_commit'; url=$link})
}
Assert-D1Handoff $card $red
$red.evidence='local-only'
Assert-D1Rejection 'Schema mismatch: red' { Assert-D1Handoff $card $red }
$red.evidence=$link
$red.recheck.conclusion='returned'
$red.return_to='devops'
Assert-D1Rejection 'RED is not ready for implementation' { Assert-D1Handoff $card $red }

$hash = 'sha256:' + ('e' * 64)
$manifest = @{
    test_sha='b' * 40; files=@(@{path='demo'; digest=$hash}); test_ids=@('TC01')
    discovery_command='list'; run_command='run'; reference_version='fixture'
}
Assert-D1FrozenIds $manifest @('TC01','developer-test') @()
Assert-D1Rejection 'Frozen test omitted: TC01' { Assert-D1FrozenIds $manifest @('TC01') @('TC01') }
Assert-D1Rejection 'Frozen test omitted: TC01' { Assert-D1FrozenIds $manifest @('other') @() }

$candidate = @{
    sprint='S1'; pr=1; head_sha='c' * 40; base_sha='a' * 40
    tested_sha='d' * 40; build_id='demo'; artifact_hash=$hash
}
$record = $candidate + @{
    record_id='demo'; reviewer_ref='fixture'; at='2026-01-01T01:00:00Z'; decision='passed'
    checks=@(@{ac='AC01'; steps='demo'; expected='2'; actual='2'; evidence_ref='fixture'})
    defects=@()
}
Assert-D1CandidateMatch $candidate $record
foreach ($key in 'head_sha','base_sha','tested_sha','artifact_hash','build_id') {
    $changed = $candidate.Clone()
    $changed[$key] = switch ($key) {
        'artifact_hash' { 'sha256:' + ('f' * 64) }
        'build_id' { 'rebuilt' }
        default { 'f' * 40 }
    }
    Assert-D1Rejection "Candidate mismatch: $key" { Assert-D1CandidateMatch $changed $record }
}
$record.decision='pending'
Assert-D1Rejection 'Missing pass decision' { Assert-D1CandidateMatch $candidate $record }
Write-Host 'Synthetic D1 contract checks passed.'
