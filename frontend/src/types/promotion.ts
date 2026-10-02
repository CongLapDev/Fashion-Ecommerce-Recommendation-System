export type CouponType = 'PERCENTAGE' | 'FIXED_AMOUNT'

export type Coupon = {
  id: string
  code: string
  type: CouponType
  value: number
  minOrderAmount: number
  maxDiscountAmount?: number
  maxUses?: number
  usedCount: number
  startsAt: string
  expiresAt: string
  active: boolean
  categoryIds: string[]
  version: number
  createdAt: string
  updatedAt: string
}

export type CouponInput = {
  code: string
  type: CouponType
  value: number
  minOrderAmount: number
  maxDiscountAmount: number | null
  maxUses: number | null
  startsAt: string
  expiresAt: string
  active: boolean
  categoryIds: string[]
  expectedVersion?: number
}

export type CouponValidationInput = {
  code: string
  items: Array<{ variantId: string; quantity: number }>
}

export type CouponValidation = {
  code: string
  type: CouponType
  subtotal: number
  eligibleSubtotal: number
  discountAmount: number
  totalAfterDiscount: number
}
