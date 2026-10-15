// No mutations: use the captured session and real compiled OnlineRanking for diagnosis only.
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const {execFileSync}=require('node:child_process');
const {root,pool,fixtures}=require('./demo-utils.cjs');
const out=path.join(root,'backups/phase10f'),report=JSON.parse(fs.readFileSync(path.join(out,'step6-intent.json'),'utf8'));
const last=report.results.at(-1),a=fixtures().find(p=>p.persona==='a'),candidates=pool(a.id);
assert(last.cacheUnchanged);assert(candidates.length===150);
const env=Object.fromEntries(fs.readFileSync(path.join(root,'.env'),'utf8').split(/\r?\n/).filter(l=>/^[A-Z_]+=/.test(l)).map(l=>[l.slice(0,l.indexOf('=')),l.slice(l.indexOf('=')+1)]));
const members=JSON.parse(execFileSync('docker',['exec','-e',`REDISCLI_AUTH=${env.REDIS_PASSWORD||''}`,'fashion_ecommerce_redis','redis-cli','-n','14','--json','ZREVRANGE',`sess:${last.sessionId}:recent`,'0','19'],{encoding:'utf8'}));
const events=members.map(m=>JSON.parse(m.slice(m.indexOf('|')+1)));
assert.equal(events.length,9);
// Evaluate at an explicit post-capture instant. This is not the exact timestamp of the earlier HTTP response.
const evaluationTime=new Date().toISOString();
const input=[evaluationTime,candidates.length,...candidates.map(p=>[p.productId,p.baseScore,p.categoryId,p.brandId,p.price,p.computedAt,p.ratingScore].join('\t')),
  events.length,...events.map(e=>[e.productId,e.categoryId,e.brandId,e.price,e.eventType,e.occurredAt].join('\t'))].join('\n')+'\n';
const raw=execFileSync('java',['--class-path',path.join(root,'backend/target/classes'),path.join(__dirname,'RankingDiagnostic.java')],{input,encoding:'utf8'});
const ranking=raw.trim().split(/\r?\n/).map(line=>{const [productId,rank,final,adjusted]=line.split('\t'),c=candidates.find(p=>p.productId===productId);return{productId,rank:Number(rank),baseScore:c.baseScore,finalScore:Number(final),adjustedScore:Number(adjusted),multiplier:Number(final)/Number(c.baseScore)};});
const result={evaluationTime,sessionId:last.sessionId,events,targets:report.fixture.chosen.map(p=>({...p,...ranking.find(r=>r.productId===p.productId)})),
  ranking,earlierHttpTop12:last.after.recommendations,
  caveat:'Read-only diagnosis at explicit later evaluationTime with real OnlineRanking; not fabricated HTTP scores for non-returned items. Cache unchanged.'};
fs.writeFileSync(path.join(out,'step6-intent-explanation.json'),JSON.stringify(result,null,2));
console.table(result.targets.map(({productId,beforeRank,rank,baseScore,finalScore,multiplier})=>({productId,beforeRank,rank,baseScore,finalScore,multiplier})));
