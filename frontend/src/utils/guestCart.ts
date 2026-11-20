import type { CartMergePayload, GuestCart, GuestCartItem } from '../types/commerce'

const STORAGE_KEY = 'hcl_guest_cart'
const CART_CHANGED_EVENT = 'hcl:cart-changed'
const CART_REVISION_KEY = 'hcl_cart_revision'
export const MAX_QUANTITY_PER_VARIANT = 10

const emptyCart = (): GuestCart => ({ version: 3, items: [] })

function storageFailure() {
  return Object.assign(new Error('Guest cart storage failed'), { errorCode: 'CART_STORAGE_FAILED' })
}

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

export function readGuestCart(strict = false): GuestCart {
  try {
    const value = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null') as unknown
    if (value === null) return emptyCart()
    if (!value || typeof value !== 'object') {
      if (strict) throw storageFailure()
      return emptyCart()
    }
    const cart = value as Partial<GuestCart>
    if ((cart.version !== 2 && cart.version !== 3) || !Array.isArray(cart.items) || !cart.items.every(isItem)) {
      if (strict) throw storageFailure()
      return emptyCart()
    }
    return { version: 3, items: cart.items.map(item => ({ ...item,
      productId: typeof item.productId === 'string' ? item.productId : null,
      productSlug: typeof item.productSlug === 'string' ? item.productSlug : null,
      color: typeof item.color === 'string' ? item.color : null,
      size: typeof item.size === 'string' ? item.size : null,
      sku: typeof item.sku === 'string' ? item.sku : null,
    })) }
  } catch {
    if (strict) throw storageFailure()
    return emptyCart()
  }
}

export function writeGuestCart(cart: GuestCart) {
  try { localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...cart, version: 3 })) }
  catch { throw storageFailure() }
  notifyCartChanged()
}

export function addGuestCartItem(item: Omit<GuestCartItem, 'quantity' | 'addedAt'>, quantity = 1) {
  if (!Number.isInteger(quantity) || quantity < 1 || quantity > MAX_QUANTITY_PER_VARIANT) {
    throw Object.assign(new Error('Invalid quantity'), { errorCode: 'VALIDATION_ERROR' })
  }
  const cart = readGuestCart(true)
  const existing = cart.items.find(candidate => candidate.variantId === item.variantId)
  const quantityAdded = Math.min(quantity, MAX_QUANTITY_PER_VARIANT - (existing?.quantity ?? 0))
  if (quantityAdded === 0) return { cart, quantityAdded: 0, reachedLimit: true }
  if (existing) {
    Object.assign(existing, item, { quantity: existing.quantity + quantityAdded })
  }
  else cart.items.push({ ...item, quantity: quantityAdded, addedAt: new Date().toISOString() })
  writeGuestCart(cart)
  return { cart, quantityAdded, reachedLimit: quantityAdded < quantity }
}

export function updateGuestCartItem(variantId: string, quantity: number) {
  if (!Number.isInteger(quantity) || quantity < 1 || quantity > MAX_QUANTITY_PER_VARIANT) {
    throw Object.assign(new Error('Invalid quantity'), { errorCode: 'VALIDATION_ERROR' })
  }
  const cart = readGuestCart(true)
  const item = cart.items.find(candidate => candidate.variantId === variantId)
  if (!item) return cart
  item.quantity = Math.max(1, Math.min(MAX_QUANTITY_PER_VARIANT, quantity))
  writeGuestCart(cart)
  return cart
}

export function removeGuestCartItem(variantId: string) {
  const cart = readGuestCart(true)
  const next: GuestCart = { version: 3, items: cart.items.filter(item => item.variantId !== variantId) }
  writeGuestCart(next)
  return next
}

export function toCartMergePayload(cart: GuestCart): CartMergePayload {
  return {
    version: 1,
    items: cart.items.map(({ variantId, quantity, addedAt }) => ({ variantId, quantity, addedAt })),
  }
}

export function clearGuestCart() {
  try { localStorage.removeItem(STORAGE_KEY) }
  catch { throw storageFailure() }
  notifyCartChanged()
}

export function guestCartCount() {
  return readGuestCart().items.reduce((total, item) => total + item.quantity, 0)
}

export function notifyCartChanged(broadcast = false) {
  if (broadcast) {
    try { localStorage.setItem(CART_REVISION_KEY, `${Date.now()}:${Math.random()}`) }
    catch { /* Account cart is already persisted on the server. */ }
  }
  window.dispatchEvent(new Event(CART_CHANGED_EVENT))
}

export function onCartChanged(listener: () => void) {
  const storage = (event: StorageEvent) => {
    if (event.key === null || event.key === STORAGE_KEY || event.key === CART_REVISION_KEY) listener()
  }
  window.addEventListener(CART_CHANGED_EVENT, listener)
  window.addEventListener('storage', storage)
  return () => {
    window.removeEventListener(CART_CHANGED_EVENT, listener)
    window.removeEventListener('storage', storage)
  }
}
