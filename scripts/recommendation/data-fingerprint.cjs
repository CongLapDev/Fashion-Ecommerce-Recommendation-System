// Read-only fingerprints. Dumps remain the recovery source; no SQL writes here.
const fs=require('node:fs');
const path=require('node:path');
const {execFileSync}=require('node:child_process');
function fingerprint(db) {
  if(!['fashion_ecommerce_db','fashion_ecommerce_demo_db'].includes(db)) throw Error('Unexpected database');
  const query=q=>execFileSync('docker',['exec','fashion_ecommerce_postgres','psql','-U','fashion_user','-d',db,'-At','-v','ON_ERROR_STOP=1','-c',q],{encoding:'utf8'}).trim();
  return Object.fromEntries(query("SELECT tablename FROM pg_tables WHERE schemaname='public' ORDER BY tablename").split(/\r?\n/).map(table=>{
    if(!/^[a-z_]+$/.test(table)) throw Error('Unsafe table');
    return [table,JSON.parse(query(`SELECT json_build_object('count',count(*),'hash',md5(coalesce(string_agg(row_to_json(t)::text,E'\\n' ORDER BY row_to_json(t)::text),''))) FROM public.${table} t`))];
  }));
}
if(require.main===module) {
  const out=path.resolve('backups/phase10f',process.argv[2]||'step4b-before-fingerprints.json');
  const result={dev:fingerprint('fashion_ecommerce_db'),demo:fingerprint('fashion_ecommerce_demo_db')};
  fs.writeFileSync(out,JSON.stringify(result,null,2));console.log(`Fingerprint: ${Object.keys(result.dev).length} dev tables -> ${out}`);
}
module.exports={fingerprint};
