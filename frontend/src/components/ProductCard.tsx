import { Link } from 'react-router-dom';
import { useEffect, useRef, useState } from 'react';
import type { Product, Variant } from '../types/catalog';
import { useScrollReveal } from '../hooks/useScrollReveal';
import { cartApi } from '../api/commerce';
import { catalogApi } from '../api/catalog';
import { useAuth } from '../auth/auth-context';
import { announceCartAdded } from '../utils/cartFeedback';
import { addGuestCartItem, notifyCartChanged } from '../utils/guestCart';
import { recordEvent } from '../api/events';
import { getErrorMessage } from '../utils/errors.js';

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const ratingNumber = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
});
const integerNumber = new Intl.NumberFormat('vi-VN');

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
  const [resolvedQuickVariant, setResolvedQuickVariant] = useState<Variant | undefined>(
    () => product.variants.find(variant => variant.active)
  );
  const [quickUnavailable, setQuickUnavailable] = useState(false);
  const reviewCount = Math.max(0, Number(product.reviewCount) || 0);
  const averageRating = Math.min(5, Math.max(0, Number(product.avgRating) || 0));
  const filledStarCount = Math.round(averageRating);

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
  useEffect(() => () => window.clearTimeout(successTimerRef.current), []);

  async function quickAdd() {
    if (requestPendingRef.current || quickUnavailable) return;
    requestPendingRef.current = true;
    setQuickAddBusy(true);
    setQuickAddError('');
    try {
      let variant = resolvedQuickVariant;
      if (!variant) {
        const detail = await catalogApi.detail(product.slug);
        variant = detail.variants.find(candidate => candidate.active);
        if (!variant) {
          setQuickUnavailable(true);
          return;
        }
        setResolvedQuickVariant(variant);
      }

      if (auth.authenticated) await cartApi.add(variant.id, 1);
      else addGuestCartItem({
        variantId: variant.id,
        productName: product.name,
        thumbnailUrl: variant.imageUrl ?? primaryImage ?? null,
        price: variant.price,
      }, 1);
      recordEvent('ADD_TO_CART', product.id, { source: 'catalog', variantId: variant.id });
      notifyCartChanged();
      setQuickAddSuccess(true);
      announceCartAdded(quickAddRef.current, variant.imageUrl ?? primaryImage ?? null);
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
          disabled={quickAddBusy || quickUnavailable}
          onClick={() => void quickAdd()}
        >
          {quickAddBusy ? <><span className="cart-button-spinner" aria-hidden="true" />Đang thêm…</> : quickAddSuccess ? 'Đã thêm' : quickUnavailable ? 'Tạm hết hàng' : 'Thêm nhanh +'}
        </button>
        {quickAddError && <p className="quick-add-error" role="alert">{quickAddError}</p>}
      </div>

      <Link to={`/products/${product.slug}`} className="block text-ink no-underline">
        {/* ── Thông tin sản phẩm ─────────────────────────────────── */}
        <p className="mt-4 text-[11px] font-bold uppercase tracking-[0.10em] text-muted">
          {product.brand.name}
        </p>
        <h3 className="product-card__name mt-1.5 h-[2.75rem] font-sans text-[14px] font-semibold leading-snug text-ink" title={product.name}>
          {product.name}
        </h3>
        {reviewCount > 0 ? (
          <div
            className="mt-2 flex flex-wrap items-center gap-x-1.5 gap-y-1 text-xs"
            aria-label={`${ratingNumber.format(averageRating)} trên 5 sao từ ${integerNumber.format(reviewCount)} đánh giá`}
          >
            <span className="tracking-[0.08em] text-earth" aria-hidden="true">
              {'★'.repeat(filledStarCount)}{'☆'.repeat(5 - filledStarCount)}
            </span>
            <span className="font-semibold tabular-nums text-ink">
              {ratingNumber.format(averageRating)}
            </span>
            <span className="text-muted">({integerNumber.format(reviewCount)} đánh giá)</span>
          </div>
        ) : (
          <p className="mt-2 text-xs text-muted">Chưa có đánh giá</p>
        )}
        <div className="mt-2.5 flex items-center justify-between gap-2">
          <strong className="text-[15px] font-semibold tabular-nums text-ink">
            {money.format(product.basePrice)}
          </strong>
        </div>
      </Link>
    </article>
  );
}
