import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { adminCatalogApi } from '../api/catalog'
import { ApiError } from '../api/client'
import { adminCouponApi } from '../api/promotion'
import { CouponForm } from '../components/CouponForm'
import type { Category, Page } from '../types/catalog'
import type { Coupon, CouponInput } from '../types/promotion'
import { getErrorMessage } from '../utils/errors.js'

const pageSize = 20
const controlClass = 'rounded-md border border-line bg-white px-3 py-2 text-sm disabled:opacity-40'
const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 })
const dateTime = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

function status(coupon: Coupon) {
  const now = Date.now()
  if (!coupon.active) return ['Đã tắt', 'bg-slate-100 text-slate-700']
  if (now < new Date(coupon.startsAt).getTime()) return ['Sắp diễn ra', 'bg-blue-100 text-blue-800']
  if (now >= new Date(coupon.expiresAt).getTime()) return ['Hết hạn', 'bg-red-100 text-red-800']
  if (coupon.maxUses != null && coupon.usedCount >= coupon.maxUses) return ['Hết lượt', 'bg-amber-100 text-amber-800']
  return ['Đang chạy', 'bg-emerald-100 text-emerald-800']
}

export function AdminCouponsPage() {
  const [couponPage, setCouponPage] = useState<Page<Coupon> | null>(null)
  const [categories, setCategories] = useState<Category[]>([])
  const [page, setPage] = useState(0)
  const [searchInput, setSearchInput] = useState('')
  const [query, setQuery] = useState('')
  const [activeOnly, setActiveOnly] = useState(false)
  const [editing, setEditing] = useState<Coupon | null>(null)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [formError, setFormError] = useState('')
  const [notice, setNotice] = useState('')

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [coupons, categoryList] = await Promise.all([
        adminCouponApi.list({ page, size: pageSize, q: query || undefined, active: activeOnly || undefined }),
        adminCatalogApi.categories(),
      ])
      setCouponPage(coupons)
      setCategories(categoryList)
    } catch (cause) {
      setError(getErrorMessage(cause))
    } finally {
      setLoading(false)
    }
  }, [activeOnly, page, query])

  useEffect(() => { void load() }, [load])

  function search(event: FormEvent) {
    event.preventDefault()
    setPage(0)
    setQuery(searchInput.trim())
  }

  async function save(value: CouponInput) {
    setSaving(true)
    setFormError('')
    setNotice('')
    try {
      const saved = await adminCouponApi.save(value, editing?.id)
      setEditing(null)
      setNotice(`Đã lưu coupon ${saved.code}.`)
      await load()
    } catch (cause) {
      setFormError(getErrorMessage(cause))
      if (cause instanceof ApiError && cause.code === 'COUPON_VERSION_CONFLICT') await load()
    } finally {
      setSaving(false)
    }
  }

  async function remove(coupon: Coupon) {
    if (!window.confirm(`Xóa coupon ${coupon.code}? Thao tác này không thể hoàn tác.`)) return
    setError('')
    setNotice('')
    try {
      await adminCouponApi.delete(coupon.id)
      if (editing?.id === coupon.id) setEditing(null)
      setNotice(`Đã xóa coupon ${coupon.code}.`)
      await load()
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  const items = couponPage?.content ?? []

  return (
    <section className="mx-auto max-w-7xl px-5 py-8">
      <header className="mb-7 flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-bold uppercase tracking-[.18em] text-accent">Thương mại</p>
          <h1 className="mt-2 font-display text-3xl font-bold">Mã giảm giá</h1>
          <p className="mt-2 text-sm text-muted">Quản lý điều kiện, thời hạn, danh mục và giới hạn sử dụng coupon.</p>
        </div>
        <p className="text-sm text-muted"><strong className="text-ink">{couponPage?.totalElements ?? 0}</strong> coupon</p>
      </header>

      {notice && <p className="mb-4 border-l-4 border-primary bg-primary-soft p-3" role="status">{notice}</p>}
      {error && <p className="mb-4 border-l-4 border-accent bg-red-50 p-3 text-red-900" role="alert">{error}</p>}

      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_380px]">
        <div className="min-w-0">
          <form className="mb-5 flex flex-wrap items-end gap-3 rounded-lg border border-line bg-panel p-4" onSubmit={search}>
            <label className="min-w-56 flex-1 text-sm font-semibold">Mã coupon
              <input className={`${controlClass} mt-1 w-full`} type="search" value={searchInput}
                onChange={event => setSearchInput(event.target.value)} placeholder="Ví dụ: SAVE10" />
            </label>
            <button className="rounded-md bg-primary px-4 py-2 font-semibold text-white" type="submit">Tìm kiếm</button>
            <label className={`${controlClass} flex items-center gap-2`}>
              <input type="checkbox" checked={activeOnly} onChange={event => { setPage(0); setActiveOnly(event.target.checked) }} />
              Đang bật
            </label>
          </form>

          {loading ? (
            <div className="rounded-lg border border-line bg-white p-10 text-center text-muted" role="status">Đang tải coupon…</div>
          ) : items.length === 0 ? (
            <div className="rounded-lg border border-dashed border-line bg-white p-10 text-center">
              <h2 className="font-semibold">Chưa có coupon phù hợp</h2>
              <p className="mt-1 text-sm text-muted">Tạo coupon mới hoặc thay đổi bộ lọc.</p>
            </div>
          ) : (
            <div className="overflow-x-auto rounded-lg border border-line bg-white">
              <table className="w-full min-w-[900px] border-collapse text-left text-sm">
                <thead className="bg-panel text-xs uppercase tracking-wide text-muted">
                  <tr><th className="px-4 py-3">Mã</th><th className="px-4 py-3">Mức giảm</th>
                    <th className="px-4 py-3">Hiệu lực</th><th className="px-4 py-3">Lượt dùng</th>
                    <th className="px-4 py-3">Trạng thái</th><th className="px-4 py-3"><span className="sr-only">Thao tác</span></th></tr>
                </thead>
                <tbody>{items.map(coupon => {
                  const [label, style] = status(coupon)
                  return (
                    <tr className="border-t border-line" key={coupon.id}>
                      <td className="px-4 py-3 font-mono font-bold">{coupon.code}</td>
                      <td className="px-4 py-3">{coupon.type === 'PERCENTAGE' ? `${coupon.value}%` : money.format(coupon.value)}
                        <span className="block text-xs text-muted">Đơn từ {money.format(coupon.minOrderAmount)}</span></td>
                      <td className="px-4 py-3 text-xs text-muted">{dateTime.format(new Date(coupon.startsAt))}<br />đến {dateTime.format(new Date(coupon.expiresAt))}</td>
                      <td className="px-4 py-3 tabular-nums">{coupon.usedCount} / {coupon.maxUses ?? '∞'}</td>
                      <td className="px-4 py-3"><span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${style}`}>{label}</span></td>
                      <td className="px-4 py-3 text-right"><div className="flex justify-end gap-3">
                        <button className="font-semibold text-primary underline" onClick={() => { setFormError(''); setEditing(coupon) }}>Sửa</button>
                        <button className="font-semibold text-red-700 underline" onClick={() => void remove(coupon)}>Xóa</button>
                      </div></td>
                    </tr>
                  )
                })}</tbody>
              </table>
            </div>
          )}

          {couponPage && couponPage.totalPages > 1 && <nav className="mt-6 flex items-center justify-center gap-3" aria-label="Phân trang coupon">
            <button className={controlClass} disabled={couponPage.page === 0 || loading} onClick={() => setPage(current => current - 1)}>Trang trước</button>
            <span className="text-sm text-muted">Trang {couponPage.page + 1} / {couponPage.totalPages}</span>
            <button className={controlClass} disabled={couponPage.last || loading} onClick={() => setPage(current => current + 1)}>Trang sau</button>
          </nav>}
        </div>

        <CouponForm key={editing?.id ?? 'new'} coupon={editing} categories={categories} busy={saving}
          serverError={formError} onCancel={() => { setEditing(null); setFormError('') }} onSubmit={save} />
      </div>
    </section>
  )
}
