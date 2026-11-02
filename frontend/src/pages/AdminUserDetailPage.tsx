import { useCallback } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { getAdminUser } from '../api/adminUser'
import { useAuth } from '../auth/auth-context'
import { UserStatusBadge } from '../components/UserStatusBadge'
import { userStatusLabels } from '../utils/userLabels'
import { UserStatusDialog } from '../components/UserStatusDialog'
import { useAdminUserActions } from '../hooks/useAdminUserActions'
import { useReturnResource } from '../hooks/useReturnResource'
import { returnDate, returnMoney } from '../utils/returnLabels'
import { statusLabel } from '../utils/orderLabels'

export function AdminUserDetailPage() {
  const { id = '' } = useParams(), { userId } = useAuth()
  return <UserDetail key={`${userId}:${id}`} id={id} actorId={userId} />
}
function UserDetail({ id, actorId }: { id: string; actorId: string | null }) {
  const [params] = useSearchParams()
  const load = useCallback(() => getAdminUser(id), [id])
  const { data, loading, error, refresh } = useReturnResource(load)
  const action = useAdminUserActions(id, data, refresh)
  const blocked = action.busy || action.computing || loading
  return <section className="mx-auto max-w-6xl px-5 py-8">
    <Link className="text-primary underline" to={`/admin/users?${params}`}>← Danh sách người dùng</Link>
    <header className="my-6 flex flex-wrap items-center justify-between gap-4"><h1 className="text-3xl font-bold">Chi tiết người dùng</h1><button disabled={blocked} className="rounded-md border border-line px-4 py-2 disabled:opacity-50" onClick={() => void refresh()}>Làm mới</button></header>
    {loading && <p role="status">Đang tải người dùng…</p>}
    {error && <div role="alert" className="notice error">{error} <button className="underline" onClick={() => void refresh()}>Thử lại</button></div>}
    {action.error && !action.dialog && <p role="alert" className="notice error">{action.error}</p>}
    {action.notice && <p role="status" className="notice">{action.notice}</p>}
    {data && <div className="space-y-5">
      <section className="account-card max-w-none"><div className="flex items-center gap-4">{data.user.avatarUrl && <img src={data.user.avatarUrl} alt="" className="h-16 w-16 rounded-full object-cover" />}<div><h2 className="text-xl font-bold">{data.user.fullName}</h2><p className="break-all text-muted">{data.user.email}</p></div></div>
        <div className="mt-4"><UserStatusBadge status={data.user.status} /></div>
        <dl className="mt-4 grid gap-4 text-sm sm:grid-cols-2"><div><dt>Vai trò</dt><dd>{data.user.roles.map(r => r === 'ROLE_ADMIN' ? 'Admin' : 'Khách hàng').join(', ')}</dd></div><div><dt>Xác minh email</dt><dd>{data.user.emailVerified ? 'Đã xác minh' : 'Chưa xác minh'}</dd></div><div><dt>Ngày đăng ký</dt><dd>{returnDate(data.user.createdAt)}</dd></div><div><dt>Điện thoại</dt><dd>{data.phone || 'Chưa có'}</dd></div><div><dt>Phiên bản bảo mật</dt><dd>{data.user.securityVersion}</dd></div></dl>
        {id === actorId ? <p className="mt-4 text-sm text-muted">Bạn không thể tự khóa tài khoản đang sử dụng.</p> : <button disabled={blocked} className="mt-5 rounded-md border border-accent px-4 py-2 font-semibold text-accent disabled:opacity-50" onClick={() => action.setDialog(true)}>{data.user.status === 'BANNED' ? 'Mở khóa tài khoản' : 'Khóa tài khoản'}</button>}
      </section>
      <section className="account-card max-w-none"><h2 className="text-xl font-bold">Hồ sơ gợi ý (Tầng 1)</h2><dl className="mt-4 grid gap-4 text-sm sm:grid-cols-2"><div><dt>Tính gần nhất</dt><dd>{data.recommendation.lastComputedAt ? returnDate(data.recommendation.lastComputedAt) : 'Chưa có hồ sơ gợi ý'}</dd></div><div><dt>Số ứng viên đang lưu</dt><dd>{data.recommendation.candidateCount ?? 'Chưa đọc được bộ nhớ đệm'}</dd></div></dl>
        {!data.recommendation.cacheAvailable && <p role="alert" className="notice error">Bộ nhớ đệm gợi ý đang gián đoạn; số ứng viên chưa xác định.</p>}
        <button disabled={blocked} className="mt-5 rounded-md bg-primary px-4 py-2 font-semibold text-white disabled:opacity-50" onClick={() => void action.run('compute')}>{action.computing ? 'Đang tính gợi ý…' : 'Tính lại gợi ý'}</button>
      </section>
      <section className="account-card max-w-none"><h2 className="text-xl font-bold">Đơn hàng</h2><p className="mt-3 text-sm">Tổng {data.orders.totalOrders} · Đã giao {data.orders.deliveredOrders} · Đã trả {data.orders.returnedOrders}</p><p className="mt-2 text-sm">Giá trị đơn đã giao và thanh toán, chưa trả: {returnMoney.format(data.orders.deliveredPaidAmount)}</p>
        {!data.orders.recentOrders.length ? <p className="mt-4 text-muted">Chưa có đơn hàng.</p> : <div className="mt-4 overflow-x-auto"><table className="w-full min-w-[600px] text-left text-sm"><thead className="bg-panel"><tr><th className="p-3">Đơn gần đây</th><th className="p-3">Trạng thái</th><th className="p-3">Tổng tiền</th><th className="p-3">Ngày đặt</th></tr></thead><tbody>{data.orders.recentOrders.map(order => <tr key={order.id} className="border-b border-line"><td className="p-3"><Link className="text-primary underline" to={`/admin/orders?search=${encodeURIComponent(order.orderNumber)}`}>{order.orderNumber}</Link></td><td className="p-3">{statusLabel(order.status)}</td><td className="p-3">{returnMoney.format(order.totalAmount)}</td><td className="p-3">{returnDate(order.orderedAt)}</td></tr>)}</tbody></table></div>}
      </section>
      <section className="account-card max-w-none"><h2 className="text-xl font-bold">Lịch sử khóa và mở khóa</h2>{!data.statusHistory.length ? <p className="mt-3 text-muted">Chưa có quyết định.</p> : <ol className="mt-4 space-y-4">{data.statusHistory.map((item, index) => <li key={`${item.createdAt}:${index}`} className="border-l-2 border-line pl-4"><p className="font-semibold">{userStatusLabels[item.previousStatus]} → {userStatusLabels[item.status]}</p><p className="whitespace-pre-wrap break-words">{item.reason}</p><p className="mt-1 break-all text-xs text-muted">{returnDate(item.createdAt)} · Admin {item.adminId || 'không còn tồn tại'}</p></li>)}</ol>}</section>
    </div>}
    {action.dialog && data && <UserStatusDialog banned={data.user.status === 'BANNED'} busy={action.busy} error={action.error} onClose={() => { if (!action.busy) action.setDialog(false) }} onSubmit={reason => void action.run('status', reason)} />}
  </section>
}
