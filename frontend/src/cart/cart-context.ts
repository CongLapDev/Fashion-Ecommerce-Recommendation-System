import { createContext, useContext } from 'react'
import type { Product, Variant } from '../types/catalog'
import type { Cart, GuestCart } from '../types/commerce'
import type { EventSource } from '../api/events'

export type CartAddition = {
  product: Product
  variant: Variant
  quantityAdded: number
  reachedLimit: boolean
  cart: Cart | GuestCart
  revision: number
  trigger?: HTMLElement | null
}

export type CartSelection = { product: Product; source: EventSource; trigger: HTMLElement | null }

export type CartState = {
  cart: Cart | null
  guestCart: GuestCart
  totalQuantity: number
  subtotal: number
  revision: number
  pending: boolean
  loading: boolean
  error: string
  addition: CartAddition | null
  selection: CartSelection | null
  dismissDialogs: () => void
  requestAdd: (product: Product, source: EventSource, trigger: HTMLElement | null) => Promise<void>
  reload: () => Promise<void>
  add: (product: Product, variant: Variant, quantity: number, source: EventSource, trigger?: HTMLElement | null) => Promise<CartAddition>
  update: (id: string, quantity: number) => Promise<void>
  remove: (id: string) => Promise<void>
}

export const CartContext = createContext<CartState | null>(null)

export function useCart() {
  const cart = useContext(CartContext)
  if (!cart) throw new Error('CartProvider is missing')
  return cart
}
