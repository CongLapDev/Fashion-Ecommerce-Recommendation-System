import { useCallback, useState, type FormEvent } from 'react'
import { Link, Navigate, useSearchParams } from 'react-router-dom'
import { getAdminReturns } from '../api/return'
import { useAuth } from '../auth/auth-context'
import { isNotificationReference } from '../utils/adminNotifications'
import { ReturnStatusBadge } from '../components/ReturnStatusBadge'
import { useReturnResource } from '../hooks/useReturnResource'
import { isReturnStatus, type ReturnStatus } from '../types/return'
import { returnDate, returnMoney } from '../utils/returnLabels'

const pageSize = 20
const filters: { value: ReturnStatus | ''; label: string }[] = [
  { value: '', label: 'Tất cả' }, { value: 'REQUESTED', label: 'Chờ xử lý' },
  { value: 'APPROVED', label: 'Đã chấp nhận' }, { value: 'REJECTED', label: 'Đã từ chối' },
]

export function AdminReturnsPage() {
  const { userId } = useAuth()
  const [params] = useSearchParams()
  const id = params.get('returnId')
  if (isNotificationReference(id)) return <Navigate to={`/admin/returns/${encodeURIComponent(id)}`} replace />
  return <ReturnList key={userId} />
}

function ReturnList() {
  const [params, setParams] = useSearchParams()
  const selected = params.get('status') ?? 'REQUESTED'
  const status = isReturnStatus(selected) ? selected : ''
  const search = (params.get('search') ?? '').slice(0, 100)
  const rawPage = Number(params.get('page') ?? 0)
  const page = Number.isSafeInteger(rawPage) && rawPage >= 0 ? rawPage : 0
  const [searchInput, setSearchInput] = useState(search)
  const load = useCallback(() => getAdminReturns({ status, search, page, size: pageSize }), [status, search, page])
  const { data, loading, error, refresh } = useReturnResource(load)

  function updateQuery(next: { status?: ReturnStatus | ''; search?: string; page?: number }) {
    const query = new URLSearchParams(params)
    query.set('status', next.status ?? status)
    query.set('search', next.search ?? search)
    query.set('page', String(next.page ?? 0))
    setParams(query)
  }
  function submitSearch(event: FormEvent) { event.preventDefault(); updateQuery({ search: searchInput.trim() }) }

  return <section className="mx-auto max-w-7xl px-5 py-8">
    <header className="mb-6 flex flex-wrap items-end justify-between gap-4">
      <div><p className="text-xs font-bold uppercase tracking-[.18em] text-accent">Quản trị thương mại</p>
        <h1 className="mt-2 text-3xl font-bold">Yêu cầu hoàn hàng</h1>
        <p className="mt-2 text-sm text-muted">Liên hệ khách hàng và kiểm tra hàng bên ngoài hệ thống trước khi quyết định.</p></div>
      <button type="button" disabled={loading} className="rounded-md border border-line px-4 py-2 text-sm font-semibold disabled:opacity-60"
        onClick={() => void refresh()}>Làm mới</button>
    </header>
    <div className="order-tabs" role="group" aria-label="Lọc yêu cầu hoàn hàng">
      {filters.map(filter => <button key={filter.value} type="button" aria-pressed={filter.value === status}
        className={filter.value === status ? 'active' : ''} onClick={() => updateQuery({ status: filter.value })}>{filter.label}</button>)}
    </div>
    <form onSubmit={submitSearch} className="mb-6 flex flex-wrap items-end gap-3">
      <label className="field m-0 min-w-0 flex-1"><span>Tìm theo mã đơn hoặc ID đơn hàng</span>
        <input name="returnSearch" value={searchInput} maxLength={100} onChange={event => setSearchInput(event.target.value)} placeholder="VD: FS-20261021-00001" /></label>
      <button type="submit" className="rounded-md bg-primary px-5 py-3 font-bold text-white hover:bg-primary-dark">Tìm kiếm</button>
    </form>
    {error && <div className="notice error" role="alert"><p>{error}</p>
      <button type="button" className="mt-2 font-bold underline" onClick={() => void refresh()}>Thử lại</button></div>}
    {loading && <p className="py-10 text-center text-muted" role="status">Đang tải yêu cầu hoàn hàng…</p>}
    {!loading && data && <>
      <p className="mb-3 text-sm text-muted"><strong className="text-ink">{data.totalElements}</strong> yêu cầu phù hợp</p>
      {data.content.length === 0 ? <p className="account-card max-w-none">Không có yêu cầu phù hợp với bộ lọc hiện tại.</p>
        : <div className="overflow-x-auto rounded-lg border border-line bg-white">
          <table className="w-full min-w-[850px] text-left text-sm">
            <thead className="bg-panel text-xs uppercase tracking-wide text-muted"><tr>
              <th className="px-4 py-3">Mã đơn hàng</th><th className="px-4 py-3">Tên khách hàng</th>
              <th className="px-4 py-3">Ngày yêu cầu</th><th className="px-4 py-3">Trạng thái</th>
              <th className="px-4 py-3 text-right">Tổng tiền</th><th className="px-4 py-3">Thao tác</th>
            </tr></thead>
            <tbody className="divide-y divide-line">{data.content.map(request => <tr key={request.id} className="hover:bg-canvas">
              <td className="px-4 py-4 font-semibold">{request.orderNumber}</td>
              <td className="px-4 py-4">{request.customerName || 'Chưa có tên tài khoản'}</td>
              <td className="px-4 py-4">{returnDate(request.requestedAt)}</td>
              <td className="px-4 py-4"><ReturnStatusBadge status={request.status} /></td>
              <td className="px-4 py-4 text-right font-semibold">{returnMoney.format(request.totalAmount)}</td>
              <td className="px-4 py-4"><Link className="font-semibold text-primary underline" to={`/admin/returns/${request.id}?${params}`}
                aria-label={`Xem chi tiết hoàn hàng ${request.orderNumber}`}>Xem chi tiết</Link></td>
            </tr>)}</tbody>
          </table>
        </div>}
      <nav className="mt-5 flex flex-wrap items-center justify-between gap-3" aria-label="Phân trang yêu cầu hoàn hàng">
        <span className="text-sm text-muted">Trang {page + 1} / {Math.max(1, data.totalPages)}</span>
        <div className="flex gap-2">
          <button type="button" disabled={page === 0} className="rounded-md border border-line px-4 py-2 disabled:opacity-40"
            onClick={() => updateQuery({ page: page - 1 })}>Trang trước</button>
          <button type="button" disabled={data.last || data.content.length === 0} className="rounded-md border border-line px-4 py-2 disabled:opacity-40"
            onClick={() => updateQuery({ page: page + 1 })}>Trang sau</button>
        </div>
      </nav>
    </>}
  </section>
}
