import type { Variant } from '../../types/catalog'
import { normalizeAttribute } from './variantHelpers'

export function colorImage(variants: Variant[], color?: string | null) {
  return variants.find(variant => normalizeAttribute(variant.color) === normalizeAttribute(color) && variant.imageUrl)?.imageUrl
}

export function variantPayload(variant: Variant, imageUrl: string | null = variant.imageUrl ?? null) {
  return { sku: variant.sku, size: variant.size ?? null, color: variant.color ?? null, colorHex: variant.colorHex ?? null,
    price: variant.price, originalPrice: variant.originalPrice ?? null, active: variant.active, imageUrl }
}

export type VariantInput = ReturnType<typeof variantPayload>
