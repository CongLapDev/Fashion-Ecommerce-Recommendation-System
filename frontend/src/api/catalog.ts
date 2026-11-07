import { api } from './client'
import type { Brand, Category, Page, Product, ProductImage, Tag, Variant } from '../types/catalog'
import type { GuestVariantMetadata } from '../types/commerce'

export const catalogApi = {
  variantMetadata: (variantIds: string[]) => api<GuestVariantMetadata[]>('/v1/products/variants/metadata', {
    method: 'POST', body: JSON.stringify({ variantIds }),
  }, true),
  cards: async (productIds: string[], signal?: AbortSignal) => {
    const data = await api<{ products: Product[]; availableProductIds: string[] }>('/v1/products/cards', {
      method: 'POST', body: JSON.stringify({ productIds }), signal,
    })
    if (!data || !Array.isArray(data.products) || !Array.isArray(data.availableProductIds)) throw new TypeError('Invalid product cards response')
    return data
  },
  categories: () => api<Category[]>('/v1/categories'),
  brands: () => api<Brand[]>('/v1/brands'),
  tags: () => api<Tag[]>('/v1/tags'),
  products: (query: string) => api<Page<Product>>(`/v1/products?${query}`),
  search: (query: string) => api<Page<Product>>(`/v1/products/search?q=${encodeURIComponent(query)}`),
  detail: (slug: string) => api<Product>(`/v1/products/${slug}`),
}

export const adminCatalogApi = {
  product: (id: string) => api<Product>(`/v1/admin/products/${id}`),
  products: (page = 0, size = 20, search?: string, signal?: AbortSignal) =>
    api<Page<Product>>(`/v1/admin/products?page=${page}&size=${size}${search ? `&search=${encodeURIComponent(search)}` : ''}`, { signal }),
  categories: () => api<Category[]>('/v1/admin/categories'),
  brands: () => api<Brand[]>('/v1/admin/brands'),
  tags: () => api<Tag[]>('/v1/admin/tags'),
  saveProduct: (value: object, id?: string) =>
    api<Product>(`/v1/admin/products${id ? `/${id}` : ''}`, {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(value),
    }),
  deleteProduct: (id: string) => api(`/v1/admin/products/${id}`, { method: 'DELETE' }),
  saveCategory: (value: object, id?: string) =>
    api<Category>(`/v1/admin/categories${id ? `/${id}` : ''}`, {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(value),
    }),
  deleteCategory: (id: string) => api(`/v1/admin/categories/${id}`, { method: 'DELETE' }),
  saveBrand: (value: object, id?: string) =>
    api<Brand>(`/v1/admin/brands${id ? `/${id}` : ''}`, {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(value),
    }),
  deleteBrand: (id: string) => api(`/v1/admin/brands/${id}`, { method: 'DELETE' }),
  saveTag: (value: object, id?: string) =>
    api<Tag>(`/v1/admin/tags${id ? `/${id}` : ''}`, {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(value),
    }),
  deleteTag: (id: string) => api(`/v1/admin/tags/${id}`, { method: 'DELETE' }),
  saveVariant: (productId: string, value: object, id?: string) =>
    api<Variant>(`/v1/admin/products/${productId}/variants${id ? `/${id}` : ''}`, {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(value),
    }),
  deleteVariant: (productId: string, id: string) =>
    api(`/v1/admin/products/${productId}/variants/${id}`, { method: 'DELETE' }),
  activateVariant: (productId: string, id: string) =>
    api<Variant>(`/v1/admin/products/${productId}/variants/${id}/activate`, { method: 'PATCH' }),
  uploadImage: (productId: string, file: File, sortOrder: number, primary: boolean) => {
    const body = new FormData()
    body.append('file', file)
    body.append('sortOrder', String(sortOrder))
    body.append('primary', String(primary))
    return api<ProductImage>(`/v1/admin/products/${productId}/images`, { method: 'POST', body })
  },
  updateImage: (productId: string, id: string, sortOrder: number, primary: boolean) =>
    api<ProductImage>(`/v1/admin/products/${productId}/images/${id}`, {
      method: 'PUT',
      body: JSON.stringify({ sortOrder, primary }),
    }),
  deleteImage: (productId: string, id: string) =>
    api(`/v1/admin/products/${productId}/images/${id}`, { method: 'DELETE' }),
}
