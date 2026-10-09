import { type CSSProperties, type ReactNode, useState, useEffect, useRef, useCallback } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { cartApi } from '../api/commerce';
import { useAuth } from '../auth/auth-context';
import { getErrorMessage } from '../utils/errors.js';
import { guestCartCount, onCartChanged } from '../utils/guestCart';
import { onCartFeedback } from '../utils/cartFeedback';
import { CartDrawer } from './CartDrawer';
import { Notice } from './Fields';
import { api } from '../api/client';

/* ── Nội dung announcement bar ────────────────────────────── */
const MESSAGES = [
  'Miễn phí vận chuyển cho đơn hàng từ 500.000đ',
  'Đổi trả trong 30 ngày — không cần lý do',
  'Hàng chính hãng 100% · Cam kết chất lượng',
  'Giao hàng nhanh 2–3 ngày toàn quốc',
];

type CartFlight = {
  id: number;
  imageUrl: string;
  left: number;
  top: number;
  width: number;
  height: number;
  translateX: number;
  translateY: number;
};

type HeaderIconProps = { className?: string };
type HeaderProfile = { email: string; fullName?: string | null; avatarUrl?: string | null };

function SearchIcon({ className }: HeaderIconProps) {
  return <svg className={className} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><circle cx="11" cy="11" r="6.5" /><path d="m16 16 4.25 4.25" /></svg>;
}

function UserIcon({ className }: HeaderIconProps) {
  return <svg className={className} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><circle cx="12" cy="8" r="3.5" /><path d="M5.5 20c.7-3.3 3.1-5.25 6.5-5.25s5.8 1.95 6.5 5.25" /></svg>;
}

function HeartIcon({ className }: HeaderIconProps) {
  return <svg className={className} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8l1.1 1.1L12 21l7.8-7.5 1.1-1.1a5.5 5.5 0 0 0-.1-7.8Z" /></svg>;
}

function BagIcon({ className }: HeaderIconProps) {
  return <svg className={className} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M5.5 8.5h13l1 11h-15l1-11Z" /><path d="M9 9V6.75a3 3 0 0 1 6 0V9" /></svg>;
}

