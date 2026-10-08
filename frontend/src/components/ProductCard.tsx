import { Link } from 'react-router-dom';
import { useEffect, useRef, useState } from 'react';
import type { Product } from '../types/catalog';
import { useScrollReveal } from '../hooks/useScrollReveal';
import { cartApi } from '../api/commerce';
import { useAuth } from '../auth/auth-context';
import { announceCartAdded } from '../utils/cartFeedback';
import { addGuestCartItem, notifyCartChanged } from '../utils/guestCart';
import { getErrorMessage } from '../utils/errors.js';

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });

interface ProductCardProps {
  product: Product;
  /** Chỉ số vị trí trong grid, dùng để tính stagger delay (bắt đầu từ 0) */
  index?: number;
}

export function ProductCard({ product, index = 0 }: ProductCardProps) {
  const ref = useScrollReveal<HTMLElement>();
  const auth = useAuth();
  const quickAddRef = useRef<HTMLButtonElement>(null);
  const requestPendingRef = useRef(false);
  const successTimerRef = useRef(0);
  const [quickAddBusy, setQuickAddBusy] = useState(false);
  const [quickAddSuccess, setQuickAddSuccess] = useState(false);
  const [quickAddError, setQuickAddError] = useState('');

  // Ảnh chính (primary=true) hiển thị trước
  const primaryImage =
    product.images.find(x => x.primary)?.imageUrl ?? product.images[0]?.imageUrl;

  // Ảnh phụ: ảnh tiếp theo sau ảnh chính (theo sortOrder)
  const secondaryImageSrc = product.images.find(
    x => !x.primary && x.imageUrl !== primaryImage
  )?.imageUrl;

  // Lazy-src: chỉ gán src ảnh phụ khi user lần đầu hover vào card
  // → tiết kiệm băng thông cho card chưa được hover
  const [loadedSecondary, setLoadedSecondary] = useState(false);
  const quickVariant = product.variants.find(variant => variant.active);

  useEffect(() => () => window.clearTimeout(successTimerRef.current), []);

  async function quickAdd() {
    if (!quickVariant || requestPendingRef.current) return;
    requestPendingRef.current = true;
    setQuickAddBusy(true);
    setQuickAddError('');
    try {
      if (auth.authenticated) await cartApi.add(quickVariant.id, 1);
      else addGuestCartItem({
        variantId: quickVariant.id,
        productName: product.name,
        thumbnailUrl: quickVariant.imageUrl ?? primaryImage ?? null,
        price: quickVariant.price,
      }, 1);
      notifyCartChanged();
      setQuickAddSuccess(true);
      announceCartAdded(quickAddRef.current, quickVariant.imageUrl ?? primaryImage ?? null);
      window.clearTimeout(successTimerRef.current);
      successTimerRef.current = window.setTimeout(() => setQuickAddSuccess(false), 1200);
    } catch (cause) {
      setQuickAddError(getErrorMessage(cause));
    } finally {
      requestPendingRef.current = false;
      setQuickAddBusy(false);
    }
  }

  // Stagger delay tối đa 5 × 100ms = 500ms để tránh delay quá dài
  const delayMs = Math.min(index, 5) * 100;

  return (
    <article
      ref={ref}
      className="reveal-item group"
      style={{ '--reveal-delay': `${delayMs}ms` } as React.CSSProperties}
      // Kích hoạt preload ảnh phụ ngay lần hover đầu tiên (chỉ 1 lần)
      onMouseEnter={() => {
        if (secondaryImageSrc && !loadedSecondary) {
          setLoadedSecondary(true);
        }
      }}
    >
      {/* ── Khung ảnh ──────────────────────────────────────────── */}
      <div className="product-img-wrap relative aspect-[3/4] overflow-hidden bg-panel">
        <Link to={`/products/${product.slug}`} className="block size-full text-ink no-underline" aria-label={`Xem ${product.name}`}>

          {/* Ảnh chính — luôn hiển thị */}
          {primaryImage ? (
            <img
              className="product-img product-img--primary size-full object-cover"
              src={primaryImage}
              alt={product.name}
              loading="lazy"
            />
          ) : (
            <div className="grid size-full place-items-center px-6 text-center text-sm text-muted">
              Ảnh đang được cập nhật
            </div>
          )}

          {/*
            Ảnh phụ — chỉ render khi:
            1. Có URL ảnh phụ (secondaryImageSrc tồn tại)
            2. User đã hover vào card ít nhất 1 lần (loadedSecondary = true)
            Sau lần đầu browser cache lại, mọi hover tiếp theo đều mượt.
            fetchpriority="low" để không cạnh tranh băng thông với ảnh chính.
          */}
          {secondaryImageSrc && loadedSecondary && (
            <img
              className="product-img product-img--secondary size-full object-cover"
              src={secondaryImageSrc}
              alt={`${product.name} — góc khác`}
              loading="eager"
              fetchPriority="low"
              aria-hidden="true"
            />
          )}

        </Link>

        {/* Nút thêm nhanh */}
        <button
          ref={quickAddRef}
          type="button"
          className="quick-add"
          disabled={!quickVariant || quickAddBusy}
          onClick={() => void quickAdd()}
        >
          {quickAddBusy ? <><span className="cart-button-spinner" aria-hidden="true" />Đang thêm…</> : quickAddSuccess ? 'Đã thêm' : quickVariant ? 'Thêm nhanh +' : 'Tạm hết hàng'}
        </button>
        {quickAddError && <p className="quick-add-error" role="alert">{quickAddError}</p>}
      </div>

      <Link to={`/products/${product.slug}`} className="block text-ink no-underline">
        {/* ── Thông tin sản phẩm ─────────────────────────────────── */}
        <p className="mt-4 text-[11px] font-bold uppercase tracking-[0.10em] text-muted">
          {product.brand.name}
        </p>
        <h3 className="mt-1.5 line-clamp-2 min-h-[2.75rem] font-sans text-[14px] font-semibold leading-snug text-ink">
          {product.name}
        </h3>
        <div className="mt-2.5 flex items-center justify-between gap-2">
          <strong className="text-[15px] font-semibold tabular-nums text-ink">
            {money.format(product.basePrice)}
          </strong>
          {Number(product.avgRating) > 0 && (
            <span className="text-xs text-accent" aria-label={`${product.avgRating} sao`}>
              {'★'.repeat(Math.round(Number(product.avgRating)))}{'☆'.repeat(5 - Math.round(Number(product.avgRating)))}
            </span>
          )}
        </div>
      </Link>
    </article>
  );
}
