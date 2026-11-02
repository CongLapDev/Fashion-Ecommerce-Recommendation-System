import { Link } from 'react-router-dom'
import type { DashboardOperations } from '../types/dashboard'
import { codPendingLink, dashboardOrderLink, dashboardTime } from '../utils/dashboardLabels'
import { returnDate } from '../utils/returnLabels'

export function DashboardOperationsPanel({ data, loading, error, stale, refresh }: { data: DashboardOperations | null; loading: boolean; error: string; stale: boolean; refresh: () => void }) {
  return <section className="rounded-lg border border-line bg-white p-5" aria-labelledby="dashboard-operations-title">
    <header className="mb-4 flex flex-wrap items-center justify-between gap-3"><div><h2 id="dashboard-operations-title" className="text-xl font-bold">Vận hành hiện tại</h2><p className="mt-1 text-xs text-muted">Không phụ thuộc kỳ báo cáo · Tự cập nhật mỗi 30 giây khi tab hiển thị</p></div><button disabled={loading} className="rounded-md border border-line px-4 py-2 text-sm font-semibold disabled:opacity-50" onClick={refresh}>Làm mới vận hành</button></header>
    {error && <p role="alert" className="notice error">{error}{data ? ' Đang giữ dữ liệu cũ; vui lòng thử làm mới.' : ' Chưa tải được dữ liệu vận hành.'}</p>}
    {!data && loading && <div role="status" aria-label="Đang tải vận hành" className="h-32 rounded-md bg-panel motion-safe:animate-pulse" />}
    {data && <>
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <Link to={codPendingLink} className="rounded-md border-l-4 border-accent bg-accent/5 p-4"><span className="text-sm">COD chờ xác nhận</span><strong className="my-1 block text-3xl">{data.codPending.count}</strong><span className="text-xs text-muted">Ưu tiên đơn chờ lâu nhất</span></Link>
        <Link to="/admin/reviews?status=PENDING" className="rounded-md border border-line p-4"><span className="text-sm">Review chờ duyệt</span><strong className="my-1 block text-3xl">{data.pendingReviews}</strong></Link>
        <Link to="/admin/inventory?stockStatus=LOW&activeOnly=true" className="rounded-md border border-line p-4"><span className="text-sm">SKU sắp hết hàng</span><strong className="my-1 block text-3xl">{data.stock.lowStockSkus}</strong><span className="text-xs text-muted">Còn hàng, khả dụng không quá ngưỡng</span></Link>
        <Link to="/admin/inventory?stockStatus=OUT_OF_STOCK&activeOnly=true" className="rounded-md border border-line p-4"><span className="text-sm">SKU hết hàng</span><strong className="my-1 block text-3xl">{data.stock.outOfStockSkus}</strong><span className="text-xs text-muted">SKU đang bán của sản phẩm ACTIVE</span></Link>
      </div>
      {data.codPending.oldest.length > 0 && <ol className="mt-4 divide-y divide-line">{data.codPending.oldest.map(order => <li key={order.id} className="flex flex-wrap justify-between gap-2 py-2 text-sm"><Link className="font-semibold text-primary underline" to={dashboardOrderLink(order.id, order.orderNumber)}>{order.orderNumber}</Link><span className="text-muted">Đặt {returnDate(order.orderedAt)}</span></li>)}</ol>}
      <footer className="mt-4 flex flex-wrap justify-between gap-2 text-xs text-muted"><span>Cập nhật lúc: {dashboardTime(data.updatedAt)} (giờ Việt Nam){stale && ' · Dữ liệu cũ'}</span><span>Sản phẩm hiện có: {data.catalog.totalProducts} · ACTIVE {data.catalog.active} · DRAFT {data.catalog.draft} · INACTIVE {data.catalog.inactive}</span></footer>
    </>}
  </section>
}
