import { api } from './client'
import type { Cart, CartMergePayload, CartMergeResponse, Wishlist, WishlistItem } from '../types/commerce'

export const cartApi = {
  get: () => api<Cart>('/v1/cart'),
  add: (variantId: string, quantity: number) => api<Cart>('/v1/cart/items', {
    method: 'POST',
    body: JSON.stringify({ variantId, quantity }),
  }, true),
  update: (itemId: string, quantity: number) => api<Cart>(`/v1/cart/items/${itemId}`, {
    method: 'PUT',
    body: JSON.stringify({ quantity }),
  }, true),
  remove: (itemId: string) => api<void>(`/v1/cart/items/${itemId}`, { method: 'DELETE' }, true),
  merge: (guestCart: CartMergePayload) => api<CartMergeResponse>('/v1/cart/merge', {
    method: 'POST',
    body: JSON.stringify(guestCart),
  }, true),
}

export const wishlistApi = {
  get: () => api<Wishlist>('/v1/wishlist'),
  add: (productId: string) => api<WishlistItem>('/v1/wishlist/items', {
    method: 'POST',
    body: JSON.stringify({ productId }),
  }),
  remove: (productId: string) => api<void>(`/v1/wishlist/items/${productId}`, { method: 'DELETE' }),
}
