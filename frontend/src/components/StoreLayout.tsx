import { type ReactNode, useState, useEffect, useRef, useCallback } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { cartApi } from '../api/commerce';
import { useAuth } from '../auth/auth-context';
import { getErrorMessage } from '../utils/errors.js';
import { guestCartCount, onCartChanged } from '../utils/guestCart';
import { CartDrawer } from './CartDrawer';

/* ── Nội dung announcement bar ────────────────────────────── */
const MESSAGES = [
  'Miễn phí vận chuyển cho đơn hàng từ 500.000đ',
  'Đổi trả trong 30 ngày — không cần lý do',
  'Hàng chính hãng 100% · Cam kết chất lượng',
  'Giao hàng nhanh 2–3 ngày toàn quốc',
];

/* ── Hook đơn giản cho crossfade announcement ─────────────── */
function useAnnouncementRotation(messages: string[], intervalMs = 4500) {
  const [activeIdx, setActiveIdx] = useState(0);
  const [outIdx, setOutIdx] = useState<number | null>(null);

  useEffect(() => {
    const id = setInterval(() => {
      setActiveIdx(prev => {
        const next = (prev + 1) % messages.length;
        setOutIdx(prev);
        return next;
      });
    }, intervalMs);
    return () => clearInterval(id);
  }, [messages.length, intervalMs]);

  // Xoá outIdx sau khi animation out xong (~400ms)
  useEffect(() => {
    if (outIdx === null) return;
    const t = setTimeout(() => setOutIdx(null), 450);
    return () => clearTimeout(t);
  }, [outIdx]);

  return { activeIdx, outIdx };
}

/* ── Newsletter form trong footer ─────────────────────────── */
function NewsletterForm() {
  const [done, setDone] = useState(false);
  const wrapRef = useRef<HTMLDivElement>(null);

  function submit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setDone(true);
  }

  return (
    <div className="relative min-h-[80px]">
      <div
        ref={wrapRef}
        className={`newsletter-form-wrap flex flex-col gap-3 sm:flex-row ${done ? 'newsletter--success' : ''}`}
      >
        <form onSubmit={submit} className="flex w-full max-w-sm border border-line bg-white">
          <label className="sr-only" htmlFor="newsletter-email">Email</label>
          <input
            id="newsletter-email"
            type="email"
            name="email"
            required
            placeholder="Địa chỉ email của bạn"
            className="min-w-0 flex-1 border-0 bg-transparent px-4 py-3 text-sm outline-none"
          />
          <button
            type="submit"
            className="bg-primary px-5 py-3 text-xs font-bold uppercase tracking-widest text-white transition-colors hover:bg-primary-dark"
          >
            Đăng ký
          </button>
        </form>
      </div>
      <p className={`newsletter-success-msg ${done ? 'newsletter--success' : ''}`}>
        Cảm ơn bạn đã đăng ký! 🌿
      </p>
    </div>
  );
}

