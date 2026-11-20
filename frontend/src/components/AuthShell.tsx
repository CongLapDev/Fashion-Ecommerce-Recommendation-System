import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { BrandLogo } from './BrandLogo'
export function AuthShell({ eyebrow, title, children, footer, campaign = false }: {
  eyebrow: string; title: string; children: ReactNode; footer?: ReactNode; campaign?: boolean
}) {
  return <main className={`auth-shell${campaign ? ' auth-shell--campaign' : ''}`}>
    <section className={`brand-panel${campaign ? ' brand-panel--campaign' : ''}`}>
      {campaign ? <>
        <img
          className="auth-campaign-image"
          src="/generated/login-fashion-couple.webp"
          alt="Hai người mẫu nam nữ mặc áo polo trắng trong không gian studio sáng"
          width={1086}
          height={1448}
          fetchPriority="high"
        />
        <div className="auth-campaign-heading">
          <Link className="auth-campaign-logo" to="/" aria-label="HCL Fashion — Trang chủ"><BrandLogo /></Link>
          <h2>Mặc đẹp mỗi ngày,<br />bắt đầu từ đây.</h2>
        </div>
      </> : <>
        <Link className="wordmark" to="/"><BrandLogo /></Link>
        <div>
          <p className="kicker">Tủ đồ được tuyển chọn</p>
          <h2>Phong cách đẹp bắt đầu từ một trải nghiệm đáng tin.</h2>
          <p>Quản lý tài khoản, địa chỉ và bảo mật trong cùng một nơi.</p>
        </div>
        <small>Thời trang có chủ đích, dịch vụ có trách nhiệm.</small>
      </>}
    </section>
    <section className="form-panel">
      <div className="form-card">
        <p className="eyebrow">{eyebrow}</p><h1>{title}</h1>
        {children}
        {footer && <div className="form-footer">{footer}</div>}
      </div>
    </section>
  </main>
}
