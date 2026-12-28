#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('baseline-start','baseline-review','planning','dispatch','handoff','candidate','blocker','merge','retrospective')][string]$Gate,
    [Parameter(Mandatory)][string]$Snapshot,
    [string]$BuildPlan, [string]$BuildDir, [string]$Artifact
)
dynamicparam {
    # Keep the host control directory specific to dispatch and out of the shared positional parameters.
    if ($Gate -eq 'dispatch') {
        $parameters = [System.Management.Automation.RuntimeDefinedParameterDictionary]::new()
        $parameters.Add('ControlDir', [System.Management.Automation.RuntimeDefinedParameter]::new(
            'ControlDir', [string], @([System.Management.Automation.ParameterAttribute]::new())))
        $parameters
    }
}
end {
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
            $ControlDir = $PSBoundParameters['ControlDir']
            if (!$ControlDir) { throw 'Profile evidence missing. Supply -ControlDir from the SM host.' }
            $result = & python -I -B (Join-Path $Root 'script/governance/profile_gate.py') --control-dir $ControlDir
            if ($LASTEXITCODE -ne 0 -or $result -isnot [string] -or $result -cnotlike 'PROFILE_MATCH:*') {
                throw "Profile check failed. Pause dispatch and verify controlled evidence. $result"
            }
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
}
