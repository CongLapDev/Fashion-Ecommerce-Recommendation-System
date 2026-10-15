param([ValidateSet('Serve','Seed','Reset','Replay','Probe')][string]$Mode='Serve', [int]$Port=48082, [string]$SeedRunId='phase10f-v1', [switch]$Cohort)
$ErrorActionPreference='Stop'
Set-Location (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
if (Test-Path .env.demo.local) {
  Get-Content .env.demo.local | ForEach-Object {
    if ($_ -match '^(DEMO_SEED_PASSWORD|DEMO_JWT_SECRET)=(.+)$') {
      [Environment]::SetEnvironmentVariable($matches[1],$matches[2],'Process')
    }
  }
}
if ($SeedRunId -notmatch '^[a-z0-9-]{1,24}$') { throw 'Invalid seedRunId' }
$jar=Get-ChildItem backend/target -Filter '*-SNAPSHOT.jar' | Select-Object -First 1
if (-not $jar) { throw 'Build backend with mvnw clean verify first' }
$profiles=if ($Mode -eq 'Serve') {'dev,demo'} else {'dev,demo,demo-seed'}
if ($Cohort) { $profiles+=',demo-replay' }
$javaArgs=@('-jar',$jar.FullName,"--spring.profiles.active=$profiles","--server.port=$Port",'--debug=false',
  '--logging.level.root=INFO','--logging.level.org.springframework=INFO','--logging.level.org.hibernate=INFO',
  "--seed-run-id=$SeedRunId")
if ($Mode -ne 'Serve') { $javaArgs+='--app.demo-seed.enabled=true' }
if ($Mode -eq 'Reset') { $javaArgs+='--reset' }
if ($Mode -eq 'Replay') { $javaArgs+='--replay' }
if ($Cohort) { $javaArgs+='--cohort' }
if ($Mode -eq 'Probe') { $javaArgs+='--ranking-probe' }
& java @javaArgs
exit $LASTEXITCODE
