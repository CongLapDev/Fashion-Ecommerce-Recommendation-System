import { api } from './client'
import type { Page } from '../types/catalog'
import type { InventoryItem, InventoryUpdate } from '../types/inventory'

export type InventoryQuery = {
  page: number
  size: number
  q?: string
  lowStock?: boolean
  stockStatus?: 'LOW' | 'OUT_OF_STOCK' | 'HEALTHY'
  activeOnly?: boolean
  variantId?: string
}

function queryString(query: InventoryQuery) {
  const params = new URLSearchParams({ page: String(query.page), size: String(query.size) })
  if (query.q) params.set('q', query.q)
  if (query.lowStock !== undefined) params.set('lowStock', String(query.lowStock))
  if (query.variantId) params.set('variantId', query.variantId)
  if (query.stockStatus) params.set('stockStatus', query.stockStatus)
  if (query.activeOnly) params.set('activeOnly', 'true')
  return params.toString()
}

export const adminInventoryApi = {
  list: (query: InventoryQuery) =>
    api<Page<InventoryItem>>(`/v1/admin/inventory?${queryString(query)}`),
  getByVariantId: async (variantId: string) => {
    const page = await api<Page<InventoryItem>>(
      `/v1/admin/inventory?${queryString({ page: 0, size: 1, variantId })}`,
    )
    return page.content[0] ?? null
  },
  update: (variantId: string, value: InventoryUpdate) =>
    api<InventoryItem>(`/v1/admin/inventory/${variantId}`, {
      method: 'PUT',
      body: JSON.stringify(value),
    }),
}
