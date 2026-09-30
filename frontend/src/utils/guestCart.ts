import type { CartMergePayload, GuestCart, GuestCartItem } from '../types/commerce'

const STORAGE_KEY = 'hcl_guest_cart'
const CART_CHANGED_EVENT = 'hcl:cart-changed'
export const MAX_QUANTITY_PER_VARIANT = 10

const emptyCart = (): GuestCart => ({ version: 2, items: [] })

function isItem(value: unknown): value is GuestCartItem {
  if (!value || typeof value !== 'object') return false
  const item = value as Partial<GuestCartItem>
  return typeof item.variantId === 'string'
    && Number.isInteger(item.quantity)
    && Number(item.quantity) > 0
    && Number(item.quantity) <= MAX_QUANTITY_PER_VARIANT
    && typeof item.addedAt === 'string'
    && !Number.isNaN(Date.parse(item.addedAt))
    && typeof item.productName === 'string'
    && (item.thumbnailUrl === null || typeof item.thumbnailUrl === 'string')
    && typeof item.price === 'number'
    && Number.isFinite(item.price)
    && item.price >= 0
}

export function readGuestCart(): GuestCart {
  try {
    const value = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null') as unknown
    if (!value || typeof value !== 'object') return emptyCart()
    const cart = value as Partial<GuestCart>
    if (cart.version !== 2 || !Array.isArray(cart.items) || !cart.items.every(isItem)) return emptyCart()
    return { version: 2, items: cart.items }
  } catch {
    return emptyCart()
  }
}

export function writeGuestCart(cart: GuestCart) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(cart))
  notifyCartChanged()
}

export function addGuestCartItem(item: Omit<GuestCartItem, 'quantity' | 'addedAt'>, quantity = 1) {
  const cart = readGuestCart()
  const existing = cart.items.find(candidate => candidate.variantId === item.variantId)
  if (existing) {
    existing.quantity = Math.min(MAX_QUANTITY_PER_VARIANT, existing.quantity + quantity)
    existing.productName = item.productName
    existing.thumbnailUrl = item.thumbnailUrl
    existing.price = item.price
  }
  else cart.items.push({ ...item, quantity: Math.min(MAX_QUANTITY_PER_VARIANT, quantity), addedAt: new Date().toISOString() })
  writeGuestCart(cart)
}

export function updateGuestCartItem(variantId: string, quantity: number) {
  const cart = readGuestCart()
  const item = cart.items.find(candidate => candidate.variantId === variantId)
  if (!item) return
  item.quantity = Math.max(1, Math.min(MAX_QUANTITY_PER_VARIANT, quantity))
  writeGuestCart(cart)
}

export function removeGuestCartItem(variantId: string) {
  const cart = readGuestCart()
  writeGuestCart({ version: 2, items: cart.items.filter(item => item.variantId !== variantId) })
}

export function toCartMergePayload(cart: GuestCart): CartMergePayload {
  return {
    version: 1,
    items: cart.items.map(({ variantId, quantity, addedAt }) => ({ variantId, quantity, addedAt })),
  }
}

export function clearGuestCart() {
  localStorage.removeItem(STORAGE_KEY)
  notifyCartChanged()
}

export function guestCartCount() {
  return readGuestCart().items.reduce((total, item) => total + item.quantity, 0)
}

export function notifyCartChanged() {
  window.dispatchEvent(new Event(CART_CHANGED_EVENT))
}

export function onCartChanged(listener: () => void) {
  window.addEventListener(CART_CHANGED_EVENT, listener)
  window.addEventListener('storage', listener)
  return () => {
    window.removeEventListener(CART_CHANGED_EVENT, listener)
    window.removeEventListener('storage', listener)
  }
}
