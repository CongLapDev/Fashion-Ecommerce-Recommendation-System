/* Local Docker Caddy + HTTP fixture. No credentials, production services or volumes. */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const http = require('node:http');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const root = path.resolve(__dirname, '..');
const output = path.join(root, 'backups/admin-final-phase-5');
const local = path.join(root, '.local');
fs.mkdirSync(output, { recursive: true }); fs.mkdirSync(local, { recursive: true });
const name = `hcl-admin-sse-smoke-${process.pid}`;
const config = path.join(local, 'admin-caddy-smoke.json');
const mount = `type=bind,source=${path.join(root, 'infrastructure/production/Caddyfile')},target=/etc/caddy/Caddyfile,readonly`;
function docker(args) {
  const result = spawnSync('docker', args, { encoding: 'utf8', windowsHide: true, timeout: 30000 });
  assert.equal(result.status, 0, result.stderr || result.error?.message);
  return result.stdout;
}
const environment = ['-e', 'API_DOMAIN=http://:80', '-e', 'ACME_EMAIL=smoke@example.test'];
const prefix = ['run', '--rm', ...environment, '--mount', mount, 'caddy:2-alpine'];
const report = { mode: 'Production Caddyfile validated as-is; runtime changes only upstream dial to a local HTTP fixture', checks: [] };
let upstream;
(async () => {
  try {
    docker([...prefix, 'caddy', 'validate', '--config', '/etc/caddy/Caddyfile', '--adapter', 'caddyfile']);
    const adapted = JSON.parse(docker([...prefix, 'caddy', 'adapt', '--config', '/etc/caddy/Caddyfile', '--adapter', 'caddyfile']));
    const json = JSON.stringify(adapted).replaceAll('backend:8080', 'host.docker.internal:45225');
    fs.writeFileSync(config, json);
    upstream = http.createServer((request, response) => {
      if (request.url === '/api/v1/admin/notifications/stream') {
        assert.equal(request.headers.authorization, 'Bearer local-fixture');
        assert.notEqual(request.headers['x-forwarded-for'].split(',')[0].trim(), '198.51.100.99');
        response.writeHead(200, { 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache, no-transform', 'X-Accel-Buffering': 'no' });
        response.write('event: ready\ndata: {}\n\n');
        const second = setTimeout(() => response.write('event: heartbeat\ndata: {}\n\n'), 350);
        const end = setTimeout(() => response.end(), 2000);
        response.on('close', () => { clearTimeout(second); clearTimeout(end); });
      } else if (request.url === '/api/v1/admin/products?size=5') {
        response.writeHead(200, { 'Content-Type': 'application/json' });
        response.end(JSON.stringify({ success: true, data: { content: [], padding: 'x'.repeat(2048) } }));
      } else { response.writeHead(404); response.end(); }
    });
    await new Promise((resolve, reject) => { upstream.once('error', reject); upstream.listen(45225, '0.0.0.0', resolve); });
    docker(['run', '--rm', '-d', '--name', name, '-p', '127.0.0.1:45224:80', '--mount', `type=bind,source=${config},target=/etc/caddy/smoke.json,readonly`, 'caddy:2-alpine', 'caddy', 'run', '--config', '/etc/caddy/smoke.json']);
    const base = 'http://127.0.0.1:45224';
    for (let i = 0; i < 50; i++) { try { await fetch(base); break; } catch { await new Promise(resolve => setTimeout(resolve, 100)); } }
    const start = performance.now();
    const response = await fetch(base + '/api/v1/admin/notifications/stream', { headers: { Authorization: 'Bearer local-fixture', 'Accept-Encoding': 'gzip, zstd', 'X-Forwarded-For': '198.51.100.99' } });
    assert.equal(response.status, 200); assert.match(response.headers.get('content-type'), /text\/event-stream/);
    assert.equal(response.headers.get('cache-control'), 'no-cache, no-transform');
    assert.equal(response.headers.get('x-accel-buffering'), 'no'); assert.equal(response.headers.get('content-encoding'), null);
    const reader = response.body.getReader(); let text = '', firstMs, secondMs;
    while (!text.includes('heartbeat')) {
      const { value, done } = await reader.read(); assert.equal(done, false);
      text += new TextDecoder().decode(value);
      if (text.includes('ready') && firstMs === undefined) firstMs = performance.now() - start;
      if (text.includes('heartbeat')) secondMs = performance.now() - start;
    }
    assert.ok(firstMs < 1200, `first event delayed ${firstMs}ms`);
    assert.ok(secondMs < 1600, `heartbeat delayed ${secondMs}ms`);
    await reader.cancel();
    const rest = await fetch(base + '/api/v1/admin/products?size=5', { headers: { 'Accept-Encoding': 'gzip' } });
    assert.equal(rest.status, 200); assert.equal(rest.headers.get('content-encoding'), 'gzip'); assert.equal((await rest.json()).success, true);
    report.checks.push('Caddy validate passes; SSE path and Authorization preserved; spoofed XFF replaced', 'SSE cache headers preserved and compression bypassed', 'Ready and heartbeat arrive before upstream ends at 2000ms', 'Ordinary REST still proxies and gzip compression remains enabled');
    report.firstEventMs = Math.round(firstMs); report.heartbeatMs = Math.round(secondMs);
    fs.writeFileSync(path.join(output, 'caddy-sse-report.json'), JSON.stringify(report, null, 2));
    console.log(JSON.stringify(report, null, 2));
  } finally {
    spawnSync('docker', ['rm', '-f', name], { stdio: 'ignore', windowsHide: true });
    if (upstream) { upstream.closeAllConnections(); await new Promise(resolve => upstream.close(resolve)); }
    fs.rmSync(config, { force: true });
  }
})().catch(error => { console.error(error.stack); process.exitCode = 1; });
