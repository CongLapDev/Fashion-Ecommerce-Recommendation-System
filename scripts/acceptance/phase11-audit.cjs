// Audit changed AND untracked nonignored files without printing matched secret values.
const fs=require('node:fs'),path=require('node:path'),cp=require('node:child_process'),crypto=require('node:crypto'),assert=require('node:assert/strict');
const root=path.resolve(__dirname,'../..');process.chdir(root);
const git=(...args)=>cp.execFileSync('git',args,{encoding:'utf8',maxBuffer:20*1024*1024});
const changed=[...new Set([...git('diff','--name-only','HEAD','-z').split('\0'),...git('ls-files','--others','--exclude-standard','-z').split('\0')])].filter(Boolean);
const report={at:new Date().toISOString(),branch:git('branch','--show-current').trim(),filesScanned:0,findings:[],migrations:[]};
const migrationDir='backend/src/main/resources/db/migration';
const migrations=fs.readdirSync(migrationDir).filter(n=>/^V\d+__.*\.sql$/.test(n)).sort((a,b)=>Number(a.match(/^V(\d+)/)[1])-Number(b.match(/^V(\d+)/)[1]));
assert.deepEqual(migrations.map(n=>Number(n.match(/^V(\d+)/)[1])),Array.from({length:22},(_,i)=>i+1));
for(const file of migrations){const version=Number(file.match(/^V(\d+)/)[1]),name=migrationDir+'/'+file,body=fs.readFileSync(name,'utf8').replace(/\r\n/g,'\n');let unchanged=null;
  if(version<=18){const old=git('show','HEAD:'+name).replace(/\r\n/g,'\n');unchanged=body===old;assert.ok(unchanged,'Applied migration changed: '+file)}
  report.migrations.push({version,file,sha256Lf:crypto.createHash('sha256').update(body).digest('hex'),unchangedAgainstHead:unchanged});
}
// Values must look like actual credentials, not variable names or placeholder config keys.
const checks=[['private-key',/-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/],['provider-key',/\b(?:AKIA[A-Z0-9]{16}|gh[pousr]_[A-Za-z0-9]{30,}|sk_live_[A-Za-z0-9]{20,}|xox[baprs]-[A-Za-z0-9-]{20,})\b/],['literal-jwt',/\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{20,}\b/],['sandbox-card',/\b(?:4111[ -]?1111[ -]?1111[ -]?1111|970454\d{10})\b/],['credential-file',/^$/]];
for(const name of changed){if(!fs.existsSync(name)||fs.statSync(name).isDirectory())continue;const bytes=fs.readFileSync(name);if(bytes.includes(0))continue;report.filesScanned++;const text=bytes.toString('utf8');
  for(const [kind,re] of checks.filter(([k])=>k!=='credential-file'))if(re.test(text))report.findings.push({file:name,kind});
  if(/(?:^|\/)(?:\.env(?:\.(?!example$)[^/]+)?|runtime\.properties|payment-sandbox-cards\.json|.*\.(?:pem|p12|pfx|key))$/.test(name))report.findings.push({file:name,kind:'credential-file'});
}
// The detector contains regex patterns, never actual PAN/JWT fixtures.
const ignored=['.env','.local/payment-sandbox-cards.json','backups/phase11f/runtime.properties'];
report.ignoredLocalFiles=ignored.map(name=>({name,ignored:cp.spawnSync('git',['check-ignore','-q',name]).status===0}));assert.ok(report.ignoredLocalFiles.every(x=>x.ignored));
report.result=report.findings.length?'FAIL':'PASS';fs.mkdirSync('backups/phase11f',{recursive:true});fs.writeFileSync('backups/phase11f/audit.json',JSON.stringify(report,null,2));
console.log(JSON.stringify({result:report.result,filesScanned:report.filesScanned,findings:report.findings,migrations:report.migrations.length,unchangedV1to18:true,ignoredLocalFiles:report.ignoredLocalFiles},null,2));
if(report.result!=='PASS')process.exitCode=1;
