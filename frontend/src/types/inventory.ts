export type InventoryItem = {
  inventoryId: string
  variantId: string
  sku: string
  size: string | null
  color: string | null
  variantActive: boolean
  productId: string
  productName: string
  quantity: number
  reservedQuantity: number
  availableQuantity: number
  reorderThreshold: number
  lowStock: boolean
  version: number
  updatedAt: string
}

export type InventoryUpdate = {
  quantity: number
  reorderThreshold: number
  expectedVersion: number
}
