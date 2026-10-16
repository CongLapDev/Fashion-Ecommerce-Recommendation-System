import { afterEach, describe, expect, it, vi } from 'vitest'
import { recordEvent } from '../api/events'

describe('best-effort behavior events', () => {
  afterEach(() => vi.unstubAllGlobals())

  it.each([429, 500, 503])('swallows HTTP %s without retry', async (status) => {
    const fetch = vi.fn().mockResolvedValue({
      ok: false, status, json: async () => ({ success: false, error: { code: 'FAILED' } }),
    })
    vi.stubGlobal('fetch', fetch)
    expect(recordEvent('VIEW_PRODUCT', '00000000-0000-0000-0000-000000000001')).toBeUndefined()
    await new Promise(resolve => setTimeout(resolve, 0))
    expect(fetch).toHaveBeenCalledTimes(1)
  })

  it('swallows network failures without retry', async () => {
    const fetch = vi.fn().mockRejectedValue(new Error('offline'))
    vi.stubGlobal('fetch', fetch)
    recordEvent('VIEW_PRODUCT', '00000000-0000-0000-0000-000000000001')
    await new Promise(resolve => setTimeout(resolve, 0))
    expect(fetch).toHaveBeenCalledTimes(1)
  })
})
