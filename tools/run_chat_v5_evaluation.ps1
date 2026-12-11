param(
    [ValidateSet('development','holdout')][string]$Split = 'development',
    [string]$Corpus,
    [string]$CaseIds,
    [ValidateRange(1,1000)][int]$MaxRequests = 20,
    [ValidateSet('gemini','groq','openrouter')][string]$Provider = 'gemini',
    [ValidatePattern('^$|^[a-zA-Z0-9][a-zA-Z0-9._:/~-]{0,180}$')][string]$Model = '',
    [switch]$AllowLive,
    [ValidateRange(0,60000)][int]$PacingMs = 13000,
    [switch]$FirstTurnOnly
)
$ErrorActionPreference = 'Stop'
if (!$AllowLive) { throw 'Live generation is disabled. Explicit -AllowLive and a bounded -MaxRequests budget are required.' }
$v5SavedEnvironment = @{}
$v5EnvironmentPattern = '^((?:DB|REDIS|GEMINI|GROQ|OPENROUTER|CHAT)_[A-Z0-9_]+|FREE_ONLY)$'
foreach ($v5Entry in [Environment]::GetEnvironmentVariables('Process').GetEnumerator()) {
    if ($v5Entry.Key -match $v5EnvironmentPattern) { $v5SavedEnvironment[$v5Entry.Key] = $v5Entry.Value }
}
try {
$v5Root = Split-Path -Parent $PSScriptRoot
$v5Manifest = Join-Path $v5Root 'docs/testing/chat-v5-freeze.json'
foreach ($v5File in @((Join-Path $v5Root '.env'), (Join-Path $v5Root '.local/chatbot-secrets.properties'))) {
    if (!(Test-Path -LiteralPath $v5File)) { continue }
    foreach ($v5Line in Get-Content -LiteralPath $v5File) {
        if ($v5Line -match '^((?:DB|REDIS|GEMINI|GROQ|OPENROUTER|CHAT)_[A-Z0-9_]+|FREE_ONLY)=(.*)$') {
            $v5Name = $Matches[1]
            $v5Value = $Matches[2].Trim().Trim('"').Trim("'")
            if (![Environment]::GetEnvironmentVariable($v5Name, 'Process')) {
                [Environment]::SetEnvironmentVariable($v5Name, $v5Value, 'Process')
            }
        }
    }
}
$v5Prefix = $Provider.ToUpperInvariant()
if (!$Model) { $Model = [Environment]::GetEnvironmentVariable(($v5Prefix + '_MODEL'), 'Process') }
if (!$Model) {
    $Model = switch ($Provider) { 'gemini' { 'gemini-3.5-flash-lite' } 'groq' { 'openai/gpt-oss-120b' } 'openrouter' { 'nvidia/nemotron-3.5-super-vl:free' } }
}
if ($Model -notmatch '^[a-zA-Z0-9][a-zA-Z0-9._:/~-]{0,180}$') { throw 'Invalid selected model identifier.' }
if (![Environment]::GetEnvironmentVariable(($v5Prefix + '_API_KEY'), 'Process')) { throw "Missing local $v5Prefix API credential." }
if ([Environment]::GetEnvironmentVariable(($v5Prefix + '_FREE_PLAN_CONFIRMED'), 'Process') -ne 'true') {
    throw 'Selected provider free-plan eligibility is not confirmed. The runner never enables this automatically.'
}
$env:CHAT_PROVIDER = $Provider
[Environment]::SetEnvironmentVariable(($v5Prefix + '_MODEL'), $Model, 'Process')
Remove-Item Env:CHAT_AI_EXPECTED_GENERATION_CONFIG_SHA256 -ErrorAction SilentlyContinue
if ($Split -eq 'holdout') {
    if ($FirstTurnOnly) { throw 'Hold-out cannot use a first-turn smoke-test scope.' }
    if (!$Corpus -or $CaseIds) { throw 'Hold-out requires an external corpus and all 24 dialogues without filtering.' }
    & python (Join-Path $PSScriptRoot 'freeze_chatbot_v5.py') --verify --manifest $v5Manifest --provider $Provider --model $Model
    if ($LASTEXITCODE -ne 0) { throw 'Frozen source verification failed. Do not run or tune against the hold-out.' }
    $v5Frozen = Get-Content -LiteralPath $v5Manifest -Raw | ConvertFrom-Json
    $env:CHAT_AI_EXPECTED_GENERATION_CONFIG_SHA256 = $v5Frozen.generationConfigSha256
}
if ($Corpus) { $Corpus = (Resolve-Path -LiteralPath $Corpus).Path }
$v5Build = Join-Path $v5Root ('backend/target/chat-v5-evaluations/' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
New-Item -ItemType Directory -Path $v5Build | Out-Null
Copy-Item -LiteralPath (Join-Path $v5Root 'backend/pom.xml') -Destination $v5Build
Copy-Item -LiteralPath (Join-Path $v5Root 'backend/src') -Destination $v5Build -Recurse
$env:CHAT_AI_SPLIT = $Split
$env:CHAT_AI_MAX_REQUESTS = "$MaxRequests"
$env:CHAT_AI_PACING_MS = "$PacingMs"
$env:CHAT_AI_FIRST_TURN_ONLY = "$($FirstTurnOnly.IsPresent)".ToLowerInvariant()
$env:CHAT_AI_RESULTS = 'target/evaluation.json'
$v5Fingerprint = & python (Join-Path $PSScriptRoot 'freeze_chatbot_v5.py') --fingerprint | ConvertFrom-Json
if ($LASTEXITCODE -ne 0) { throw 'Could not fingerprint evaluation source.' }
$env:CHAT_AI_SOURCE_SHA256 = $v5Fingerprint.sourceSha256
if ($Corpus) { $env:CHAT_AI_CORPUS = $Corpus } else { Remove-Item Env:CHAT_AI_CORPUS -ErrorAction SilentlyContinue }
if ($CaseIds) { $env:CHAT_AI_CASE_IDS = $CaseIds } else { Remove-Item Env:CHAT_AI_CASE_IDS -ErrorAction SilentlyContinue }
Write-Output "Evaluation build: $v5Build"
Write-Output "Provider: $Provider; model: $Model; max generation attempts: $MaxRequests; pacing: $PacingMs ms; catalog: READ ONLY."
Push-Location $v5Build
try {
    $env:CHAT_AI_FIRST_LIVE = 'true'
    # Maven writes warnings to stderr even on success; its exit code remains the authority.
    $ErrorActionPreference = 'Continue'
    & mvn -B '-Dtest=AiV5LiveEvaluationTest' test *> evaluation.log
    $v5Exit = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    Write-Output "Receipt: $v5Build/target/evaluation.json"
    if ($v5Exit -ne 0) { throw "Evaluation failed (exit $v5Exit); preserve the receipt and inspect failure categories." }
} finally {
    Pop-Location
}
} finally {
    $v5CurrentNames = @([Environment]::GetEnvironmentVariables('Process').Keys | Where-Object { $_ -match $v5EnvironmentPattern })
    foreach ($v5Name in @(($v5CurrentNames + @($v5SavedEnvironment.Keys)) | Select-Object -Unique)) {
        [Environment]::SetEnvironmentVariable($v5Name, $v5SavedEnvironment[$v5Name], 'Process')
    }
}
