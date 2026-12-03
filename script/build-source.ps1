$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$console = Join-Path $root "deliverable\webconsole\src"

foreach ($tool in @("java", "mvn", "pnpm")) {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
        throw "missing build tool: $tool"
    }
}

# OS packages (deb/rpm/zip) are not part of the deliverable. Skipping them also
# avoids the Gradle distribution download; set SC_BUILD_OS_PACKAGES=1 to enable.
$pkgArgs = @("-Dpkg.package.phase=none")
if ($env:SC_BUILD_OS_PACKAGES -eq "1") { $pkgArgs = @() }

# A source archive has no .git; the git-commit-id plugin fails without one.
$gitArgs = @()
if (-not (Test-Path (Join-Path $root ".git"))) { $gitArgs = @("-Dmaven.gitcommitid.skip=true") }

$mvnArgs = @("-Dmaven.test.skip=true") + $pkgArgs + $gitArgs

if (-not (Test-Path (Join-Path $console "node_modules"))) {
    Write-Host "=== webconsole: install dependencies"
    $registryArgs = @()
    if ($env:SC_NPM_REGISTRY) { $registryArgs = @("--registry", $env:SC_NPM_REGISTRY) }
    # CI=true skips the `prepare` hook (lefthook install), which needs a .git
    # directory that the source archive does not contain.
    $env:CI = "true"
    Push-Location $console
    try {
        pnpm install --frozen-lockfile --prefer-offline @registryArgs
        if ($LASTEXITCODE -ne 0) {
            Write-Warning "The lockfile integrity does not match the configured registry."
            Write-Warning "Some mirrors repack tarballs; retrying with --update-checksums."
            Write-Warning "Set SC_NPM_REGISTRY to use another registry."
            pnpm install --no-frozen-lockfile --update-checksums --prefer-offline @registryArgs
            if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
        }
    }
    finally { Pop-Location; Remove-Item Env:\CI -ErrorAction SilentlyContinue }
}

Write-Host "=== core: clean install (parent POM and all artifacts)"
Push-Location (Join-Path $root "deliverable\core\src")
try {
    mvn @mvnArgs clean install
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally { Pop-Location }

Write-Host "=== connectivity: clean package"
Push-Location (Join-Path $root "deliverable\connectivity\src")
try {
    mvn @mvnArgs clean package
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally { Pop-Location }

Write-Host "=== edgeruntime: clean package"
Push-Location (Join-Path $root "deliverable\edgeruntime\src")
try {
    mvn @mvnArgs clean package
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally { Pop-Location }

Write-Host "=== webconsole: build"
Push-Location $console
try {
    pnpm -F webconsole build
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally { Pop-Location }

Write-Host ""
Write-Host "artifacts:"
Get-ChildItem -Path (Join-Path $root "deliverable") -Recurse -Filter "*-boot.jar" |
    Where-Object { $_.FullName -match "\\target\\" } |
    ForEach-Object { Write-Host "  $($_.FullName)" }
$dist = Join-Path $console "apps\console\dist"
if (Test-Path $dist) { Write-Host "  $dist" }
