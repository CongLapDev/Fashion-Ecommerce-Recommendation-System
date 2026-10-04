import type { ReactNode } from 'react'
import { NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/auth-context'

export function AccountShell({ title, children }: { title: string; children: ReactNode }) {
  const auth = useAuth()
  const navigate = useNavigate()
  const isAdmin = auth.roles.includes('ROLE_ADMIN')

  return (
    <main className="account-shell">
      <aside>
        <a className="wordmark" href="/">HCL Fashion</a>

        {/* ── Nav tài khoản (Customer + Admin) ────────────────── */}
        <nav aria-label="Tài khoản">
          <NavLink to="/account/profile">Hồ sơ</NavLink>
          <NavLink to="/account/addresses">Địa chỉ</NavLink>
          <NavLink to="/account/password">Mật khẩu</NavLink>
          <NavLink to="/account/orders">Đơn hàng</NavLink>
        </nav>

        {/* ── Section quản trị — chỉ hiện với ROLE_ADMIN ──────── */}
        {isAdmin && (
          <div className="admin-nav-section">
            <p className="admin-nav-label">Quản trị</p>
            <nav aria-label="Quản trị">
              <NavLink to="/admin/catalog">Sản phẩm</NavLink>
            </nav>
          </div>
        )}

        <button
          className="quiet"
          onClick={async () => { await auth.logout(); navigate('/login') }}
        >
          Đăng xuất
        </button>
      </aside>

      <section className="account-content">
        <p className="eyebrow">Tài khoản của tôi</p>
        <h1>{title}</h1>
        {children}
      </section>
    </main>
  )
}
