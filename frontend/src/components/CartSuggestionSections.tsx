import { useCartRecommendations } from '../hooks/useCartRecommendations'
import { useBestsellers } from '../hooks/useBestsellers'
import { ProductRail } from './ProductRail'

export function CartSuggestionSections() {
  const recommendations = useCartRecommendations('CART')
  const sales = useBestsellers(recommendations.data?.products.map(product => product.id) ?? [])
  return <>
    <ProductRail title="Sản phẩm gợi ý theo giỏ hàng" products={recommendations.data?.products ?? []}
      presentation={recommendations.data?.presentation} loading={recommendations.loading} source="cart-recommendation" />
    <ProductRail title={sales.data?.title ?? 'Sản phẩm bán chạy'} products={sales.data?.products ?? []}
      presentation={sales.data?.presentation} loading={sales.loading} source="cart-bestseller" />
  </>
}
