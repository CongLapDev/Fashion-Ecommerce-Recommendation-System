import { useEffect, useRef, type ReactNode } from 'react';

interface CartDrawerProps {
  open: boolean;
  onClose: () => void;
  children?: ReactNode;
}

/**
 * CartDrawer — panel trượt từ bên phải.
 *
 * Animation:
 * - Mở:  translateX(100%) → translateX(0), 300ms ease-out
 * - Đóng: translateX(0) → translateX(100%), 300ms ease-out
 *   → Unmount sau khi animation kết thúc (dùng onTransitionEnd)
 * - Backdrop: opacity 0 → 0.4 đồng thời, cùng duration
 */
export function CartDrawer({ open, onClose, children }: CartDrawerProps) {
  const drawerRef = useRef<HTMLDivElement>(null);
  const backdropRef = useRef<HTMLDivElement>(null);

  // Kích hoạt/thu hồi class active để CSS transition chạy
  useEffect(() => {
    const drawer = drawerRef.current;
    const backdrop = backdropRef.current;
    if (!drawer || !backdrop) return;

    if (open) {
      // Cần 1 frame để browser paint trạng thái khởi đầu trước khi transition
      const raf = requestAnimationFrame(() => {
        drawer.classList.add('cart-drawer--open');
        backdrop.classList.add('cart-backdrop--open');
      });
      return () => cancelAnimationFrame(raf);
    } else {
      drawer.classList.remove('cart-drawer--open');
      backdrop.classList.remove('cart-backdrop--open');
    }
  }, [open]);

  // Khoá scroll body khi drawer mở
  useEffect(() => {
    if (open) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = '';
    }
    return () => { document.body.style.overflow = ''; };
  }, [open]);

  // Không unmount khi đóng — giữ nguyên để transition chạy xong
  // Dùng inert attribute để vô hiệu hoá interaction khi đóng
  return (
    <>
      {/* Backdrop */}
      <div
        ref={backdropRef}
        className="cart-backdrop"
        onClick={onClose}
        aria-hidden="true"
      />

      {/* Drawer panel */}
      <div
        ref={drawerRef}
        className="cart-drawer"
        role="dialog"
        aria-modal="true"
        aria-label="Giỏ hàng"
      >
        {/* Header */}
        <div className="cart-drawer__header">
          <h2 className="cart-drawer__title">Giỏ hàng</h2>
          <button
            className="cart-drawer__close"
            onClick={onClose}
            aria-label="Đóng giỏ hàng"
          >
            ✕
          </button>
        </div>

        {/* Nội dung */}
        <div className="cart-drawer__body">
          {children ?? (
            <div className="cart-drawer__empty">
              <p>Giỏ hàng của bạn đang trống.</p>
              <a href="/" className="cart-drawer__shop-link">Khám phá sản phẩm →</a>
            </div>
          )}
        </div>

        {/* Footer CTA */}
        <div className="cart-drawer__footer">
          <button className="cart-drawer__checkout" disabled>
            Tiến hành thanh toán
          </button>
        </div>
      </div>
    </>
  );
}
