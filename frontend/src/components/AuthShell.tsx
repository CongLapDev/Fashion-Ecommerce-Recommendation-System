import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { BrandLogo } from './BrandLogo'
export function AuthShell({ eyebrow, title, children, footer }: { eyebrow: string; title: string; children: ReactNode; footer?: ReactNode }) {
  return <main className="auth-shell"><section className="brand-panel"><Link className="wordmark" to="/"><BrandLogo /></Link><div><p className="kicker">Tủ đồ được tuyển chọn</p><h2>Phong cách đẹp bắt đầu từ một trải nghiệm đáng tin.</h2><p>Quản lý tài khoản, địa chỉ và bảo mật trong cùng một nơi.</p></div><small>Thời trang có chủ đích, dịch vụ có trách nhiệm.</small></section><section className="form-panel"><div className="form-card"><p className="eyebrow">{eyebrow}</p><h1>{title}</h1>{children}{footer && <div className="form-footer">{footer}</div>}</div></section></main>
}
