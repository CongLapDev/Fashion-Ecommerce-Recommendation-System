import { Link } from 'react-router-dom';
import { useState } from 'react';
import type { Product } from '../types/catalog';
import { useScrollReveal } from '../hooks/useScrollReveal';

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });

interface ProductCardProps {
  product: Product;
  /** Chỉ số vị trí trong grid, dùng để tính stagger delay (bắt đầu từ 0) */
  index?: number;
}

export function ProductCard({ product, index = 0 }: ProductCardProps) {
  const ref = useScrollReveal<HTMLElement>();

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
      <Link to={`/products/${product.slug}`} className="block text-ink no-underline">

        {/* ── Khung ảnh ──────────────────────────────────────────── */}
        <div className="product-img-wrap relative aspect-[3/4] bg-panel">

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

          {/* Nút thêm nhanh */}
          <button
            className="quick-add"
            tabIndex={-1}
            aria-hidden="true"
            onClick={e => {
              e.preventDefault();
              // TODO: mở bảng chọn size / thêm vào giỏ hàng
            }}
          >
            Thêm nhanh +
          </button>
        </div>

        {/* ── Thông tin sản phẩm ─────────────────────────────────── */}
        <p className="mt-4 text-xs font-semibold uppercase tracking-wider text-muted">
          {product.brand.name}
        </p>
        <h3 className="mt-1 line-clamp-2 min-h-12 text-base font-semibold leading-6">
          {product.name}
        </h3>
        <div className="mt-2 flex items-center justify-between gap-2">
          <strong className="tabular-nums text-primary">
            {money.format(product.basePrice)}
          </strong>
          <span className="text-xs text-muted">★ {Number(product.avgRating).toFixed(1)}</span>
        </div>
      </Link>
    </article>
  );
}
