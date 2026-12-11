$ErrorActionPreference = 'Stop'
$phaseRoot = Split-Path -Parent $PSScriptRoot
$phaseSaved = @{}
try {
    foreach ($phaseFile in @('.env', '.local/chatbot-secrets.properties')) {
        $phasePath = Join-Path $phaseRoot $phaseFile
        if (!(Test-Path -LiteralPath $phasePath)) { continue }
        foreach ($phaseLine in Get-Content -LiteralPath $phasePath) {
            if ($phaseLine -match '^(DB_[A-Z0-9_]+)=(.*)$') {
                $phaseName = $Matches[1]
                if (!$phaseSaved.ContainsKey($phaseName)) { $phaseSaved[$phaseName] = [Environment]::GetEnvironmentVariable($phaseName, 'Process') }
                if (![Environment]::GetEnvironmentVariable($phaseName, 'Process')) { [Environment]::SetEnvironmentVariable($phaseName, $Matches[2].Trim().Trim('"').Trim("'"), 'Process') }
            }
        }
    }
    $phaseSaved['CHAT_PHASE1_CATALOG_READ'] = $env:CHAT_PHASE1_CATALOG_READ
    $env:CHAT_PHASE1_CATALOG_READ = 'true'
    $phaseBuild = Join-Path $phaseRoot ('backend/target/chat-phase1-catalog/' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
    New-Item -ItemType Directory -Path $phaseBuild | Out-Null
    Copy-Item -LiteralPath (Join-Path $phaseRoot 'backend/pom.xml') -Destination $phaseBuild
    Copy-Item -LiteralPath (Join-Path $phaseRoot 'backend/src') -Destination $phaseBuild -Recurse
    Write-Output "READ ONLY catalog check; zero AI requests. Build: $phaseBuild"
    Push-Location $phaseBuild
    try {
        $ErrorActionPreference = 'Continue'
        & mvn -o -B '-Dtest=ChatPhase1CatalogReadOnlyTest' test *> catalog-check.log
        $phaseExit = $LASTEXITCODE
        $ErrorActionPreference = 'Stop'
        if ($phaseExit -ne 0) { throw "Catalog comparison failed; inspect $phaseBuild/catalog-check.log" }
        Write-Output "Receipt: $phaseBuild/target/phase1-catalog-comparison.json"
    } finally { Pop-Location }
} finally {
    foreach ($phaseName in $phaseSaved.Keys) { [Environment]::SetEnvironmentVariable($phaseName, $phaseSaved[$phaseName], 'Process') }
}
