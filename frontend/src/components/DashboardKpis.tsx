import type { DashboardOverview } from '../types/dashboard'
import { dashboardMoney } from '../utils/dashboardLabels'

export function DashboardKpis({ report }: { report: DashboardOverview }) {
  const k = report.current
  const cards = [
    { key: 'adjustedRevenue', label: 'Doanh thu sau điều chỉnh', value: dashboardMoney.format(k.adjustedRevenue), help: 'Doanh thu hàng đã giao và thu tiền trừ hàng trả được duyệt trong kỳ, không tính ship. Có thể âm khi trả đơn giao từ kỳ trước.', main: true },
    { key: 'deliveredRevenue', label: 'Doanh thu bán hàng', value: dashboardMoney.format(k.deliveredRevenue), help: 'Subtotal trừ giảm giá, không ship. Ghi nhận tại lần giao đầu tiên và đã thanh toán.' },
    { key: 'returnDeduction', label: 'Điều chỉnh hàng trả', value: dashboardMoney.format(k.returnDeduction), help: 'Giá trị hàng được duyệt trả trong kỳ, không có nghĩa đã chuyển tiền hoàn.' },
    { key: 'placedOrders', label: 'Đơn đặt trong kỳ', value: String(k.placedOrders), help: 'Đếm theo ngày đặt đơn trong kỳ.' },
    { key: 'deliveredOrders', label: 'Đơn ghi nhận doanh thu', value: String(k.deliveredOrders), help: 'Đơn giao thành công và có bằng chứng thu tiền, cùng kỳ doanh thu bán hàng.' },
    { key: 'aov', label: 'AOV trước điều chỉnh trả', value: k.aov === null ? '—' : dashboardMoney.format(k.aov), help: 'Doanh thu bán hàng chia số đơn ghi nhận doanh thu, chưa trừ hàng trả. Không có đơn thì không áp dụng.' },
    { key: 'cancellationRate', label: 'Tỷ lệ hủy', value: k.cancellationRate === null ? '—' : `${k.cancellationRate}%`, help: 'Đơn đặt trong kỳ đang hủy / toàn bộ đơn đặt trong kỳ. Có thể thay đổi khi đơn bị hủy sau đó.' },
  ]
  return <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">{cards.map(card => {
    const growth = report.growthPercent[card.key]
    return <article key={card.key} className={`rounded-lg border p-5 ${card.main ? 'border-primary bg-primary-soft sm:col-span-2' : 'border-line bg-white'}`}>
      <h2 className="flex items-center gap-2 text-sm font-semibold text-muted">{card.label}<button type="button" title={card.help} aria-label={`Giải thích ${card.label}: ${card.help}`} className="inline-flex h-5 w-5 items-center justify-center rounded-full border border-line text-xs">?</button></h2>
      <p className={`mt-3 break-words text-2xl font-bold sm:text-3xl ${card.main && k.adjustedRevenue < 0 ? 'text-accent' : 'text-ink'}`}>{card.value}</p>
      <p className="mt-3 text-xs text-muted" title="So với kỳ liền trước cùng số ngày; không tính % khi kỳ trước bằng 0, âm hoặc không áp dụng.">{growth === null || growth === undefined ? '—' : `${growth > 0 ? '+' : ''}${growth}%`} so kỳ trước</p>
    </article>
  })}</div>
}
