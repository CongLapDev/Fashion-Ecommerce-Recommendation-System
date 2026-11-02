// Run only against the isolated synthetic stack: node infrastructure/production/verify-local.mjs
import assert from 'node:assert/strict'
import { createHash, randomUUID } from 'node:crypto'
import { execFileSync } from 'node:child_process'

const base = 'http://127.0.0.1:48090/api'
const project = 'hcl-fashion-deploy-validation'
const redis = `${project}-redis-1`
const docker = (args) => execFileSync('docker', args, { encoding: 'utf8' }).trim()
assert.equal(docker(['inspect', redis, '--format', '{{index .Config.Labels "com.docker.compose.project"}}']), project)

const health = await fetch(`${base}/actuator/health`)
assert.equal(health.status, 200)
assert.deepEqual(await health.json(), { status: 'UP' })
const catalog = await fetch(`${base}/v1/products`)
assert.equal(catalog.status, 200)
assert.equal((await catalog.json()).success, true)
assert.equal((await fetch(`${base}/v1/admin/products`)).status, 401)

const preflight = (origin) => fetch(`${base}/v1/products`, {
  method: 'OPTIONS',
  headers: { Origin: origin, 'Access-Control-Request-Method': 'GET', 'Access-Control-Request-Headers': 'authorization,content-type,x-session-id' },
})
const allowed = await preflight('https://hcll.me')
assert.equal(allowed.status, 200)
assert.equal(allowed.headers.get('access-control-allow-origin'), 'https://hcll.me')
assert.equal((await preflight('https://unrelated.example')).status, 403)

// Product deliberately missing: limiter runs, but no event or customer data is written.
const forged = ['198.51.100.23', '203.0.113.77']
for (const ip of forged) {
  const event = await fetch(`${base}/v1/events`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'X-Session-Id': randomUUID(), 'X-Forwarded-For': ip },
    body: JSON.stringify({ eventType: 'VIEW_PRODUCT', productId: randomUUID(), metadata: { source: 'catalog' } }),
  })
  assert.equal(event.status, 404)
  assert.equal((await event.json()).error.code, 'EVENT_PRODUCT_NOT_FOUND')
}
const keys = docker(['exec', '-e', 'REDISCLI_AUTH=validation-redis-only', redis, 'redis-cli', '--scan', '--pattern', 'ratelimit:event:ip:*'])
  .split(/\r?\n/).filter(Boolean)
assert.equal(keys.length, 1, 'Changing forged XFF must not create different IP buckets')
for (const ip of [...forged, '172.30.80.2']) {
  const fingerprint = createHash('sha256').update(ip).digest('hex')
  assert.ok(!keys[0].endsWith(fingerprint), 'Must resolve edge client IP, not forged IP or proxy peer')
}
console.log('[OK] Health redaction, catalog, protected Admin, CORS allow/deny, trusted proxy and forged XFF checks passed.')
