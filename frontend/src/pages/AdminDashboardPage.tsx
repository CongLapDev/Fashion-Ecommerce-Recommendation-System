import { lazy, Suspense, useCallback, useState, type FormEvent } from 'react'
import { useAuth } from '../auth/auth-context'
import { exportDashboard, getDashboardOperations, getDashboardReport, getRecentDashboardOrders } from '../api/dashboard'
import { DashboardOperationsPanel } from '../components/DashboardOperationsPanel'
import { DashboardKpis } from '../components/DashboardKpis'
import { DashboardTables, DashboardRecentOrders } from '../components/DashboardTables'
import { useDashboardResource } from '../hooks/useDashboardResource'
import type { DashboardFilters, DashboardRange } from '../types/dashboard'
import { getErrorMessage } from '../utils/errors.js'

const DashboardCharts = lazy(() => import('../components/DashboardCharts').then(module => ({ default: module.DashboardCharts })))

const ranges: { value: DashboardRange; label: string }[] = [{ value: 'today', label: 'Hôm nay' }, { value: '7days', label: '7 ngày' }, { value: '30days', label: '30 ngày' }, { value: 'custom', label: 'Tùy chọn ngày' }]
export function AdminDashboardPage() { const { userId } = useAuth(); return <Dashboard key={userId} /> }
function Dashboard() {
  const [filters, setFilters] = useState<DashboardFilters>({ range: '30days' })
  const [selected, setSelected] = useState<DashboardRange>('30days')
  const [from, setFrom] = useState(''), [to, setTo] = useState(''), [validation, setValidation] = useState('')
  const [exporting, setExporting] = useState(false), [exportError, setExportError] = useState('')
  const load = useCallback(() => getDashboardReport(filters), [filters])
  const report = useDashboardResource(load)
  const loadLive = useCallback(async () => { const [operations, recentOrders] = await Promise.all([getDashboardOperations(), getRecentDashboardOrders()]); return { operations, recentOrders } }, [])
  const live = useDashboardResource(loadLive, 30000)
  function choose(range: DashboardRange) { setSelected(range); setValidation(''); if (range !== 'custom') setFilters({ range }) }
  function apply(event: FormEvent) {
    event.preventDefault()
    const days = (Date.parse(to) - Date.parse(from)) / 86400000 + 1
    if (!from || !to || !Number.isFinite(days) || days < 1 || days > 366) { setValidation('Chọn từ ngày đến ngày hợp lệ, tối đa 366 ngày.'); return }
    setValidation(''); setFilters({ range: 'custom', from, to })
  }
  async function download() {
    if (!report.data || exporting || report.stale || report.loading) return
    setExporting(true); setExportError('')
    try {
      const w = report.data.overview.window
      const blob = await exportDashboard({ range: 'custom', from: w.from, to: w.to, asOf: w.asOf })
      const url = URL.createObjectURL(blob), link = document.createElement('a')
      link.href = url; link.download = `hcl-dashboard-${w.from}-${w.to}.csv`; link.click()
      setTimeout(() => URL.revokeObjectURL(url), 1000)
    } catch (cause) { setExportError(getErrorMessage(cause)) } finally { setExporting(false) }
  }
  return <section className="mx-auto min-w-0 max-w-7xl space-y-6 px-4 py-7 sm:px-6">
    <header className="flex flex-wrap items-end justify-between gap-4"><div><p className="text-xs font-bold uppercase tracking-widest text-accent">HCL Fashion · Quản trị kinh doanh</p><h1 className="mt-2 text-3xl font-bold">Tổng quan kinh doanh</h1><p className="mt-2 text-sm text-muted">Doanh thu hàng hóa, đơn giao và vận hành theo giờ Việt Nam</p></div><button disabled={!report.data || report.stale || report.loading || exporting} className="rounded-md bg-primary px-5 py-3 text-sm font-bold text-white disabled:opacity-50" onClick={() => void download()}>{exporting ? 'Đang xuất CSV…' : 'Xuất CSV'}</button></header>
    <div className="rounded-lg border border-line bg-white p-4"><div role="group" aria-label="Kỳ báo cáo" className="flex flex-wrap gap-2">{ranges.map(range => <button key={range.value} aria-pressed={selected === range.value} onClick={() => choose(range.value)} className={`rounded-md border px-4 py-2 text-sm font-semibold ${selected === range.value ? 'border-primary bg-primary-soft text-primary' : 'border-line'}`}>{range.label}</button>)}<button disabled={report.loading} onClick={() => void report.refresh()} className="ml-auto rounded-md border border-line px-4 py-2 text-sm disabled:opacity-50">Làm mới báo cáo</button></div>
      {selected === 'custom' && <form onSubmit={apply} className="mt-4 flex flex-wrap items-end gap-3"><label className="field m-0"><span>Từ ngày (giờ Việt Nam)</span><input required type="date" value={from} max={to || undefined} onChange={event => setFrom(event.target.value)} /></label><label className="field m-0"><span>Đến ngày (giờ Việt Nam)</span><input required type="date" value={to} min={from || undefined} onChange={event => setTo(event.target.value)} /></label><button className="rounded-md bg-primary px-5 py-3 font-semibold text-white" type="submit">Áp dụng</button></form>}
      {validation && <p role="alert" className="notice error">{validation}</p>}
      {report.data && <p className="mt-3 text-xs text-muted">Kỳ đang hiển thị: {report.data.overview.window.from} → {report.data.overview.window.to} · {report.data.overview.timezone} · Chốt số liệu: {new Date(report.data.overview.window.asOf).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })}</p>}
    </div>
    {exportError && <p role="alert" className="notice error">Không xuất được CSV: {exportError}</p>}
    <DashboardOperationsPanel data={live.data?.operations ?? null} loading={live.loading} error={live.error} stale={live.stale} refresh={() => void live.refresh()} />
    {report.error && <p role="alert" className="notice error">{report.error} {report.data ? 'Đang giữ dữ liệu cũ. ' : ''}<button className="font-semibold underline" onClick={() => void report.refresh()}>Thử lại báo cáo</button></p>}
    {report.stale && <p className="notice" role="status">Dữ liệu báo cáo cũ; bộ lọc mới chỉ được hiển thị sau khi tải thành công. Kỳ của dữ liệu đang xem ghi phía trên.</p>}
    {report.loading && <div role="status" aria-label="Đang tải báo cáo" className="grid grid-cols-2 gap-3 xl:grid-cols-4">{[0, 1, 2, 3].map(n => <div key={n} className="h-28 rounded-lg bg-panel motion-safe:animate-pulse" />)}</div>}
    {report.data && <>
      {report.data.overview.excludedDeliveryEvidence > 0 && <p role="status" className="notice">Có {report.data.overview.excludedDeliveryEvidence} đơn đã giao/hoàn tất/trả thiếu bằng chứng giao hoặc thu tiền trên toàn hệ thống. Các đơn chưa đủ bằng chứng không được cộng vào doanh thu.</p>}
      <DashboardKpis report={report.data.overview} /><Suspense fallback={<div className="h-80 animate-pulse rounded-lg bg-panel" role="status" aria-label="Đang tải biểu đồ kinh doanh" />}><DashboardCharts series={report.data.series} /></Suspense><DashboardTables report={report.data} />
    </>}
    {live.data && <DashboardRecentOrders orders={live.data.recentOrders} />}
  </section>
}
