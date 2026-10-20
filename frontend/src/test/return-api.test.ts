import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, tokens } from '../api/client'
import * as returns from '../api/return'
import { returnDetail, returnSummary, eligibleReturn } from './return-fixtures'

function respond(data: unknown, status = 200, code?: string) {
  return new Response(JSON.stringify(status === 200 ? { success: true, data } : { success: false, error: { code } }),
    { status, headers: { 'Content-Type': 'application/json' } })
}
afterEach(() => { vi.unstubAllGlobals(); tokens.clear('LOGOUT') })

describe('return API contract', () => {
  it('only treats RETURN_NOT_FOUND as an absent request', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(respond(null, 404, 'RETURN_NOT_FOUND'))
      .mockResolvedValueOnce(respond(null, 404, 'ORDER_NOT_FOUND')).mockRejectedValueOnce(new TypeError('offline')))
    expect(await returns.getReturnRequest('order-1')).toBeNull()
    await expect(returns.getReturnRequest('order-1')).rejects.toMatchObject({ status: 404, code: 'ORDER_NOT_FOUND' })
    await expect(returns.getReturnRequest('order-1')).rejects.toThrow('offline')
  })
  it('uses all eight endpoints, query encoding and expectedVersion payloads', async () => {
    const fetch = vi.fn().mockImplementation(async (url: string) => {
      if (url.includes('return-eligibility')) return respond(eligibleReturn)
      if (url.includes('pending-count')) return respond({ count: 1 })
      if (url.endsWith('/v1/admin/returns/return-1')) return respond(returnDetail)
      if (url.includes('/v1/admin/returns?')) return respond({ content: [returnSummary], totalElements: 1 })
      return respond(returnSummary)
    })
    vi.stubGlobal('fetch', fetch)
    await returns.getReturnEligibility('order-1')
    await returns.getReturnRequest('order-1')
    await returns.createReturnRequest('order-1', { reason: '  Không vừa  ' })
    await returns.getAdminReturns({ page: 2, size: 20, status: 'REQUESTED', search: 'FS & 01' })
    await returns.getAdminPendingReturnsCount()
    await returns.getAdminReturnDetail('return-1')
    await returns.approveReturn('return-1', { expectedVersion: 3, adminNote: '  đã nhận  ' })
    await returns.rejectReturn('return-1', { expectedVersion: 4, reason: '  không đạt  ' })
    expect(fetch).toHaveBeenCalledTimes(8)
    expect(String(fetch.mock.calls[3][0])).toContain('page=2&size=20&status=REQUESTED&search=FS+%26+01')
    expect(JSON.parse(fetch.mock.calls[2][1].body)).toEqual({ reason: 'Không vừa' })
    expect(JSON.parse(fetch.mock.calls[6][1].body)).toEqual({ expectedVersion: 3, adminNote: 'đã nhận' })
    expect(JSON.parse(fetch.mock.calls[7][1].body)).toEqual({ expectedVersion: 4, reason: 'không đạt' })
  })
  it('propagates 409 so the UI can reload instead of showing false success', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(respond(null, 409, 'RETURN_VERSION_CONFLICT')))
    await expect(returns.approveReturn('r', { expectedVersion: 0 })).rejects.toBeInstanceOf(ApiError)
  })
})
