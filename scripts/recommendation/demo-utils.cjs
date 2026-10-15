const fs = require('node:fs');
const path = require('node:path');
const { execFileSync } = require('node:child_process');
const root = path.resolve(__dirname, '../..');
const readEnv = name => Object.fromEntries(fs.readFileSync(path.join(root, name), 'utf8').split(/\r?\n/)
  .filter(line => /^[A-Z_]+=/.test(line)).map(line => [line.slice(0,line.indexOf('=')),line.slice(line.indexOf('=')+1)]));
const api = process.env.DEMO_API_URL || 'http://localhost:48082/api';
const url = new URL(api);
if (!['localhost','127.0.0.1'].includes(url.hostname) || !['48082','48083'].includes(url.port)) throw new Error('Refusing non-demo API');
const run = process.env.DEMO_SEED_RUN_ID || 'phase10f-v1';
if (!/^[a-z0-9-]{1,24}$/.test(run)) throw new Error('Invalid seedRunId');
const sql = query => {
  const output=execFileSync('docker',['exec','fashion_ecommerce_postgres','psql','-U','fashion_user','-d','fashion_ecommerce_demo_db','-At','-v','ON_ERROR_STOP=1','-c',`BEGIN READ ONLY; ${query}; COMMIT;`],{encoding:'utf8'});
  return JSON.parse(output.split(/\r?\n/).find(line=>line.startsWith('[')||line.startsWith('{')) || 'null');
};
async function request(route, token, init = {}) {
  const headers={ 'Content-Type':'application/json',...(token?{Authorization:`Bearer ${token}`}:{}) };
  const response=await fetch(`${api}${route}`,{...init,headers:{...headers,...init.headers}});
  const body=await response.json();
  if (!response.ok) throw new Error(`Demo HTTP ${response.status}: ${body.error?.code||body.errorCode||'error'}`);
  return body.data;
}
const credentials=()=>readEnv('.env.demo.local');
const login=async email => (await request('/v1/auth/login',null,{method:'POST',body:JSON.stringify({email,password:credentials().DEMO_SEED_PASSWORD})})).accessToken;
async function loginWithBackoff(email) {
  for(let attempt=0;attempt<8;attempt++) {
    try { return await login(email); }
    catch(e) {if(!e.message.includes('HTTP 429')||attempt===7) throw e;await new Promise(resolve=>setTimeout(resolve,15000));}
  }
}
function pool(id) {
  const env=readEnv('.env');
  const get=key=>{
    const result=execFileSync('docker',['exec','-e',`REDISCLI_AUTH=${env.REDIS_PASSWORD||''}`,'fashion_ecommerce_redis','redis-cli','-n','14','GET',key],{encoding:'utf8'}).trim();
    return result?JSON.parse(result):null;
  };
  return (id&&get(`rec:${id}`)) || get('rec:trending') || [];
}
function fixtures() {
  return sql(`SELECT jsonb_agg(jsonb_build_object('id',u.id,'email',u.email,'persona',split_part(u.username,'-',2),
    'preferences',(SELECT e.metadata FROM user_events e WHERE e.user_id=u.id AND e.metadata->>'seedRunId'='${run}' ORDER BY e.created_at LIMIT 1)))
    FROM users u WHERE u.email LIKE 'demo-%-${run}@example.test' AND u.full_name LIKE '[synthetic:${run}]%'`);
}
function catalog() {
  return sql(`SELECT jsonb_agg(jsonb_build_object('productId',p.id,'slug',p.slug,'categoryId',p.category_id,'category',c.name,'brandId',p.brand_id,'brand',b.name,'price',p.base_price)) FROM products p JOIN categories c ON c.id=p.category_id JOIN brands b ON b.id=p.brand_id`);
}
module.exports={root,api,run,sql,request,login,loginWithBackoff,pool,fixtures,catalog,credentials};
