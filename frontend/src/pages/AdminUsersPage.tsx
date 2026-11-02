import { useCallback, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { getAdminUsers } from '../api/adminUser'
import { useAuth } from '../auth/auth-context'
import { UserStatusBadge } from '../components/UserStatusBadge'
import { useReturnResource } from '../hooks/useReturnResource'
import { returnDate } from '../utils/returnLabels'

export function AdminUsersPage() {
  const { userId } = useAuth()
  const [params, setParams] = useSearchParams()
  return <UserList key={`${userId}:${params}`} params={params} setParams={setParams} />
}
function UserList({ params, setParams }: { params: URLSearchParams; setParams: (params: URLSearchParams) => void }) {
  const search = (params.get('search') ?? '').slice(0, 150), role = params.get('role') ?? '', status = params.get('status') ?? ''
  const from = params.get('from') ?? '', to = params.get('to') ?? '', verified = params.get('verified') ?? ''
  const rawPage = Number(params.get('page') ?? 0), page = Number.isSafeInteger(rawPage) && rawPage >= 0 ? rawPage : 0
  const [draft, setDraft] = useState(search)
  const load = useCallback(() => getAdminUsers({ search, role, status, verified, from, to, page, size: 20 }), [search, role, status, verified, from, to, page])
  const { data, loading, error, refresh } = useReturnResource(load)
  function update(key: string, value: string) { const next = new URLSearchParams(params); next.set(key, value); if (key !== 'page') next.set('page', '0'); setParams(next) }
  function submit(event: FormEvent) { event.preventDefault(); update('search', draft.trim()) }
  return <section className="mx-auto max-w-7xl px-5 py-8">
    <header className="mb-6 flex flex-wrap items-center justify-between gap-4"><h1 className="text-3xl font-bold">Người dùng</h1><button className="rounded-md border border-line px-4 py-2 disabled:opacity-50" disabled={loading} onClick={() => void refresh()}>Làm mới</button></header>
    <form onSubmit={submit} className="mb-5 flex flex-wrap items-end gap-3">
      <label className="field m-0 flex-1"><span>Tìm theo tên hoặc email</span><input maxLength={150} value={draft} onChange={event => setDraft(event.target.value)} /></label>
      <button className="rounded-md bg-primary px-5 py-3 font-bold text-white" type="submit">Tìm kiếm</button>
    </form>
    <div className="mb-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
      <label className="field m-0"><span>Vai trò</span><select value={role} onChange={event => update('role', event.target.value)}><option value="">Tất cả</option><option value="ROLE_CUSTOMER">Khách hàng</option><option value="ROLE_ADMIN">Admin</option></select></label>
      <label className="field m-0"><span>Trạng thái</span><select value={status} onChange={event => update('status', event.target.value)}><option value="">Tất cả</option><option value="ACTIVE">Hoạt động</option><option value="INACTIVE">Chưa kích hoạt</option><option value="BANNED">Đã khóa</option></select></label>
      <label className="field m-0"><span>Xác minh email</span><select value={verified} onChange={event => update('verified', event.target.value)}><option value="">Tất cả</option><option value="true">Đã xác minh</option><option value="false">Chưa xác minh</option></select></label>
      <label className="field m-0"><span>Đăng ký từ (UTC)</span><input type="date" value={from} max={to || undefined} onChange={event => update('from', event.target.value)} /></label>
      <label className="field m-0"><span>Đến ngày (UTC)</span><input type="date" value={to} min={from || undefined} onChange={event => update('to', event.target.value)} /></label>
    </div>
    {loading && <p role="status">Đang tải người dùng…</p>}
    {error && <div role="alert" className="notice error">{error} <button className="underline" onClick={() => void refresh()}>Thử lại</button></div>}
    {data && <>
      <p className="mb-3 text-sm text-muted">{data.totalElements} người dùng phù hợp</p>
      {!data.content.length ? <p className="account-card max-w-none">Không có người dùng phù hợp.</p> : <div className="overflow-x-auto rounded-lg border border-line bg-white"><table className="w-full min-w-[850px] text-left text-sm">
        <thead className="bg-panel text-muted"><tr><th className="p-4">Tài khoản</th><th className="p-4">Vai trò</th><th className="p-4">Trạng thái</th><th className="p-4">Email</th><th className="p-4">Đăng ký</th><th className="p-4">Thao tác</th></tr></thead>
        <tbody className="divide-y divide-line">{data.content.map(user => <tr key={user.id}><td className="p-4"><div className="flex items-center gap-3">{user.avatarUrl && <img src={user.avatarUrl} alt="" className="h-10 w-10 rounded-full object-cover" />}<div><strong>{user.fullName}</strong><p className="text-muted">{user.email}</p></div></div></td><td className="p-4">{user.roles.map(r => r === 'ROLE_ADMIN' ? 'Admin' : 'Khách hàng').join(', ')}</td><td className="p-4"><UserStatusBadge status={user.status} /></td><td className="p-4">{user.emailVerified ? 'Đã xác minh' : 'Chưa xác minh'}</td><td className="p-4">{returnDate(user.createdAt)}</td><td className="p-4"><Link className="font-semibold text-primary underline" to={`/admin/users/${user.id}?${params}`}>Xem chi tiết<span className="sr-only"> {user.fullName}</span></Link></td></tr>)}</tbody>
      </table></div>}
      <nav className="mt-5 flex items-center justify-between gap-3" aria-label="Phân trang người dùng"><span>Trang {page + 1}/{Math.max(1, data.totalPages)}</span><div className="flex gap-2"><button disabled={page === 0} className="rounded-md border border-line px-4 py-2 disabled:opacity-40" onClick={() => update('page', String(page - 1))}>Trang trước</button><button disabled={data.last || !data.content.length} className="rounded-md border border-line px-4 py-2 disabled:opacity-40" onClick={() => update('page', String(page + 1))}>Trang sau</button></div></nav>
    </>}
  </section>
}
