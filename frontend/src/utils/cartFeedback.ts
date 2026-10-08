export const CART_FEEDBACK_EVENT = 'hcl:cart-feedback'

export type CartFeedbackDetail = {
  imageUrl?: string | null
  message: string
  sourceRect?: {
    left: number
    top: number
    width: number
    height: number
  }
}

export function announceCartAdded(source: HTMLElement | null, imageUrl?: string | null) {
  const rect = source?.getBoundingClientRect()
  window.dispatchEvent(new CustomEvent<CartFeedbackDetail>(CART_FEEDBACK_EVENT, {
    detail: {
      imageUrl,
      message: 'Đã thêm sản phẩm vào giỏ hàng.',
      sourceRect: rect ? { left: rect.left, top: rect.top, width: rect.width, height: rect.height } : undefined,
    },
  }))
}

export function onCartFeedback(listener: (detail: CartFeedbackDetail) => void) {
  const handler = (event: Event) => listener((event as CustomEvent<CartFeedbackDetail>).detail)
  window.addEventListener(CART_FEEDBACK_EVENT, handler)
  return () => window.removeEventListener(CART_FEEDBACK_EVENT, handler)
}
