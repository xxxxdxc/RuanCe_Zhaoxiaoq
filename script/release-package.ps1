$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

$python = Get-Command python -ErrorAction SilentlyContinue
if (-not $python) {
    $python = Get-Command python3 -ErrorAction SilentlyContinue
}
if (-not $python) {
    throw "Python is required to build the archive"
}

& $python.Source "$root\script\release_zip.py" "$root"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
