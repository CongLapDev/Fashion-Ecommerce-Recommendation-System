import { useCart } from '../cart/cart-context'
import { useCartRecommendations } from '../hooks/useCartRecommendations'
import { ProductRail } from './ProductRail'

export function CartRecommendationRail({ anchorVariantId, mutationRevision }: { anchorVariantId?: string; mutationRevision?: number }) {
  const popup = !!anchorVariantId
  const { data, loading } = useCartRecommendations(popup ? 'ADD_TO_CART' : 'CART', anchorVariantId, mutationRevision)
  const cart = useCart()
  if (!data?.products?.length && !loading) return null
  const title = popup ? 'Sản phẩm gợi ý cho bạn' : 'Sản phẩm gợi ý theo giỏ hàng'
  return <ProductRail title={title} products={data?.products ?? []} presentation={data?.presentation} loading={loading}
    popup={popup} source="cart-recommendation" onNavigate={popup ? cart.dismissDialogs : undefined} />
}
