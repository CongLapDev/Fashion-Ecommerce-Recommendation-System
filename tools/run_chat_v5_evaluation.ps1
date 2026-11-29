param(
    [ValidateSet('development','holdout')][string]$Split = 'development',
    [string]$Corpus,
    [string]$CaseIds,
    [ValidateRange(1,1000)][int]$MaxRequests = 400
)
$ErrorActionPreference = 'Stop'
$v5Root = Split-Path -Parent $PSScriptRoot
$v5Manifest = Join-Path $v5Root 'docs/testing/chat-v5-freeze.json'
if ($Split -eq 'holdout') {
    if (!$Corpus -or $CaseIds) { throw 'Hold-out requires an external corpus and all 24 dialogues without filtering.' }
    & python (Join-Path $PSScriptRoot 'freeze_chatbot_v5.py') --verify --manifest $v5Manifest
    if ($LASTEXITCODE -ne 0) { throw 'Frozen source verification failed. Do not run or tune against the hold-out.' }
}
if ($Corpus) { $Corpus = (Resolve-Path -LiteralPath $Corpus).Path }
$v5Build = Join-Path $v5Root ('backend/target/chat-v5-evaluations/' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
New-Item -ItemType Directory -Path $v5Build | Out-Null
Copy-Item -LiteralPath (Join-Path $v5Root 'backend/pom.xml') -Destination $v5Build
Copy-Item -LiteralPath (Join-Path $v5Root 'backend/src') -Destination $v5Build -Recurse
foreach ($v5Line in Get-Content -LiteralPath (Join-Path $v5Root '.env')) {
    if ($v5Line -match '^(DB_HOST|DB_PORT|DB_NAME|DB_USERNAME|DB_PASSWORD)=(.*)$') {
        [Environment]::SetEnvironmentVariable($Matches[1],$Matches[2].Trim().Trim('"').Trim("'"),'Process')
    }
}
if (!$env:GEMINI_API_KEY) {
    foreach ($v5Line in Get-Content -LiteralPath (Join-Path $v5Root '.local/chatbot-secrets.properties')) {
        if ($v5Line -match '^GEMINI_API_KEY=(.+)$') { $env:GEMINI_API_KEY = $Matches[1].Trim() }
    }
}
if (!$env:GEMINI_API_KEY) { throw 'Missing local GEMINI_API_KEY.' }
$env:CHAT_AI_FIRST_LIVE = 'true'
$env:CHAT_AI_SPLIT = $Split
$env:CHAT_AI_MAX_REQUESTS = "$MaxRequests"
$env:CHAT_AI_RESULTS = 'target/evaluation.json'
$env:GEMINI_MODEL = 'gemini-3.5-flash-lite'
$v5Fingerprint = & python (Join-Path $PSScriptRoot 'freeze_chatbot_v5.py') --fingerprint | ConvertFrom-Json
if ($LASTEXITCODE -ne 0) { throw 'Could not fingerprint evaluation source.' }
$env:CHAT_AI_SOURCE_SHA256 = $v5Fingerprint.sourceSha256
if ($Corpus) { $env:CHAT_AI_CORPUS = $Corpus } else { Remove-Item Env:CHAT_AI_CORPUS -ErrorAction SilentlyContinue }
if ($CaseIds) { $env:CHAT_AI_CASE_IDS = $CaseIds } else { Remove-Item Env:CHAT_AI_CASE_IDS -ErrorAction SilentlyContinue }
Write-Output "Evaluation build: $v5Build"
Write-Output 'Pacing: 6 seconds per generation; provider attempts: 1; catalog: READ ONLY.'
Push-Location $v5Build
try {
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