/* ── Main component ───────────────────────────────────────── */
export function StoreLayout({ children }: { children: ReactNode }) {
  const auth = useAuth();
  const isAdmin = auth.roles.includes('ROLE_ADMIN');
  const [cartOpen, setCartOpen] = useState(false);
  const [cartCount, setCartCount] = useState(0);
  const { activeIdx, outIdx } = useAnnouncementRotation(MESSAGES);

  const refreshCartCount = useCallback(async () => {
    if (!auth.authenticated) {
      setCartCount(guestCartCount());
      return;
    }
    try {
      const cart = await cartApi.get();
      setCartCount(cart.items.reduce((total, item) => total + item.quantity, 0));
    } catch (cause) {
      if (import.meta.env.DEV) console.warn(getErrorMessage(cause));
    }
  }, [auth.authenticated]);

  useEffect(() => {
    void refreshCartCount();
    return onCartChanged(() => { void refreshCartCount(); });
  }, [refreshCartCount]);

  return (
    <div className="min-h-screen">
      {/* ── Announcement bar — crossfade messages ───────────── */}
      <div
        className="announcement-bar"
        role="status"
        aria-live="polite"
        aria-label="Thông báo"
      >
        {MESSAGES.map((msg, i) => (
          <span
            key={i}
            className={[
              'announcement-msg',
              i === activeIdx ? 'msg--active' : '',
              i === outIdx    ? 'msg--out'    : '',
            ].join(' ')}
          >
            {msg}
          </span>
        ))}
      </div>

      {/* ── Header ─────────────────────────────────────────── */}
      <header className="sticky top-0 z-30 border-b border-line bg-canvas/95 backdrop-blur">
        <div className="mx-auto flex max-w-7xl items-center gap-6 px-4 py-4 lg:px-6">
          <Link
            className="font-display text-xl font-bold tracking-tight text-primary no-underline"
            to="/"
          >
            HCL FASHION
          </Link>

          <nav
            className="hidden items-center gap-6 text-sm font-semibold md:flex"
            aria-label="Điều hướng chính"
          >
            <NavLink to="/?gender=MALE">Nam</NavLink>
            <NavLink to="/?gender=FEMALE">Nữ</NavLink>
            <NavLink to="/">Sản phẩm</NavLink>
          </nav>

          <div className="ml-auto flex items-center gap-4 text-sm">
            <Link to="/">Tìm kiếm</Link>

            {isAdmin && (
              <Link
                to="/admin/catalog"
                className="rounded border border-primary px-2.5 py-1 text-xs font-bold text-primary no-underline transition-colors hover:bg-primary hover:text-white"
              >
                Quản trị
              </Link>
            )}

            {auth.authenticated ? (
              <><Link to="/wishlist">Yêu thích</Link><Link to="/account/profile">Tài khoản</Link></>
            ) : (
              <Link to="/login">Đăng nhập</Link>
            )}

            {/* Nút giỏ hàng */}
            <button
              onClick={() => setCartOpen(true)}
              className="flex items-center gap-1.5 border-0 bg-transparent p-0 text-sm font-semibold text-ink"
              aria-label="Mở giỏ hàng"
            >
              Giỏ hàng
              <span className="cart-badge">{cartCount}</span>
            </button>
          </div>
        </div>
      </header>

      {/* ── Nội dung trang ─────────────────────────────────── */}
      {children}

      {/* ── Footer ─────────────────────────────────────────── */}
      <footer className="mt-20 border-t border-line bg-panel">
        {/* Newsletter section */}
        <section className="reveal-item border-b border-line">
          <div className="mx-auto max-w-7xl px-5 py-14">
            <div className="grid gap-8 md:grid-cols-[1fr_auto] md:items-center">
              <div>
                <p className="eyebrow">Nhận ưu đãi riêng</p>
                <h2 className="mt-2 text-2xl font-bold">Đăng ký nhận thông tin mới nhất</h2>
                <p className="mt-2 text-sm text-muted">
                  Bộ sưu tập mới, khuyến mãi độc quyền và mẹo phối đồ — giao thẳng đến hộp thư của bạn.
                </p>
              </div>
              <NewsletterForm />
            </div>
          </div>
        </section>

        {/* Footer links */}
        <div className="mx-auto grid max-w-7xl gap-8 px-5 py-12 md:grid-cols-3">
          <div>
            <p className="font-display text-lg font-bold text-primary">HCL FASHION</p>
            <p className="mt-3 max-w-sm text-sm leading-6 text-muted">
              Thời trang được tuyển chọn cho nhịp sống Việt Nam hiện đại.
            </p>
          </div>
          <div>
            <p className="font-semibold">Hỗ trợ khách hàng</p>
            <p className="mt-3 text-sm leading-7 text-muted">
              Hướng dẫn mua hàng<br />
              Chính sách đổi trả<br />
              Bảo mật thông tin
            </p>
          </div>
          <div>
            <p className="font-semibold">Liên hệ</p>
            <p className="mt-3 text-sm leading-7 text-muted">
              Hỗ trợ trong giờ hành chính<br />
              Email: support@hclshop.vn
            </p>
          </div>
        </div>

        <div className="border-t border-line px-5 py-4 text-center text-xs text-muted">
          © 2026 HCL Fashion. Bảo lưu mọi quyền.
        </div>
      </footer>

      {/* ── Cart Drawer ────────────────────────────────────── */}
      <CartDrawer open={cartOpen} onClose={() => setCartOpen(false)}>
        {cartCount > 0 ? <div className="cart-drawer__empty"><p>Bạn có <strong>{cartCount}</strong> sản phẩm trong giỏ.</p><Link to="/cart" onClick={() => setCartOpen(false)} className="cart-drawer__shop-link">Xem và chỉnh sửa giỏ hàng →</Link></div> : <div className="cart-drawer__empty"><p>Giỏ hàng của bạn đang trống.</p><Link to="/" onClick={() => setCartOpen(false)} className="cart-drawer__shop-link">Khám phá sản phẩm →</Link></div>}
      </CartDrawer>
    </div>
  );
}
