import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { addGuestCartItem, readGuestCart, toCartMergePayload, updateGuestCartItem } from '../utils/guestCart'

const item = { variantId: 'variant', productName: 'Áo', thumbnailUrl: null, price: 100000,
  productId: 'product', productSlug: 'ao', color: 'Trắng', size: 'M', sku: 'WHITE-M' }
beforeEach(() => localStorage.clear())
afterEach(() => { vi.restoreAllMocks(); vi.unstubAllGlobals() })

describe('guest cart v3 compatibility and accepted quantity', () => {
  it('reads v2 without data loss and preserves the merge contract', () => {
    const legacy = { variantId: 'legacy', quantity: 3, addedAt: '2026-10-01T00:00:00Z', productName: 'Old', thumbnailUrl: null, price: 50 }
    localStorage.setItem('hcl_guest_cart', JSON.stringify({ version: 2, items: [legacy] }))
    expect(readGuestCart().items[0]).toMatchObject({ ...legacy, productId: null, color: null, size: null })
    addGuestCartItem(item, 2)
    expect(readGuestCart().items).toHaveLength(2)
    expect(JSON.parse(localStorage.getItem('hcl_guest_cart')!).version).toBe(3)
    expect(toCartMergePayload(readGuestCart())).toEqual({ version: 1, items: [
      { variantId: 'legacy', quantity: 3, addedAt: legacy.addedAt },
      { variantId: 'variant', quantity: 2, addedAt: expect.any(String) },
    ] })
  })

  it('accepts one at 9, then reports zero rather than another successful addition at 10', () => {
    addGuestCartItem(item, 9)
    expect(addGuestCartItem(item, 2)).toMatchObject({ quantityAdded: 1, reachedLimit: true })
    const listener = vi.fn()
    window.addEventListener('hcl:cart-changed', listener)
    try {
      expect(addGuestCartItem(item, 1)).toMatchObject({ quantityAdded: 0, reachedLimit: true })
      expect(listener).not.toHaveBeenCalled()
    } finally { window.removeEventListener('hcl:cart-changed', listener) }
    expect(readGuestCart().items[0]).toMatchObject({ quantity: 10, color: 'Trắng', size: 'M' })
  })

  it('keeps variants of the same product in separate lines', () => {
    addGuestCartItem(item, 2)
    addGuestCartItem({ ...item, variantId: 'black', color: 'Đen' }, 3)
    expect(readGuestCart().items.map(line => line.quantity)).toEqual([2, 3])
  })

  it('does not report success or publish an event when storage writes fail', () => {
    vi.stubGlobal('localStorage', { getItem: () => null, setItem: () => { throw new DOMException('Quota exceeded') } })
    const listener = vi.fn()
    window.addEventListener('hcl:cart-changed', listener)
    try {
      expect(() => addGuestCartItem(item)).toThrow()
      expect(listener).not.toHaveBeenCalled()
    } finally { window.removeEventListener('hcl:cart-changed', listener) }
  })

  it('does not overwrite a damaged existing cart during an addition', () => {
    localStorage.setItem('hcl_guest_cart', '{broken')
    expect(() => addGuestCartItem(item)).toThrow()
    expect(localStorage.getItem('hcl_guest_cart')).toBe('{broken')
  })

  it('keeps the current snapshot when another tab already removed the edited line', () => {
    addGuestCartItem(item, 2)
    expect(updateGuestCartItem('removed-in-another-tab', 3)?.items).toMatchObject([{ variantId: item.variantId, quantity: 2 }])
    expect(readGuestCart().items).toHaveLength(1)
  })
})
