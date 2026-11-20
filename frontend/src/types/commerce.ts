export type GuestCartItem = {
  variantId: string
  quantity: number
  addedAt: string
  productName: string
  thumbnailUrl: string | null
  price: number
  productId?: string | null
  productSlug?: string | null
  color?: string | null
  size?: string | null
  sku?: string | null
}

export type GuestCart = {
  version: 2 | 3
  items: GuestCartItem[]
}

export type GuestVariantMetadata = {
  variantId: string; productId: string; productName: string; productSlug: string
  sku: string | null; size: string | null; color: string | null; imageUrl: string | null; price: number
}

export type CartMergePayload = {
  version: 1
  items: Array<Pick<GuestCartItem, 'variantId' | 'quantity' | 'addedAt'>>
}

export type CartItem = {
  id: string
  variantId: string
  productId: string | null
  productName: string
  productSlug: string | null
  sku: string | null
  size: string | null
  color: string | null
  imageUrl: string | null
  unitPrice: number
  quantity: number
  availableQuantity: number
  lineTotal: number
  available: boolean
}

export type Cart = {
  items: CartItem[]
  subtotal: number
}

export type CartMergeResponse = {
  cart: Cart
  skippedItems: Array<{ variantId: string; reason: string }>
}

export type WishlistItem = {
  id: string
  productId: string
  productName: string
  slug: string | null
  imageUrl: string | null
  minPrice: number | null
  addedAt: string
}

export type Wishlist = { items: WishlistItem[] }
