import { getErrorMessage } from '../../utils/errors.js'

export const input = 'w-full rounded-md border border-line bg-white px-3 py-2'
export const button = 'rounded-md bg-primary px-4 py-2 font-semibold text-white disabled:opacity-50'
export const secondary = 'rounded-md border border-line px-4 py-2 font-semibold disabled:opacity-50'
export const slugify = (value: string) => value.toLowerCase().normalize('NFD')
  .replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '')

const messages: Record<string, string> = {
  BRAND_NAME_EXISTS: 'Tên thương hiệu đã tồn tại.', BRAND_SLUG_EXISTS: 'Đường dẫn thương hiệu đã tồn tại.',
  TAG_NAME_EXISTS: 'Tên tag đã tồn tại.', TAG_SLUG_EXISTS: 'Đường dẫn tag đã tồn tại.',
  CATALOG_TAG_NOT_FOUND: 'Tag đã chọn không còn tồn tại. Vui lòng chọn lại.',
  DUPLICATE_KEY: 'Dữ liệu đã tồn tại. Vui lòng kiểm tra tên, đường dẫn hoặc mã SKU.',
}
export function catalogError(cause: unknown): string {
  const code = cause && typeof cause === 'object' && 'code' in cause ? String(cause.code) : ''
  return messages[code] ?? getErrorMessage(cause)
}
export function catalogErrorField(cause: unknown): string | undefined {
  const code = cause && typeof cause === 'object' && 'code' in cause ? String(cause.code) : ''
  if (code.includes('SLUG')) return 'slug'
  if (code.includes('NAME_EXISTS')) return 'name'
  if (code === 'VARIANT_SKU_EXISTS') return 'sku'
  if (code === 'CATALOG_CATEGORY_NOT_FOUND') return 'categoryId'
  if (code === 'CATALOG_BRAND_NOT_FOUND') return 'brandId'
  if (code === 'CATALOG_TAG_NOT_FOUND') return 'tagIds'
  return undefined
}
