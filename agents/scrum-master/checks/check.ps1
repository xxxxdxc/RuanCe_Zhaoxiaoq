#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('baseline-start','baseline-review','planning','dispatch','handoff','candidate','blocker','merge','retrospective')][string]$Gate,
    [Parameter(Mandatory)][string]$Snapshot,
    [string]$BuildPlan, [string]$BuildDir, [string]$Artifact
)
$ErrorActionPreference = 'Stop'
try {
    . "$PSScriptRoot/rules.ps1"
    $data = Get-Content -LiteralPath $Snapshot -Raw -Encoding utf8 | ConvertFrom-Json -AsHashtable
    if ($data -isnot [System.Collections.IDictionary]) { throw 'snapshot must be a JSON object' }
    switch ($Gate) {
        'baseline-start' { Assert-SmBaselineStart $data }
        'baseline-review' { Assert-SmBaselineReview $data }
        planning { Assert-SmPlanning $data }
        dispatch {
            $action = Get-SmDispatchAction $data
            if ($action -eq 'REUSE_EXISTING') {
                Write-Output "REUSE_EXISTING: $($data.matching_card_ids[0])"
                return
            }
            Assert-SmDispatch $data
        }
        handoff { Assert-SmHandoff $data $BuildPlan $BuildDir $Artifact }
        candidate {
            if ($data.envelope.stage -cnotin 'build','retest') { throw 'select build or retest handoff' }
            Assert-SmHandoffInputs $data $BuildPlan $BuildDir $Artifact
            Write-Output "VERSION_ONLY: $($data.envelope.stage) offline, no receipt or release approval"
            return
        }
        blocker { Assert-SmBlocker $data }
        merge { Assert-SmMerge $data }
        retrospective { Assert-SmRetrospective $data }
    }
    if ($Gate -eq 'merge' -and $data.kind -ceq 'preparation') {
        Write-Output 'PREPARATION_ONLY: route for preparation review'
    } else {
        Write-Output 'OFFLINE_PASS: supplied snapshot only'
    }
} catch {
    Write-Output "BLOCKED: $($_.Exception.Message)"
    exit 1
}
