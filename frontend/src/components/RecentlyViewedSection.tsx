import { useRecentlyViewed } from '../hooks/useRecentlyViewed'
import { ProductRail } from './ProductRail'

export function RecentlyViewedSection() {
  const history = useRecentlyViewed()
  return <ProductRail title="Đã xem gần đây" products={history.products} availableProductIds={history.availableProductIds} history />
}
