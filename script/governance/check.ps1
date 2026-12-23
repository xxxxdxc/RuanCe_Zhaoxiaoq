#Requires -Version 7.4
[CmdletBinding()]
param([switch]$SelfTest)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$Root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$Schemas = Join-Path $Root 'standards/schemas'

function Read-D1Text([string]$Path) {
    $result = Get-Content -LiteralPath (Join-Path $Root $Path) -Encoding utf8 -Raw
    if ([string]::IsNullOrWhiteSpace($result)) { throw "Empty file: $Path" }
    return $result
}

function Assert-D1Schema([string]$Name, $Record) {
    $schema = Join-Path $Schemas "$Name.schema.json"
    $json = ConvertTo-Json -InputObject $Record -Depth 20 -Compress
    if (!(Test-Json -Json $json -SchemaFile $schema -ErrorAction SilentlyContinue)) {
        throw "Schema mismatch: $Name"
    }
}

function Assert-D1Handoff($Envelope, $TestCard) {
    Assert-D1Schema 'handoff' $Envelope
    $routes = @{
        planning = 'scrum-master/architect'
        design = 'architect/qa'
        red = 'qa/developer'
        review = 'developer/architect'
        build = 'architect/devops'
        retest = 'devops/qa'
        report = 'qa/scrum-master'
    }
    if ($routes[$Envelope.stage] -cne "$($Envelope.producer)/$($Envelope.receiver)") {
        throw 'Incorrect handoff direction'
    }
    if ($Envelope.stage -eq 'red') {
        Assert-D1Schema 'red' $TestCard
        if ($TestCard.requirement -cne $Envelope.requirement -or
            $TestCard.test_sha -ceq $TestCard.baseline_sha -or
            $TestCard.recheck.conclusion -cne 'accepted') {
            throw 'RED is not ready for implementation'
        }
    }
}

function Assert-D1CandidateMatch($Candidate, $Record) {
    Assert-D1Schema 'candidate' $Candidate
    Assert-D1Schema 'acceptance' $Record
    if ($Record.decision -cne 'passed') { throw 'Missing pass decision' }
    foreach ($key in 'sprint','pr','head_sha','base_sha','tested_sha','build_id','artifact_hash') {
        if ($Candidate[$key] -cne $Record[$key]) { throw "Candidate mismatch: $key" }
    }
    # No approval, identity check, remote action or merge is performed here.
}

function Assert-D1FrozenIds($Manifest, [string[]]$Executed, [string[]]$Skipped) {
    Assert-D1Schema 'freeze' $Manifest
    foreach ($id in $Manifest.test_ids) {
        if ($id -cnotin $Executed -or $id -cin $Skipped) { throw "Frozen test omitted: $id" }
    }
}

$backlog = Read-D1Text 'product-backlog.yaml' | ConvertFrom-Json -AsHashtable
Assert-D1Schema 'backlog' $backlog
$policy = Read-D1Text 'standards/permissions.yaml' | ConvertFrom-Json -AsHashtable
$architecture = Read-D1Text 'standards/architecture.yaml' | ConvertFrom-Json -AsHashtable
foreach ($id in 'ARCH-01','ARCH-02','ARCH-03') {
    if ($id -cnotin $architecture.rules.id) { throw "Missing rule: $id" }
}
foreach ($role in 'scrum-master','architect','developer','qa','devops') {
    if (!$policy.roles.Contains($role)) { throw "Missing policy: $role" }
    $soul = Read-D1Text "agents/$role/SOUL.md"
    $skills = @(Get-ChildItem -LiteralPath (Join-Path $Root "agents/$role/skills") -Directory)
    if (!$skills.Count) { throw "Missing skills: $role" }
    foreach ($skill in $skills) {
        $skillFile = "skills/$($skill.Name)/SKILL.md"
        $skillContent = Read-D1Text "agents/$role/$skillFile"
        if (!$soul.Contains($skillFile) -or !$skillContent.Contains("name: $($skill.Name)") -or
            $skillContent -notmatch '(?m)^description: \S') { throw "Invalid skill: $role/$skillFile" }
    }
}
foreach ($file in 'AGENTS.md','SDP.md','doc/baselines.md','docs/adr/README.md','tests/index.md',
    'templates/handoff/README.md','templates/acceptance/README.md','templates/evidence/README.md') {
    $null = Read-D1Text $file
}
foreach ($name in 'plan','srs','sad','api-contract','adr','test-plan','test-cases','implementation',
    'deployment','test-report','sprint-report','trace','run','retrospective','review','manifest') {
    $null = Read-D1Text "templates/sprint/$name.md"
}
Write-Host 'D1 layout and backlog checks passed. No runtime or release approval.'
if ($SelfTest) {
    . (Join-Path $Root 'tests/governance/check.tests.ps1')
}
