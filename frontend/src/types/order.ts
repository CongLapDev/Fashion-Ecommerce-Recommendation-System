import type { Page } from './catalog'

export type OrderStatus = 'PENDING' | 'CONFIRMED' | 'PROCESSING' | 'SHIPPED' | 'DELIVERED' | 'COMPLETED' | 'CANCELLED' | 'RETURNED'
export type PaymentStatus = 'PENDING' | 'PAID' | 'FAILED' | 'REFUNDED'
export type PaymentMethod = 'COD' | 'ZALOPAY'
export type ShippingMethod = 'STANDARD' | 'EXPRESS'

export type CheckoutInput = {
  addressId: string
  paymentMethod: PaymentMethod
  shippingMethod: ShippingMethod
  couponCode?: string
  notes?: string
  returnUrl?: string
}

export type CheckoutResult = {
  id: string
  orderNumber: string
  status: OrderStatus
  paymentStatus: PaymentStatus
  paymentMethod: PaymentMethod
  totalAmount: number
  paymentUrl?: string | null
}

export type OrderSummary = Omit<CheckoutResult, 'paymentUrl'> & { orderedAt: string }
export type OrderPage = Page<OrderSummary>
export type AdminOrderSummary = OrderSummary & { recipientName: string; recipientPhone: string; itemQuantity: number }
export type AdminOrderPage = Page<AdminOrderSummary>
export type OrderWorkQueue = { codPending: number; confirmed: number; processing: number; shipped: number; total: number; latestOrderId: string | null }

export type OrderItem = {
  id: string
  variantId: string | null
  productId?: string | null
  productName: string
  sku: string
  size?: string | null
  color?: string | null
  imageUrl?: string | null
  unitPrice: number
  quantity: number
  subtotal: number
}

export type OrderHistory = {
  id: string
  status: OrderStatus
  note?: string | null
  changedBy?: string | null
  createdAt: string
}

export type OrderDetail = OrderSummary & {
  paymentUrl?: string | null
  shippingMethod: ShippingMethod
  shippingAddress: {
    name: string
    phone: string
    province: string
    district: string
    ward?: string | null
    street: string
  }
  subtotal: number
  shippingFee: number
  discountAmount: number
  couponCode?: string | null
  notes?: string | null
  items: OrderItem[]
  history: OrderHistory[]
}

export type SavedAddress = {
  id: string
  fullName: string
  phone: string
  province: string
  district: string
  ward?: string | null
  street: string
  defaultAddress: boolean
}

export type CreateAddressInput = Omit<SavedAddress, 'id'>

export type ZaloPayReturnPayload = {
  appId: string
  appTransId: string
  pmcid: string
  bankCode: string
  amount: string
  discountAmount: string
  status: string
  checksum: string
}

export type PaymentReturnResponse = {
  orderId: string
  orderNumber: string
  orderStatus: OrderStatus
  paymentStatus: PaymentStatus
  totalAmount: number
  appTransId: string
}