/* ── Hook đơn giản cho crossfade announcement ─────────────── */
function useAnnouncementRotation(messages: string[], intervalMs = 4500) {
  const [activeIdx, setActiveIdx] = useState(0);
  const [transition, setTransition] = useState<'in' | 'out'>('in');

  useEffect(() => {
    let swapTimer = 0;
    const id = setInterval(() => {
      setTransition('out');
      window.clearTimeout(swapTimer);
      swapTimer = window.setTimeout(() => {
        setActiveIdx(prev => (prev + 1) % messages.length);
        setTransition('in');
      }, 400);
    }, intervalMs);
    return () => {
      clearInterval(id);
      window.clearTimeout(swapTimer);
    };
  }, [messages.length, intervalMs]);

  return { activeIdx, transition };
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
  const navigate = useNavigate();
  const isAdmin = auth.roles.includes('ROLE_ADMIN');
  const [searchOpen, setSearchOpen] = useState(false);
  const [cartOpen, setCartOpen] = useState(false);
  const [cartCount, setCartCount] = useState(0);
  const [cartToast, setCartToast] = useState('');
  const [cartFlight, setCartFlight] = useState<CartFlight | null>(null);
  const [headerProfile, setHeaderProfile] = useState<HeaderProfile | null>(null);
  const [headerAvatarFailed, setHeaderAvatarFailed] = useState(false);
  const cartButtonRef = useRef<HTMLButtonElement>(null);
  const cartBadgeRef = useRef<HTMLSpanElement>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);
  const previousCartCount = useRef<number | null>(null);
  const { activeIdx, transition } = useAnnouncementRotation(MESSAGES);

  useEffect(() => {
    if (searchOpen) searchInputRef.current?.focus();
  }, [searchOpen]);

  useEffect(() => {
    if (!auth.authenticated) {
      setHeaderProfile(null);
      setHeaderAvatarFailed(false);
      return;
    }
    let active = true;
    api<HeaderProfile>('/v1/users/me')
      .then(profile => {
        if (!active) return;
        setHeaderProfile(profile);
        setHeaderAvatarFailed(false);
      })
      .catch(cause => {
        if (import.meta.env.DEV) console.warn(getErrorMessage(cause));
      });
    return () => { active = false; };
  }, [auth.authenticated]);

  function submitSearch(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!searchOpen) {
      setSearchOpen(true);
      return;
    }
    const query = String(new FormData(event.currentTarget).get('q') ?? '').trim();
    if (!query) return;
    navigate(`/products?q=${encodeURIComponent(query)}`);
    setSearchOpen(false);
  }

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

  useEffect(() => {
    if (previousCartCount.current === null) {
      previousCartCount.current = cartCount;
      return;
    }
    if (previousCartCount.current === cartCount) return;
    previousCartCount.current = cartCount;
    const badge = cartBadgeRef.current;
    if (!badge) return;
    badge.classList.remove('pop');
    void badge.offsetWidth;
    badge.classList.add('pop');
    const timer = window.setTimeout(() => badge.classList.remove('pop'), 200);
    return () => window.clearTimeout(timer);
  }, [cartCount]);

  useEffect(() => {
    let toastTimer = 0;
    let flightTimer = 0;
    const unsubscribe = onCartFeedback(detail => {
      setCartToast(detail.message);
      window.clearTimeout(toastTimer);
      toastTimer = window.setTimeout(() => setCartToast(''), 1500);

      const source = detail.sourceRect;
      const target = cartButtonRef.current?.getBoundingClientRect();
      const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
      if (!source || !target || !detail.imageUrl || reduceMotion) return;
      const size = 52;
      const left = source.left + source.width / 2 - size / 2;
      const top = source.top + source.height / 2 - size / 2;
      setCartFlight({
        id: Date.now(),
        imageUrl: detail.imageUrl,
        left,
        top,
        width: size,
        height: size,
        translateX: target.left + target.width / 2 - (left + size / 2),
        translateY: target.top + target.height / 2 - (top + size / 2),
      });
      window.clearTimeout(flightTimer);
      flightTimer = window.setTimeout(() => setCartFlight(null), 700);
    });
    return () => {
      unsubscribe();
      window.clearTimeout(toastTimer);
      window.clearTimeout(flightTimer);
    };
  }, []);

  return (
    <div className="min-h-screen">
      {/* ── Announcement bar — crossfade messages ───────────── */}
      <div
        className="announcement-bar"
        role="status"
        aria-live="polite"
        aria-label="Thông báo"
      >
        <span
          key={activeIdx}
          className={`announcement-msg ${transition === 'out' ? 'msg--out' : 'msg--active'}`}
        >
          {MESSAGES[activeIdx]}
        </span>
      </div>

      {/* ── Header ─────────────────────────────────────────── */}
      <header className="sticky top-0 z-30 border-b border-line bg-canvas/95 backdrop-blur">
        <div className={`store-header__inner mx-auto flex max-w-7xl items-center gap-3 px-4 py-3 md:gap-6 lg:px-6 ${searchOpen ? 'store-header__inner--searching' : ''}`}>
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
            <NavLink to="/products?gender=MALE">Nam</NavLink>
            <NavLink to="/products?gender=FEMALE">Nữ</NavLink>
            <NavLink to="/products">Sản phẩm</NavLink>
          </nav>

          <div className="header-actions ml-auto flex items-center gap-1 text-sm sm:gap-2">
            <form
              className={`header-search ${searchOpen ? 'header-search--open' : ''}`}
              role="search"
              onSubmit={submitSearch}
              onKeyDown={event => {
                if (event.key === 'Escape') {
                  setSearchOpen(false);
                  (event.currentTarget.querySelector('button') as HTMLButtonElement | null)?.focus();
                }
              }}
            >
              <label className="sr-only" htmlFor="header-search">Tìm kiếm sản phẩm</label>
              <input
                ref={searchInputRef}
                id="header-search"
                name="q"
                type="search"
                placeholder="Tìm sản phẩm..."
                tabIndex={searchOpen ? 0 : -1}
                aria-hidden={!searchOpen}
              />
              {searchOpen && (
                <button
                  type="button"
                  className="px-2 text-xs text-muted hover:text-ink transition-colors"
                  aria-label="Đóng tìm kiếm"
                  onClick={() => setSearchOpen(false)}
                >
                  ✕
                </button>
              )}
              <button
                type={searchOpen ? 'submit' : 'button'}
                className="header-action header-search__button"
                aria-expanded={searchOpen}
                aria-controls="header-search"
                aria-label={searchOpen ? 'Tìm kiếm sản phẩm' : 'Mở tìm kiếm'}
                onClick={() => { if (!searchOpen) setSearchOpen(true); }}
              >
                <SearchIcon className="header-action__icon" />
                {!searchOpen && <span className="header-action__label">Tìm kiếm</span>}
              </button>
            </form>

            {isAdmin && (
              <Link
                to="/admin/catalog"
                className="hidden rounded border border-primary px-2.5 py-1 text-xs font-bold text-primary no-underline transition-colors hover:bg-primary hover:text-white sm:inline-flex"
              >
                Quản trị
              </Link>
            )}

            {auth.authenticated ? (
              <>
                <Link className="header-action" to="/wishlist" aria-label="Yêu thích" title="Yêu thích">
                  <HeartIcon className="header-action__icon" />
                </Link>
                <Link
                  className="header-avatar"
                  to="/account/profile"
                  aria-label={headerProfile?.fullName ? `Hồ sơ của ${headerProfile.fullName}` : 'Hồ sơ của tôi'}
                  title={headerProfile?.fullName ?? 'Hồ sơ của tôi'}
                >
                  {headerProfile?.avatarUrl && !headerAvatarFailed ? (
                    <img
                      src={headerProfile.avatarUrl}
                      alt=""
                      onError={() => setHeaderAvatarFailed(true)}
                    />
                  ) : headerProfile ? (
                    <span aria-hidden="true">
                      {(headerProfile.fullName || headerProfile.email || 'U').slice(0, 1).toUpperCase()}
                    </span>
                  ) : (
                    <UserIcon className="header-action__icon" />
                  )}
                </Link>
              </>
            ) : (
              <>
                <button
                  type="button"
                  className="header-action"
                  onClick={(e) => auth.requireAuth({ intent: 'wishlist', triggerElement: e.currentTarget, returnTo: '/wishlist' })}
                  aria-label="Yêu thích"
                  title="Yêu thích"
                >
                  <HeartIcon className="header-action__icon" />
                </button>
                <button
                  type="button"
                  className="header-action"
                  onClick={(e) => auth.requireAuth({ intent: 'account', triggerElement: e.currentTarget, returnTo: '/account/profile' })}
                  aria-label="Tài khoản"
                >
                  <UserIcon className="header-action__icon" />
                  <span className="header-action__label">Tài khoản</span>
                </button>
              </>
            )}

            {/* Nút giỏ hàng */}
            <button
              ref={cartButtonRef}
              data-cart-target
              onClick={() => setCartOpen(true)}
              className="header-action header-cart"
              aria-label={cartCount > 0 ? `Mở giỏ hàng, ${cartCount} sản phẩm` : 'Mở giỏ hàng'}
            >
              <span className="header-cart__icon-wrap">
                <BagIcon className="header-action__icon" />
                {cartCount > 0 && <span ref={cartBadgeRef} className="cart-badge" aria-hidden="true">{cartCount}</span>}
              </span>
              <span className="header-action__label">Giỏ hàng</span>
            </button>
          </div>
        </div>
      </header>

      {/* ── Nội dung trang ─────────────────────────────────── */}
      {children}

      {cartFlight && (
        <img
          key={cartFlight.id}
          className="cart-fly-image"
          src={cartFlight.imageUrl}
          alt=""
          aria-hidden="true"
          onAnimationEnd={() => setCartFlight(null)}
          style={{
            left: cartFlight.left,
            top: cartFlight.top,
            width: cartFlight.width,
            height: cartFlight.height,
            '--cart-fly-x': `${cartFlight.translateX}px`,
            '--cart-fly-y': `${cartFlight.translateY}px`,
          } as CSSProperties}
        />
      )}

      {cartToast && <div className="cart-toast"><Notice>{cartToast}</Notice></div>}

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
        {cartCount > 0 ? <div key={cartCount} className="cart-drawer__empty cart-drawer__summary"><p>Bạn có <strong>{cartCount}</strong> sản phẩm trong giỏ.</p><Link to="/cart" onClick={() => setCartOpen(false)} className="cart-drawer__shop-link">Xem và chỉnh sửa giỏ hàng →</Link></div> : <div className="cart-drawer__empty"><span className="empty-cart-illustration" aria-hidden="true" /><p>Giỏ hàng đang chờ bạn.</p><Link to="/" onClick={() => setCartOpen(false)} className="cart-drawer__shop-link">Tiếp tục mua sắm →</Link></div>}
      </CartDrawer>
    </div>
  );
}
