import { useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/auth-context'
import { BrandLogo } from './BrandLogo'
import { CommerceDialog } from './CommerceDialog'

const GUIDES = {
  shopping: {
    title: 'Hướng dẫn mua hàng',
    steps: [
      'Tìm sản phẩm trong danh mục nam, nữ hoặc dùng ô tìm kiếm.',
      'Xem thông tin sản phẩm, chọn màu sắc, kích thước và số lượng trước khi thêm vào giỏ.',
      'Kiểm tra giỏ hàng, đăng nhập và điền địa chỉ giao hàng khi thanh toán.',
      'Kiểm tra tổng tiền, chọn phương thức thanh toán và xác nhận đặt hàng. Theo dõi trạng thái trong Đơn hàng của tôi.',
    ],
  },
  returns: {
    title: 'Hướng dẫn hoàn hàng',
    steps: [
      'Đăng nhập, vào Đơn hàng của tôi và mở chi tiết đơn cần hỗ trợ.',
      'Kiểm tra mục hoàn hàng của đơn. Hệ thống sẽ hiển thị khả năng gửi yêu cầu và lý do nếu đơn chưa đủ điều kiện.',
      'Khi có thể gửi yêu cầu, điền lý do và xác nhận. Theo dõi kết quả xử lý tại đơn hàng.',
      'Nếu cần trao đổi thêm, gửi email hỗ trợ kèm mã đơn hàng và mô tả vấn đề.',
    ],
  },
} as const

export function StoreFooter() {
  const auth = useAuth()
  const navigate = useNavigate()
  const [guide, setGuide] = useState<keyof typeof GUIDES | null>(null)
  const trigger = useRef<HTMLButtonElement | null>(null)

  function openOrders(event: React.MouseEvent<HTMLButtonElement>) {
    if (auth.requireAuth({ intent: 'account', returnTo: '/account/orders', triggerElement: event.currentTarget })) {
      navigate('/account/orders')
    }
  }

  return <>
    <footer className="store-footer mt-20 border-t border-line bg-panel">
      <div className="store-footer-grid mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div className="store-footer-intro">
          <Link to="/" className="footer-brand inline-flex text-primary no-underline" aria-label="HCL Fashion — Trang chủ"><BrandLogo /></Link>
          <p>Trang phục nam nữ dễ mặc, dễ phối<br className="hidden lg:block" /> cho nhịp sống mỗi ngày.</p>
        </div>

        <nav aria-label="Khám phá sản phẩm" className="store-footer-column">
          <h2>Khám phá</h2>
          <ul>
            <li><Link to="/products?gender=MALE">Thời trang nam</Link></li>
            <li><Link to="/products?gender=FEMALE">Thời trang nữ</Link></li>
            <li><Link to="/products">Tất cả sản phẩm</Link></li>
            <li><Link to="/products?sort=newest">Sản phẩm mới</Link></li>
          </ul>
        </nav>

        <nav aria-label="Hỗ trợ khách hàng" className="store-footer-column">
          <h2>Hỗ trợ khách hàng</h2>
          <ul>
            <li><button type="button" onClick={event => { trigger.current = event.currentTarget; setGuide('shopping') }}>Hướng dẫn mua hàng</button></li>
            <li><button type="button" onClick={event => { trigger.current = event.currentTarget; setGuide('returns') }}>Hướng dẫn hoàn hàng</button></li>
            <li><button type="button" onClick={openOrders}>Theo dõi đơn hàng</button></li>
          </ul>
        </nav>

        <div className="store-footer-column store-footer-contact">
          <h2>Liên hệ</h2>
          <p>Cần hỗ trợ? Hãy gửi lời nhắn<br className="hidden lg:block" /> đến HCL Fashion.</p>
          <a className="store-footer-email" href="mailto:support@hclshop.vn">support@hclshop.vn <span aria-hidden="true">↗</span></a>
          <p className="store-footer-hours">Hỗ trợ trong giờ hành chính</p>
        </div>
      </div>

      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div className="store-footer-bottom">
          <p>© {new Date().getFullYear()} HCL Fashion. Bảo lưu mọi quyền.</p>
          <button type="button" onClick={() => window.scrollTo({ top: 0, behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth' })}>Lên đầu trang <span aria-hidden="true">↑</span></button>
        </div>
      </div>
    </footer>

    {guide && <CommerceDialog titleId="footer-guide-title" trigger={trigger.current} onClose={() => setGuide(null)}>
      <div className="commerce-dialog-body">
        <h2 id="footer-guide-title" className="pr-8 text-2xl font-bold">{GUIDES[guide].title}</h2>
        <ol className="mt-6 list-decimal space-y-4 pl-5 text-sm leading-7 text-muted">
          {GUIDES[guide].steps.map(step => <li key={step} className="pl-2">{step}</li>)}
        </ol>
      </div>
      <div className="commerce-dialog-footer"><button type="button" className="commerce-secondary-button" onClick={() => setGuide(null)}>Đã hiểu</button></div>
    </CommerceDialog>}
  </>
}
