import type { Product } from '../../types/catalog'

export type ProductFormValue = {
  name: string; slug: string; categoryId: string; brandId: string; basePrice: string
  gender: '' | 'MALE' | 'FEMALE' | 'UNISEX'; style: string; material: string; description: string; tagIds: string[]; status: Product['status']
}
export const emptyProduct: ProductFormValue = { name: '', slug: '', categoryId: '', brandId: '', basePrice: '', gender: '', style: '', material: '', description: '', tagIds: [], status: 'DRAFT' }
export function productFormValue(product: Product): ProductFormValue {
  return { name: product.name, slug: product.slug, categoryId: product.category.id, brandId: product.brand.id,
    basePrice: String(product.basePrice), gender: product.gender ?? '', style: product.style ?? '', material: product.material ?? '',
    description: product.description ?? '', tagIds: product.tags.map(tag => tag.id), status: product.status }
}
export function productPayload(value: ProductFormValue) {
  return { ...value, basePrice: Number(value.basePrice), gender: value.gender || null }
}
export function validateProduct(value: ProductFormValue): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!value.name.trim()) errors.name = 'Vui lòng nhập tên sản phẩm.'
  if (!/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(value.slug)) errors.slug = 'Đường dẫn chỉ gồm chữ thường không dấu, số và dấu gạch ngang.'
  if (!value.categoryId) errors.categoryId = 'Vui lòng chọn danh mục.'
  if (!value.brandId) errors.brandId = 'Vui lòng chọn thương hiệu.'
  if (!value.basePrice.trim() || !Number.isFinite(Number(value.basePrice)) || Number(value.basePrice) < 0) errors.basePrice = 'Giá gốc phải là số không âm.'
  return errors
}
