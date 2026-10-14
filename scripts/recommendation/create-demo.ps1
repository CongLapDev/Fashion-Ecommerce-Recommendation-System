param()
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Set-Location $repo
$container = 'fashion_ecommerce_postgres'
$demoDb = 'fashion_ecommerce_demo_db'
$backupDir = Join-Path $repo 'backups/phase10f'
New-Item -ItemType Directory -Path $backupDir -Force | Out-Null
function DockerChecked([string[]]$Arguments) {
  & docker @Arguments
  if ($LASTEXITCODE -ne 0) { throw 'Docker operation failed' }
}
$exists = docker exec $container psql -U fashion_user -d postgres -Atc "SELECT count(*) FROM pg_database WHERE datname='$demoDb'"
if ($LASTEXITCODE -ne 0 -or $exists -ne '0') { throw 'Demo DB already exists or preflight failed; refusing overwrite. Use marker-scoped seed --reset.' }
DockerChecked @('exec',$container,'pg_dump','-U','fashion_user','-d','fashion_ecommerce_db','-Fc','-f','/tmp/phase10f-demo-source.dump')
DockerChecked @('cp',"${container}:/tmp/phase10f-demo-source.dump",(Join-Path $backupDir 'demo-source.dump'))
Get-FileHash -Algorithm SHA256 -LiteralPath (Join-Path $backupDir 'demo-source.dump')
DockerChecked @('exec',$container,'createdb','-U','fashion_user',$demoDb)
DockerChecked @('exec',$container,'pg_restore','-U','fashion_user','-d',$demoDb,'--no-owner','--no-acl','--exit-on-error','/tmp/phase10f-demo-source.dump')
# Destructive ONLY in the fresh, exact demo clone. The dump above retains recovery.
$sanitize = @'
BEGIN;
DO $$ BEGIN
  IF current_database() <> 'fashion_ecommerce_demo_db' THEN RAISE EXCEPTION 'Not demo DB'; END IF;
END $$;
TRUNCATE TABLE users RESTART IDENTITY CASCADE;
COMMIT;
'@
$sanitize | docker exec -i $container psql -U fashion_user -d $demoDb -v ON_ERROR_STOP=1
if ($LASTEXITCODE -ne 0) { throw 'Demo sanitize failed' }
DockerChecked @('exec',$container,'pg_dump','-U','fashion_user','-d',$demoDb,'-Fc','-f','/tmp/phase10f-demo-before-seed.dump')
DockerChecked @('cp',"${container}:/tmp/phase10f-demo-before-seed.dump",(Join-Path $backupDir 'demo-before-seed.dump'))
Get-FileHash -Algorithm SHA256 -LiteralPath (Join-Path $backupDir 'demo-before-seed.dump')
Write-Output 'Demo clone ready; users/events/orders removed only in demo; catalog/rating/sold untouched.'
