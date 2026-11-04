import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mergeRecentlyViewed, readRecentlyViewed, recordRecentlyViewed, transferGuestHistory } from '../utils/recentlyViewed'
const id = (n: number) => `00000000-0000-0000-0000-${String(n).padStart(12, '0')}`
const now = Date.parse('2026-11-04T12:00:00Z')
beforeEach(() => localStorage.clear())
afterEach(() => vi.unstubAllGlobals())

describe('recent history local cache', () => {
  it('backfills a deferred view without dropping a newer view already in the account cache', () => {
    recordRecentlyViewed(id(2), 'a', now)
    recordRecentlyViewed(id(1), 'a', now - 1000, now)
    expect(readRecentlyViewed('a', now).map(item => item.productId)).toEqual([id(2), id(1)])
  })
  it('orders A to B to A with one entry per product', () => {
    recordRecentlyViewed(id(1), null, now)
    recordRecentlyViewed(id(2), null, now + 100)
    recordRecentlyViewed(id(1), null, now + 200)
    expect(readRecentlyViewed(null, now + 200).map(item => item.productId)).toEqual([id(1), id(2)])
  })
  it('keeps at most twenty and rejects expired, invalid or future local timestamps', () => {
    for (let i = 0; i < 25; i++) recordRecentlyViewed(id(i), null, now + i)
    expect(readRecentlyViewed(null, now + 25)).toHaveLength(20)
    localStorage.setItem('hcl_recently_viewed:guest', JSON.stringify([
      { productId: id(1), viewedAt: new Date(now - 31 * 86400000).toISOString() },
      { productId: id(2), viewedAt: new Date(now + 100).toISOString() },
      { productId: id(3), viewedAt: 'broken' }, { productId: 'not-a-uuid', viewedAt: new Date(now).toISOString() },
      { productId: id(4), viewedAt: new Date(now - 100).toISOString() },
    ]))
    expect(readRecentlyViewed(null, now).map(item => item.productId)).toEqual([id(4)])
  })
  it('merges the newer local repeat with server data and permits older retained server history', () => {
    const local = [{ productId: id(1), viewedAt: new Date(now).toISOString() }]
    const server = [{ productId: id(2), viewedAt: new Date(now - 100).toISOString() },
      { productId: id(1), viewedAt: new Date(now - 200).toISOString() },
      { productId: id(3), viewedAt: new Date(now - 60 * 86400000).toISOString() }]
    expect(mergeRecentlyViewed(local, server, now).map(item => item.productId)).toEqual([id(1), id(2), id(3)])
  })
  it('transfers only guest history into the accepted account and never copies account history back to guest', () => {
    const time = Date.now() - 1000
    recordRecentlyViewed(id(1), 'a', time)
    recordRecentlyViewed(id(2), null, time + 100)
    transferGuestHistory('a')
    expect(readRecentlyViewed('a').map(item => item.productId)).toEqual([id(2), id(1)])
    expect(readRecentlyViewed(null)).toEqual([])
    expect(readRecentlyViewed('b')).toEqual([])
  })
  it('is best effort when storage cannot be read or written', () => {
    vi.stubGlobal('localStorage', { getItem() { throw new Error('Blocked') }, setItem() { throw new Error('Blocked') } })
    expect(() => recordRecentlyViewed(id(1), null, now)).not.toThrow()
    expect(() => transferGuestHistory('a')).not.toThrow()
    expect(readRecentlyViewed(null)).toEqual([])
  })
})
