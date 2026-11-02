import type { Variant } from '../../types/catalog'
import { slugify } from './catalogForm'

export const colorPresets = [
  { name: 'Đen', hex: '#000000' }, { name: 'Trắng', hex: '#FFFFFF' },
  { name: 'Xám', hex: '#808080' }, { name: 'Be', hex: '#F5F5DC' },
  { name: 'Nâu', hex: '#8B4513' }, { name: 'Đỏ', hex: '#DC2626' },
  { name: 'Hồng', hex: '#F472B6' }, { name: 'Cam', hex: '#F97316' },
  { name: 'Vàng', hex: '#EAB308' }, { name: 'Xanh lá', hex: '#16A34A' },
  { name: 'Xanh dương', hex: '#2563EB' }, { name: 'Xanh navy', hex: '#1E3A8A' },
]
export const letterSizes = ['XXS', 'XS', 'S', 'M', 'L', 'XL', '2XL', '3XL']
export const numberSizes = Array.from({ length: 21 }, (_, index) => String(28 + index))

/** Case/spacing differences do not create another customer-facing choice. Keep accents significant. */
export const normalizeAttribute = (value?: string | null) => (value ?? '').normalize('NFC').trim().replace(/\s+/g, ' ').toLocaleLowerCase('vi')

export function productColors(variants: Variant[]) {
  const colors = new Map<string, { name: string; hex: string | null }>()
  for (const variant of variants) {
    const key = normalizeAttribute(variant.color)
    if (key && !colors.has(key)) colors.set(key, { name: variant.color!, hex: variant.colorHex ?? null })
  }
  return [...colors.values()]
}

export function suggestVariantSku(name: string, id: string, color: string, size: string) {
  const prefix = slugify(name).split('-').slice(0, 3).join('-').slice(0, 15).replace(/-+$/, '') || 'SP'
  return [prefix, id.slice(0, 6), slugify(color), slugify(size)].filter(Boolean).join('-').toUpperCase()
}

export function duplicateVariant(variants: Variant[], color: string, size: string) {
  const matches = variants.filter(variant => normalizeAttribute(variant.color) === normalizeAttribute(color)
    && normalizeAttribute(variant.size) === normalizeAttribute(size))
  return matches.find(variant => variant.active) ?? matches[0]
}
