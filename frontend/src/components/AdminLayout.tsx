import { useEffect, useRef, type ReactNode } from 'react'
import { Link, NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/auth-context'
import { usePendingReturnsCount } from '../hooks/usePendingReturnsCount'

/**
 * Layout riêng cho khu vực /admin/*.
 * Không dùng chung Header/Footer của StoreLayout.
 * Cấu trúc: topbar cố định + sidebar trái + main content.
 */
export function AdminLayout({ children }: { children: ReactNode }) {
  const auth = useAuth()
  const navigate = useNavigate()
  const pending = usePendingReturnsCount()
  const layout = useRef<HTMLDivElement>(null), topbar = useRef<HTMLElement>(null)
  useEffect(() => {
    const header = topbar.current
    if (!header) return
    const measure = () => layout.current?.style.setProperty('--admin-topbar-height', `${header.getBoundingClientRect().height}px`)
    measure()
    if (typeof ResizeObserver === 'undefined') return
    const observer = new ResizeObserver(measure); observer.observe(header)
    return () => observer.disconnect()
  }, [])
  const badge = <span className="ml-2 inline-flex min-w-6 justify-center rounded-full bg-primary-soft px-2 py-0.5 text-xs font-bold text-primary"
    aria-label={pending.count === null ? 'Chưa tải được số yêu cầu chờ xử lý' : `${pending.count} yêu cầu chờ xử lý`}>
    {pending.count ?? '…'}{pending.error && ' !'}</span>

  return (
    <div ref={layout} className="admin-layout">
      {/* ── Topbar ────────────────────────────────────────────── */}
      <header ref={topbar} className="admin-topbar">
        <Link className="admin-wordmark" to="/admin">
          HCL Fashion <span>· Quản trị</span>
        </Link>
        <div className="admin-topbar-actions">
          <Link to="/admin/returns" className="admin-topbar-link">Hoàn hàng{badge}</Link>
          {pending.error && <button type="button" className="admin-topbar-link" onClick={pending.refresh}
            title="Chưa cập nhật được số yêu cầu. Số đang hiển thị có thể đã cũ.">Thử lại số đếm</button>}
          <Link to="/" className="admin-topbar-link">Xem cửa hàng</Link>
          <button
            className="admin-topbar-link"
            onClick={async () => { await auth.logout(); navigate('/login') }}
          >
            Đăng xuất
          </button>
        </div>
      </header>

      <div className="admin-body">
        {/* ── Sidebar ───────────────────────────────────────────── */}
        <aside className="admin-sidebar">
          <nav aria-label="Quản trị">
            <div className="admin-nav-group">
              <NavLink to="/admin" end className={({ isActive }) => isActive ? 'admin-nav-link active' : 'admin-nav-link'}>Tổng quan</NavLink>
              <NavLink to="/admin/recommendations" className={({ isActive }) => isActive ? 'admin-nav-link active' : 'admin-nav-link'}>Hiệu quả gợi ý</NavLink>
              <NavLink to="/admin/users" className={({ isActive }) => isActive ? 'admin-nav-link active' : 'admin-nav-link'}>Người dùng</NavLink>
            </div>
            <div className="admin-nav-group" role="group" aria-labelledby="admin-catalog-label">
              <p id="admin-catalog-label" className="admin-nav-label">Danh mục</p>
              <NavLink to="/admin/inventory" className={({ isActive }) => isActive ? 'admin-nav-link active' : 'admin-nav-link'}>
                Tồn kho
              </NavLink>
              <NavLink to="/admin/catalog" className={({ isActive }) => isActive ? 'admin-nav-link active' : 'admin-nav-link'}>
                Sản phẩm
              </NavLink>
            </div>
            <div className="admin-nav-group" role="group" aria-labelledby="admin-commerce-label">
              <p id="admin-commerce-label" className="admin-nav-label">Thương mại</p>
              <NavLink to="/admin/coupons" className={({ isActive }) => isActive ? 'admin-nav-link active' : 'admin-nav-link'}>
                Mã giảm giá
              </NavLink>
              <NavLink to="/admin/orders" className={({ isActive }) => isActive ? 'admin-nav-link active' : 'admin-nav-link'}>
                Đơn hàng
              </NavLink>
              <NavLink to="/admin/returns" className={({ isActive }) => `admin-nav-link flex items-center justify-between gap-2${isActive ? ' active' : ''}`}>
                <span>Yêu cầu hoàn hàng</span>{badge}
              </NavLink>
              <NavLink to="/admin/reviews" className={({ isActive }) => isActive ? 'admin-nav-link active' : 'admin-nav-link'}>
                Đánh giá
              </NavLink>
            </div>
          </nav>
        </aside>

        {/* ── Main content ──────────────────────────────────────── */}
        <main className="admin-main">
          {children}
        </main>
      </div>
    </div>
  )
}
