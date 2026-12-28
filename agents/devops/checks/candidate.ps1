#Requires -Version 7.4
# Loaded by Assert-SmHandoff. The caller selects the checkout and evidence files.
function Invoke-CandidateGit {
    $output = git --no-replace-objects --literal-pathspecs @args
    if ($LASTEXITCODE) { throw "Git $($args[0]) failed, restore the complete checkout and retry" }
    $output
}

function Assert-CandidateAncestor($Label, $Sha, $Target) {
    if ($Sha -isnot [string] -or $Sha -cnotmatch '\A[0-9a-f]{40}\z' -or
        (Invoke-CandidateGit cat-file -t $Sha) -cne 'commit') {
        throw "$Label requires a full commit SHA"
    }
    git --no-replace-objects merge-base --is-ancestor $Sha $Target
    if ($LASTEXITCODE) { throw "$Label $Sha is not a verified ancestor of $Target, integrate and review again" }
}

function Get-CandidateHash($Path) {
    if (!(Test-Path -LiteralPath $Path -PathType Leaf)) { throw "restore missing evidence file $Path" }
    'sha256:' + (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash.ToLowerInvariant()
}

function Assert-CandidateFiles($Id, $Files, $Source, $Tested) {
    if ($Files -isnot [array] -or !$Files.Count) { throw "$Id supply nonempty files" }
    $seen = [Collections.Generic.HashSet[string]]::new()
    foreach ($file in $Files) {
        $path = $file.path
        if (!(Test-SmText $path) -or $path -match '[\\:\x00-\x1f]|(^|/)(\.{0,2})(/|$)' -or !$seen.Add($path) -or
            $file.digest -isnot [string] -or $file.digest -cnotmatch '\Asha256:[0-9a-f]{64}\z') {
            throw "$Id supply distinct repository file paths and SHA-256 digests"
        }
        $entry = Invoke-CandidateGit ls-tree -z $Source -- $path
        if ($entry -isnot [string] -or $entry -cnotmatch '\A100(644|755) blob ([0-9a-f]{40})\t') {
            throw "$Id restore regular file $path at $Source"
        }
        $blob = $Matches[2]
        if ($entry -cne (Invoke-CandidateGit ls-tree -z $Tested -- $path)) {
            throw "$Id $path changed or missing at $Tested, reconcile and obtain a revised handoff"
        }
        # Native redirection preserves raw Git blob bytes on PowerShell 7.4+.
        $tmp = New-TemporaryFile
        try {
            git --no-replace-objects cat-file blob $blob > $tmp.FullName
            if ($LASTEXITCODE -or (Get-CandidateHash $tmp.FullName) -cne $file.digest) {
                throw "$Id $path digest mismatch, verify original handoff"
            }
        } finally { Remove-Item -LiteralPath $tmp.FullName }
    }
}

function Get-CandidateIndex($Items, $Label) {
    if ($Items -isnot [array]) { throw "supply $Label array" }
    $index = [Collections.Generic.Dictionary[string,object]]::new([StringComparer]::Ordinal)
    foreach ($item in $Items) {
        if (!(Test-SmText $item.task_id) -or !$index.TryAdd($item.task_id, $item)) {
            throw "resolve missing or duplicate task_id in $Label"
        }
    }
    return $index
}

function Assert-CandidateInputs($Data, $BuildPlan, $BuildDir, $Artifact) {
    if (!$BuildPlan) { throw 'supply approved -BuildPlan and build_task dependencies' }
    $hash = Get-CandidateHash $BuildPlan
    if ($hash -cnotin $Data.envelope.artifacts) { throw 'restore approved BuildPlan digest in handoff artifacts' }
    $plan = Get-Content -LiteralPath $BuildPlan -Raw -Encoding utf8 | ConvertFrom-Json -AsHashtable
    $task = $Data.build_task
    $tested = $plan.tested_sha
    if ($plan -isnot [Collections.IDictionary] -or !(Test-SmText $plan.task_id) -or
        $task.task_id -isnot [string] -or $task.task_id -cne $plan.task_id -or
        $plan.sprint -isnot [string] -or $plan.sprint -cnotmatch '\AS[1-4]\z' -or
        $Data.current_head -isnot [string] -or $Data.current_head -cne $plan.head_sha -or
        $Data.current_base -isnot [string] -or $Data.current_base -cne $plan.base_sha) {
        throw 'refresh build task and review against current head/base'
    }
    $deps = Get-CandidateIndex $task.dependencies dependencies
    $required = Get-CandidateIndex $plan.required_inputs required_inputs
    $excluded = Get-CandidateIndex $plan.excluded_inputs excluded_inputs
    if (!$required.psbase.Count -or !$deps.psbase.Count) { throw 'restore dependencies and required_inputs' }
    foreach ($id in $deps.psbase.Keys) {
        if ($required.ContainsKey($id) -eq $excluded.ContainsKey($id)) {
            throw "$id missing or conflicting disposition, reconcile with build task"
        }
    }
    if ($required.psbase.Count + $excluded.psbase.Count -ne $deps.psbase.Count) { throw 'remove undeclared input cards' }
    foreach ($id in $excluded.psbase.Keys) {
        $row = $excluded[$id]
        if (!(Test-SmText $row.reason) -or !(Test-SmText $row.approval_ref) -or
            !(Test-SmText $deps[$id].approval_ref) -or $row.approval_ref -cne $deps[$id].approval_ref) {
            throw "$id reconcile exclusion with approval record"
        }
    }
    if ($tested -isnot [string] -or $tested -cne (Invoke-CandidateGit rev-parse HEAD) -or
        (Invoke-CandidateGit rev-parse --show-prefix) -or (Invoke-CandidateGit status --porcelain -uall)) {
        throw 'use a clean checkout rooted at tested_sha'
    }
    Assert-CandidateAncestor head_sha $plan.head_sha $tested
    Assert-CandidateAncestor base_sha $plan.base_sha $tested
    if ($Data.envelope.stage -ceq 'build') {
        if ($Data.envelope.input_ref -cne $tested) { throw 'bind build handoff to tested_sha' }
    } else {
        Assert-CandidateManifest $Data $plan $hash $BuildDir $Artifact
    }
    $kinds = @()
    foreach ($id in $required.psbase.Keys) {
        $card = $deps[$id]
        $row = $required[$id]
        if ($card.kind -isnot [string]) { throw "$id supply card kind" }
        $kinds += $card.kind
        if ($card.kind -ceq 'red') {
            Assert-D1Schema freeze $row.freeze
            if (!(Test-SmText $row.revision) -or !(Test-SmText $card.revision) -or $row.revision -cne $card.revision -or
                $card.test_sha -isnot [string] -or $row.freeze.test_sha -cne $card.test_sha) {
                throw "$id refresh selected QA revision and test_sha"
            }
            $sha = $row.freeze.test_sha
            $files = $row.freeze.files
        } elseif ($card.kind -ceq 'development') {
            $sha = $row.commit_sha
            $files = $row.files
            if ($sha -isnot [string] -or $card.commit_sha -isnot [string] -or $sha -cne $card.commit_sha) {
                throw "$id restore selected commit_sha"
            }
        } else { throw "$id select a development or red card" }
        # Inputs must reach the reviewed source, which in turn reaches the integration commit.
        Assert-CandidateAncestor $id $sha $plan.head_sha
        Assert-CandidateFiles $id $files $sha $tested
    }
    if ('development' -cnotin $kinds -or 'red' -cnotin $kinds) { throw 'include implementation and selected QA tests' }
}

function Assert-CandidateManifest($Data, $Plan, $Hash, $BuildDir, $Artifact) {
    if (!$BuildDir -or !$Artifact) { throw 'provide -BuildDir and -Artifact for retest' }
    $file = Join-Path $BuildDir 'candidate.json'
    $candidate = Get-Content -LiteralPath $file -Raw -Encoding utf8 | ConvertFrom-Json -AsHashtable
    Assert-D1Schema candidate $candidate
    foreach ($key in 'sprint','head_sha','base_sha','tested_sha') {
        if ($candidate[$key] -cne $Plan[$key]) { throw "rebuild for current $key" }
    }
    if (($Data.current_pr -isnot [int] -and $Data.current_pr -isnot [long]) -or
        $candidate.pr -ne $Data.current_pr) { throw 'PR mismatch, reread current PR' }
    $id = $candidate.build_id
    if ($id -cnotmatch "\A$($Plan.sprint)-B[1-9][0-9]*-$($Plan.tested_sha.Substring(0,7))\z" -or
        $id -cne $Data.envelope.input_ref -or $id -cne (Get-Item -LiteralPath $BuildDir).Name) {
        throw 'reconcile build_id, build folder and retest handoff'
    }
    if ($candidate.artifact_hash -cne (Get-CandidateHash $Artifact)) { throw 'restore artifact matching artifact_hash' }
    $lines = Get-Content -LiteralPath (Join-Path $BuildDir 'manifest.md') -Encoding utf8
    $expected = @{
        candidate_sha256 = Get-CandidateHash $file
        plan_sha256 = $Hash
        tested_tree = Invoke-CandidateGit rev-parse 'HEAD^{tree}'
    }
    foreach ($key in $expected.Keys) {
        $values = @($lines -cmatch "^${key}:")
        if ($values.Count -ne 1 -or $values[0] -cne "${key}: $($expected[$key])") {
            throw "reconcile $key in manifest.md with this build"
        }
    }
}
