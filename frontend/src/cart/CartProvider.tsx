import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react'
import { cartApi } from '../api/commerce'
import { catalogApi } from '../api/catalog'
import { recordEvent, type EventSource } from '../api/events'
import { useAuth } from '../auth/auth-context'
import type { Product, Variant } from '../types/catalog'
import type { Cart, GuestCart } from '../types/commerce'
import { getErrorMessage } from '../utils/errors.js'
import { addGuestCartItem, notifyCartChanged, onCartChanged, readGuestCart, removeGuestCartItem, updateGuestCartItem, writeGuestCart } from '../utils/guestCart'
import { CartContext, type CartAddition, type CartSelection } from './cart-context'
import { CartDialogs } from '../components/CartDialogs'

type Snapshot = { identity: string; epoch: number; cart: Cart | null; guestCart: GuestCart; revision: number }
const emptyGuest: GuestCart = { version: 3, items: [] }
const failure = (errorCode: string) => Object.assign(new Error(errorCode), { errorCode })

export function CartProvider({ children }: { children: ReactNode }) {
  const auth = useAuth()
  const identity = auth.authenticated ? auth.userId ?? 'restoring' : 'guest'
  const currentIdentity = useRef(identity)
  const identityEpoch = useRef(0)
  if (currentIdentity.current !== identity) {
    currentIdentity.current = identity
    identityEpoch.current++
  }
  const epoch = identityEpoch.current
  const mounted = useRef(true)
  const generation = useRef(0)
  const revision = useRef(0)
  const mutation = useRef<{ identity: string; epoch: number } | null>(null)
  const internalNotification = useRef(false)
  const refreshAfterMutation = useRef(false)
  const [snapshot, setSnapshot] = useState<Snapshot>(() => ({ identity, epoch, cart: null, guestCart: identity === 'guest' ? readGuestCart() : emptyGuest, revision: 0 }))
  const [operation, setOperation] = useState<{ identity: string; epoch: number } | null>(null)
  const [loadIdentity, setLoadIdentity] = useState<number | null>(null)
  const [failureState, setFailureState] = useState({ identity, epoch, message: '' })
  const [dialogs, setDialogs] = useState<{ identity: string; epoch: number; addition: CartAddition | null; selection: CartSelection | null }>({ identity, epoch, addition: null, selection: null })
  const active = useCallback(() => mounted.current && currentIdentity.current === identity && identityEpoch.current === epoch, [identity, epoch])

  const commit = useCallback((cart: Cart | null, guestCart = emptyGuest) => {
    const nextRevision = ++revision.current
    if (active()) setSnapshot({ identity, epoch, cart, guestCart, revision: nextRevision })
    return nextRevision
  }, [identity, epoch, active])

  const reload = useCallback(async () => {
    if (!auth.ready || (mutation.current?.identity === identity && mutation.current.epoch === epoch)) return
    const request = ++generation.current
    setLoadIdentity(epoch)
    try {
      const cart = identity === 'guest' ? null : await cartApi.get()
      if (active() && request === generation.current) {
        const guest = identity === 'guest' ? readGuestCart() : emptyGuest
        commit(cart, guest)
        setFailureState({ identity, epoch, message: '' })
        setLoadIdentity(null)
        const missing = guest.items.filter(item => !item.productId)
        if (identity === 'guest' && missing.length) {
          try {
            const metadata = []
            for (let offset = 0; offset < missing.length; offset += 1000) metadata.push(...await catalogApi.variantMetadata(missing.slice(offset, offset + 1000).map(item => item.variantId)))
            if (active() && request === generation.current && metadata.length) {
              const byId = new Map(metadata.map(item => [item.variantId, item]))
              const enriched: GuestCart = { version: 3, items: guest.items.map(item => {
                const current = byId.get(item.variantId)
                return current ? { ...item, productId: current.productId, productSlug: current.productSlug, color: current.color,
                  size: current.size, sku: current.sku, productName: current.productName, price: current.price, thumbnailUrl: current.imageUrl } : item
              }) }
              internalNotification.current = true
              try { writeGuestCart(enriched); commit(null, enriched) } finally { internalNotification.current = false }
            }
          } catch { /* Keep the intact legacy cart when optional metadata cannot be loaded. */ }
        }
      }
    } catch (cause) {
      if (active() && request === generation.current) setFailureState({ identity, epoch, message: getErrorMessage(cause) })
    } finally {
      if (active() && request === generation.current) setLoadIdentity(null)
    }
  }, [identity, epoch, auth.ready, active, commit])

  useEffect(() => {
    mounted.current = true
    void reload()
    const unsubscribe = onCartChanged(() => {
      if (internalNotification.current) return
      if (mutation.current?.identity === identity && mutation.current.epoch === epoch) refreshAfterMutation.current = true
      else void reload()
    })
    return () => { mounted.current = false; unsubscribe() }
  }, [reload, identity, epoch])

  function publish() {
    internalNotification.current = true
    try { notifyCartChanged(identity !== 'guest') } finally { internalNotification.current = false }
  }

  function writeGuest<T>(work: () => T): T {
    internalNotification.current = true
    try { return work() } finally { internalNotification.current = false }
  }

  async function mutate<T>(work: () => Promise<T>) {
    if (!auth.ready || !active()) throw failure('CART_IDENTITY_CHANGED')
    if (mutation.current?.identity === identity && mutation.current.epoch === epoch) throw failure('CART_MUTATION_PENDING')
    const ticket = { identity, epoch }
    mutation.current = ticket
    generation.current++
    setOperation(ticket)
    setLoadIdentity(null)
    setFailureState({ identity, epoch, message: '' })
    try {
      return await work()
    } catch (cause) {
      if (identity !== 'guest') refreshAfterMutation.current = true
      if (active()) setFailureState({ identity, epoch, message: getErrorMessage(cause) })
      throw cause
    } finally {
      internalNotification.current = false
      if (mutation.current === ticket) mutation.current = null
      if (active()) setOperation(null)
      if (active() && refreshAfterMutation.current) {
        refreshAfterMutation.current = false
        void reload()
      }
    }
  }

  async function add(product: Product, variant: Variant, quantity: number, source: EventSource, trigger = document.activeElement as HTMLElement | null): Promise<CartAddition> {
    return mutate(async () => {
      let cart: Cart | GuestCart
      let quantityAdded = quantity
      let reachedLimit = false
      let acceptedProduct = product
      let acceptedVariant = variant
      if (identity === 'guest') {
        const result = writeGuest(() => addGuestCartItem({ variantId: variant.id, productId: product.id, productSlug: product.slug,
          productName: product.name, color: variant.color ?? null, size: variant.size ?? null, sku: variant.sku,
          thumbnailUrl: variant.imageUrl ?? product.images.find(image => image.primary)?.imageUrl ?? product.images[0]?.imageUrl ?? null,
          price: variant.price }, quantity))
        cart = result.cart
        quantityAdded = result.quantityAdded
        reachedLimit = result.reachedLimit
        if (!quantityAdded) throw failure('CART_QUANTITY_LIMIT')
      } else {
        cart = await cartApi.add(variant.id, quantity)
        const line = cart.items.find(item => item.variantId === variant.id)
        if (line) {
          acceptedProduct = { ...product, id: line.productId ?? product.id, name: line.productName, slug: line.productSlug ?? product.slug }
          acceptedVariant = { ...variant, price: line.unitPrice, imageUrl: line.imageUrl ?? undefined,
            color: line.color ?? undefined, size: line.size ?? undefined, sku: line.sku ?? variant.sku }
        }
      }
      if (!active()) throw failure('CART_IDENTITY_CHANGED')
      const nextRevision = 'version' in cart ? commit(null, cart) : commit(cart)
      recordEvent('ADD_TO_CART', acceptedProduct.id, { source, variantId: variant.id })
      if (identity !== 'guest') publish()
      const addition = { product: acceptedProduct, variant: acceptedVariant, quantityAdded, reachedLimit, cart, revision: nextRevision, trigger }
      setDialogs({ identity, epoch, addition, selection: null })
      return addition
    })
  }

  async function requestAdd(product: Product, source: EventSource, trigger: HTMLElement | null) {
    const detail = product.variants.length ? product : await catalogApi.detail(product.slug)
    if (!active()) return
    const variants = detail.variants.filter(variant => variant.active)
    if (!variants.length) throw failure('CART_VARIANT_UNAVAILABLE')
    if (variants.length === 1) await add(detail, variants[0], 1, source, trigger)
    else setDialogs({ identity, epoch, addition: null, selection: { product: detail, source, trigger } })
  }

  async function update(id: string, quantity: number) {
    await mutate(async () => {
      if (identity === 'guest') commit(null, writeGuest(() => updateGuestCartItem(id, quantity)))
      else {
        const cart = await cartApi.update(id, quantity)
        if (!active()) return
        commit(cart)
      }
      if (identity !== 'guest') publish()
    })
  }

  async function remove(id: string) {
    await mutate(async () => {
      if (identity === 'guest') commit(null, writeGuest(() => removeGuestCartItem(id)))
      else {
        await cartApi.remove(id)
        const cart = await cartApi.get()
        if (!active()) return
        commit(cart)
      }
      if (identity !== 'guest') publish()
    })
  }

  const visible = snapshot.identity === identity && snapshot.epoch === epoch ? snapshot : { cart: null, guestCart: emptyGuest, revision: 0 }
  const items = identity === 'guest' ? visible.guestCart.items : visible.cart?.items ?? []
  return <CartContext.Provider value={{ cart: visible.cart, guestCart: visible.guestCart,
    totalQuantity: items.reduce((sum, item) => sum + item.quantity, 0),
    subtotal: identity === 'guest' ? visible.guestCart.items.reduce((sum, item) => sum + item.price * item.quantity, 0) : visible.cart?.subtotal ?? 0,
    revision: visible.revision, pending: operation?.identity === identity && operation.epoch === epoch, loading: !auth.ready || loadIdentity === epoch,
    error: failureState.identity === identity && failureState.epoch === epoch ? failureState.message : '', reload, add, update, remove,
    addition: dialogs.identity === identity && dialogs.epoch === epoch ? dialogs.addition : null,
    selection: dialogs.identity === identity && dialogs.epoch === epoch ? dialogs.selection : null,
    dismissDialogs: () => setDialogs({ identity, epoch, addition: null, selection: null }), requestAdd,
  }}>{children}<CartDialogs /></CartContext.Provider>
}
