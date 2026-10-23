import { afterEach, expect, it, vi } from 'vitest'
import { apiBlob, tokens } from '../api/client'
import { getDashboardReport } from '../api/dashboard'
import { dashboardReport } from './dashboard-fixtures'
afterEach(() => { vi.unstubAllGlobals(); tokens.clear('LOGOUT') })
it('shares overview asOf and exact window across four aggregate requests', async () => {
  const fetch = vi.fn().mockImplementation(async (url: string) => new Response(JSON.stringify({ success: true, data: url.includes('/overview?') ? dashboardReport.overview : [] }), { status: 200 }))
  vi.stubGlobal('fetch', fetch)
  await getDashboardReport({ range: '30days' })
  expect(fetch).toHaveBeenCalledTimes(5)
  for (const [url] of fetch.mock.calls.slice(1)) {
    const q = new URL(String(url), 'http://localhost').searchParams
    expect(q.get('asOf')).toBe(dashboardReport.overview.window.asOf)
    expect(q.get('from')).toBe('2026-09-22'); expect(q.get('range')).toBe('custom')
  }
})
it('downloads binary CSV unchanged and preserves structured API errors', async () => {
  const bytes = new Uint8Array([239,187,191,49,44,50])
  vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(new Response(bytes, { status: 200 })).mockResolvedValueOnce(new Response(JSON.stringify({ error: { code: 'DASHBOARD_INVALID_RANGE' } }), { status: 400 })))
  expect(new Uint8Array(await (await apiBlob('/v1/admin/dashboard/export')).arrayBuffer())).toEqual(bytes)
  await expect(apiBlob('/v1/admin/dashboard/export')).rejects.toMatchObject({ status: 400, code: 'DASHBOARD_INVALID_RANGE' })
})
