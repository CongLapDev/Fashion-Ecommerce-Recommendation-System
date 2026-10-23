import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { StoreLayout } from '../components/StoreLayout';
import { getErrorMessage } from '../utils/errors.js';
import { cartApi, wishlistApi } from '../api/commerce';
import { useAuth } from '../auth/auth-context';
import { addGuestCartItem, notifyCartChanged } from '../utils/guestCart';
import { announceCartAdded } from '../utils/cartFeedback';
import type { Product, ProductImage, Variant } from '../types/catalog';
import { ProductReviewsSection } from '../components/ProductReviewsSection';
import { RecommendationSection } from '../components/RecommendationSection';
import { recordEvent } from '../api/events';
import { sortProductSizes } from '../utils/productSizes';
import { ProductDescription } from '../components/ProductDescription';

// ─── Formatters ───────────────────────────────────────────────────────────────
const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });

// ─── Gallery helpers ──────────────────────────────────────────────────────────
/**
 * H&M rhythm: positions 0, 3, 6, 9… → full-width hero
 *             everything else          → half-width pair
 */
function isFullWidth(index: number): boolean {
  return index % 3 === 0;
}

// ─── Sub-components ───────────────────────────────────────────────────────────

interface LightboxProps {
  images: ProductImage[];
  startIndex: number;
  onClose: () => void;
}

function Lightbox({ images, startIndex, onClose }: LightboxProps) {
  const [current, setCurrent] = useState(startIndex);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
      if (e.key === 'ArrowRight') setCurrent(i => Math.min(i + 1, images.length - 1));
      if (e.key === 'ArrowLeft') setCurrent(i => Math.max(i - 1, 0));
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [images.length, onClose]);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/90"
      onClick={onClose}
    >
      {/* Main image */}
      <img
        src={images[current].imageUrl}
        alt={`Ảnh ${current + 1}`}
        className="max-h-[90vh] max-w-[90vw] object-contain"
        onClick={e => e.stopPropagation()}
      />

      {/* Close */}
      <button
        className="absolute top-5 right-6 text-white/70 text-3xl leading-none hover:text-white transition-colors"
        onClick={onClose}
        aria-label="Đóng"
      >
        ✕
      </button>

      {/* Prev / Next */}
      {current > 0 && (
        <button
          className="absolute left-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white text-4xl transition-colors"
          onClick={e => { e.stopPropagation(); setCurrent(i => i - 1); }}
          aria-label="Ảnh trước"
        >
          ‹
        </button>
      )}
      {current < images.length - 1 && (
        <button
          className="absolute right-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white text-4xl transition-colors"
          onClick={e => { e.stopPropagation(); setCurrent(i => i + 1); }}
          aria-label="Ảnh tiếp theo"
        >
          ›
        </button>
      )}

      {/* Dot indicators */}
      <div className="absolute bottom-6 left-1/2 -translate-x-1/2 flex gap-2">
        {images.map((_, i) => (
          <button
            key={i}
            onClick={e => { e.stopPropagation(); setCurrent(i); }}
            className={`h-1.5 rounded-full transition-all ${i === current ? 'w-6 bg-white' : 'w-1.5 bg-white/40'}`}
            aria-label={`Ảnh ${i + 1}`}
          />
        ))}
      </div>
    </div>
  );
}

interface ImageGalleryProps {
  images: ProductImage[];
  productName: string;
}

function ImageGallery({ images, productName }: ImageGalleryProps) {
  const [lightboxIndex, setLightboxIndex] = useState<number | null>(null);

  if (images.length === 0) {
    return (
      <div className="aspect-[2/3] w-full bg-panel flex items-center justify-center text-muted text-sm">
        Chưa có ảnh sản phẩm
      </div>
    );
  }

  return (
    <>
      {/* Gallery grid — H&M rhythm: full → pair → pair → full → pair → pair */}
      <div className="grid grid-cols-2 gap-[3px]">
        {images.map((img, i) => (
          <button
            key={img.id}
            className={`group relative overflow-hidden bg-panel ${isFullWidth(i) ? 'col-span-2' : 'col-span-1'}`}
            onClick={() => setLightboxIndex(i)}
            aria-label={`Xem ảnh ${i + 1}`}
          >
            <img
              src={img.imageUrl}
              alt={`${productName} — ảnh ${i + 1}`}
              className="aspect-[2/3] w-full object-cover transition-transform duration-500 group-hover:scale-105"
              loading={i === 0 ? 'eager' : 'lazy'}
            />
            {/* Zoom hint on hover */}
            <div className="absolute inset-0 bg-black/0 group-hover:bg-black/10 transition-colors duration-300 flex items-center justify-center">
              <span className="opacity-0 group-hover:opacity-100 transition-opacity text-white text-xs font-semibold tracking-widest uppercase bg-black/50 px-3 py-1.5 rounded">
                Phóng to
              </span>
            </div>
          </button>
        ))}
      </div>

      {/* Lightbox */}
      {lightboxIndex !== null && (
        <Lightbox
          images={images}
          startIndex={lightboxIndex}
          onClose={() => setLightboxIndex(null)}
        />
      )}
    </>
  );
}

interface VariantSelectorProps {
  variants: Variant[];
  onVariantChange: (variant: Variant | undefined) => void;
}

function VariantSelector({ variants, onVariantChange }: VariantSelectorProps) {
  const hasColors = variants.some(v => v.color);
  const hasSizes = variants.some(v => v.size);

  // Unique colors from DB variants only (preserve insertion order)
  const uniqueColors = hasColors
    ? [...new Map(variants.filter(v => v.color).map(v => [v.color!, v])).values()]
    : [];

  // Unique sizes from DB variants only
  const allUniqueSizes = hasSizes
    ? sortProductSizes(variants.filter(v => v.size).map(v => v.size!))
    : [];

  const [selectedColor, setSelectedColor] = useState<string | null>(
    uniqueColors[0]?.color ?? null
  );
  const [selectedSize, setSelectedSize] = useState<string | null>(null);

  // Sizes available for the currently selected color
  const availableSizes = selectedColor
    ? sortProductSizes(
      variants
        .filter(v => v.color === selectedColor && v.size)
        .map(v => v.size!)
    )
    : allUniqueSizes;

  // Resolve the matching variant whenever color or size changes
  useEffect(() => {
    const match = variants.find(v => {
      const colorOk = !hasColors || v.color === selectedColor;
      const sizeOk = !hasSizes || v.size === selectedSize;
      return colorOk && sizeOk;
    });
    onVariantChange(match);
  }, [selectedColor, selectedSize, variants, hasColors, hasSizes, onVariantChange]);

  // When color changes, reset size if it's not available for the new color
  function pickColor(color: string) {
    setSelectedColor(color);
    const sizesForNewColor = variants
      .filter(v => v.color === color && v.size)
      .map(v => v.size!);
    if (selectedSize && !sizesForNewColor.includes(selectedSize)) {
      setSelectedSize(null);
    }
  }

  // Flat list (no color, no size — just SKU buttons)
  if (!hasColors && !hasSizes) {
    return (
      <div className="flex flex-wrap gap-2">
        {variants.map(v => (
          <button
            key={v.id}
            onClick={() => onVariantChange(v)}
            className="min-w-[3.5rem] rounded border px-4 py-2.5 text-sm font-medium
                       border-line bg-white hover:border-primary/60 transition-colors"
          >
            {v.sku}
          </button>
        ))}
      </div>
    );
  }

  return (
    <div className="space-y-6">

      {/* Color swatches — unique colors from DB */}
      {hasColors && uniqueColors.length > 0 && (
        <div>
          <p className="mb-3 text-sm font-semibold">
            Màu sắc:{' '}
            <span className="font-normal text-muted">{selectedColor ?? 'Chưa chọn'}</span>
          </p>
          <div className="flex flex-wrap gap-2.5">
            {uniqueColors.map(v => (
              <button
                key={v.color}
                onClick={() => pickColor(v.color!)}
                title={v.color}
                aria-label={v.color}
                aria-pressed={selectedColor === v.color}
                className={`h-8 w-8 rounded-full border-2 transition-transform hover:scale-110
                  ${selectedColor === v.color ? 'border-primary scale-110' : 'border-line'}`}
                style={{ background: v.colorHex ?? '#ccc' }}
              />
            ))}
          </div>
        </div>
      )}

      {/* Size buttons — only sizes that exist for selected color */}
      {hasSizes && availableSizes.length > 0 && (
        <div>
          <p className="mb-3 text-sm font-semibold">Kích cỡ</p>
          <div className="flex flex-wrap gap-2">
            {availableSizes.map(size => (
              <button
                key={size}
                onClick={() => setSelectedSize(size)}
                aria-pressed={selectedSize === size}
                className={`min-w-[3.5rem] rounded border px-3.5 py-2 text-sm font-medium transition-colors
                  ${selectedSize === size
                    ? 'border-primary bg-primary text-white'
                    : 'border-line bg-white hover:border-primary/60'}`}
              >
                {size}
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}

// ─── Main page ────────────────────────────────────────────────────────────────

export function ProductDetailPage() {
  const auth = useAuth();
  const location = useLocation();
  const { slug = '' } = useParams();
  const [product, setProduct] = useState<Product | null>(null);
  const [error, setError] = useState('');
  const [selectedVariant, setSelectedVariant] = useState<Variant | undefined>(undefined);
  const [actionMessage, setActionMessage] = useState('');
  const [actionError, setActionError] = useState('');
  const [actionBusy, setActionBusy] = useState(false);
  const [cartAdded, setCartAdded] = useState(false);
  const [wishlisted, setWishlisted] = useState(false);
  const [wishlistBusy, setWishlistBusy] = useState(false);
  const [wishlistSuccess, setWishlistSuccess] = useState(false);
  const actionLockRef = useRef(false);
  const wishlistLockRef = useRef(false);
  const addButtonRef = useRef<HTMLButtonElement>(null);
  const successTimerRef = useRef(0);
  const wishlistTimerRef = useRef(0);

  useEffect(() => {
    let active = true;
    setProduct(null);
    setError('');
    setSelectedVariant(undefined);
    catalogApi.detail(slug)
      .then(p => {
        if (!active) return;
        setProduct(p);
        recordEvent('VIEW_PRODUCT', p.id, { source: 'product-detail' });
      })
      .catch(e => { if (active) setError(getErrorMessage(e)); });
    return () => { active = false; };
  }, [slug]);

  useEffect(() => {
    if (!auth.authenticated || !product) {
      setWishlisted(false);
      return;
    }
    let active = true;
    wishlistApi.get()
      .then(wishlist => {
        if (active) setWishlisted(wishlist.items.some(item => item.productId === product.id));
      })
      .catch(cause => {
        if (active) setActionError(getErrorMessage(cause));
      });
    return () => { active = false; };
  }, [auth.authenticated, product]);

  useEffect(() => () => {
    window.clearTimeout(successTimerRef.current);
    window.clearTimeout(wishlistTimerRef.current);
  }, []);

  // ── Error state ────────────────────────────────────────────────────────────
  if (error) {
    return (
      <StoreLayout>
        <main className="mx-auto max-w-4xl px-5 py-24 text-center">
          <h1 className="text-3xl font-bold">Không thể mở sản phẩm</h1>
          <p className="mt-4 text-muted">{error}</p>
          <Link className="mt-8 inline-block text-primary underline underline-offset-4" to="/">
            Quay lại cửa hàng
          </Link>
        </main>
      </StoreLayout>
    );
  }

  // ── Loading skeleton ───────────────────────────────────────────────────────
  if (!product) {
    return (
      <StoreLayout>
        <main className="mx-auto max-w-7xl px-5 py-10">
          <div className="grid gap-10 lg:grid-cols-[1.2fr_0.8fr]">
            {/* Gallery skeleton */}
            <div className="grid grid-cols-2 gap-[3px]">
              <div className="col-span-2 aspect-[2/3] animate-pulse bg-panel" />
              <div className="aspect-[2/3] animate-pulse bg-panel" />
              <div className="aspect-[2/3] animate-pulse bg-panel" />
            </div>
            {/* Info skeleton */}
            <div className="space-y-4 pt-4">
              <div className="h-4 w-24 animate-pulse rounded bg-panel" />
              <div className="h-8 w-3/4 animate-pulse rounded bg-panel" />
              <div className="h-6 w-32 animate-pulse rounded bg-panel" />
            </div>
          </div>
        </main>
      </StoreLayout>
    );
  }

  const displayPrice = selectedVariant?.price ?? product.basePrice;
  const originalPrice = selectedVariant?.originalPrice;
  const hasDiscount = originalPrice && originalPrice > displayPrice;

  async function addToCart() {
    if (!selectedVariant || !product || actionLockRef.current) return;
    actionLockRef.current = true;
    setActionBusy(true); setActionError(''); setActionMessage('');
    const thumbnailUrl = selectedVariant.imageUrl
      ?? product.images.find(image => image.primary)?.imageUrl
      ?? product.images[0]?.imageUrl
      ?? null;
    try {
      if (auth.authenticated) await cartApi.add(selectedVariant.id, 1);
      else addGuestCartItem({
        variantId: selectedVariant.id,
        productName: product.name,
        thumbnailUrl,
        price: selectedVariant.price,
      }, 1);
      recordEvent('ADD_TO_CART', product.id, { source: 'product-detail', variantId: selectedVariant.id });
      notifyCartChanged();
      setCartAdded(true);
      announceCartAdded(addButtonRef.current, thumbnailUrl);
      window.clearTimeout(successTimerRef.current);
      successTimerRef.current = window.setTimeout(() => setCartAdded(false), 1200);
    } catch (cause) { setActionError(getErrorMessage(cause)); }
    finally { actionLockRef.current = false; setActionBusy(false); }
  }

  async function addToWishlist() {
    if (!product || wishlistLockRef.current) return;
    if (!auth.authenticated) {
      auth.requireAuth({ intent: 'wishlist' });
      return;
    }
    wishlistLockRef.current = true;
    setWishlistBusy(true); setWishlistSuccess(false); setActionError(''); setActionMessage('');
    try {
      if (wishlisted) {
        await wishlistApi.remove(product.id);
        setWishlisted(false);
        setActionMessage('Đã xóa sản phẩm khỏi danh sách yêu thích.');
      } else {
        await wishlistApi.add(product.id);
        recordEvent('ADD_TO_WISHLIST', product.id, { source: 'product-detail' });
        setWishlisted(true);
        setActionMessage('Đã thêm sản phẩm vào danh sách yêu thích.');
      }
      setWishlistSuccess(true);
      window.clearTimeout(wishlistTimerRef.current);
      wishlistTimerRef.current = window.setTimeout(() => {
        setWishlistSuccess(false);
        setActionMessage('');
      }, 1200);
    }
    catch (cause) { setActionError(getErrorMessage(cause)); }
    finally { wishlistLockRef.current = false; setWishlistBusy(false); }
  }

  return (
    <StoreLayout>
      <main className="mx-auto max-w-7xl px-5 py-8 lg:py-12">

        {/* Breadcrumb */}
        <nav className="mb-8 flex items-center gap-2 text-xs text-muted" aria-label="Điều hướng">
          <Link to="/products" className="hover:text-ink transition-colors">Cửa hàng</Link>
          <span>/</span>
          <Link to={`/products?categoryId=${product.category.id}`} className="hover:text-ink transition-colors">
            {product.category.name}
          </Link>
          <span>/</span>
          <span className="text-ink truncate max-w-[200px]">{product.name}</span>
        </nav>

        {/* Two-column layout */}
        <div className="grid gap-10 lg:grid-cols-[1.2fr_0.8fr] xl:grid-cols-[1.3fr_0.7fr]">

          {/* ── Left: Gallery ─────────────────────────────────────────────── */}
          <ImageGallery images={product.images} productName={product.name} />

          {/* ── Right: Product info (sticky) ──────────────────────────────── */}
          <section className="lg:sticky lg:top-28 lg:self-start space-y-0">

            {/* Brand + tags */}
            <div className="flex items-center gap-2 flex-wrap">
              <span className="text-xs font-bold uppercase tracking-[.18em] text-muted">
                {product.brand.name}
              </span>
              {product.tags.slice(0, 3).map(tag => (
                <span key={tag.id} className="rounded-full bg-primary-soft px-2 py-0.5 text-[10px] text-primary font-semibold uppercase tracking-wide">
                  {tag.name}
                </span>
              ))}
            </div>

            {/* Name */}
            <h1 className="mt-3 font-display text-2xl font-bold leading-snug lg:text-3xl">
              {product.name}
            </h1>

            {/* Rating */}
            {product.reviewCount > 0 ? (
              <div className="mt-2 flex items-center gap-2 text-sm text-muted">
                <span className="text-amber-500">{'★'.repeat(Math.round(product.avgRating))}{'☆'.repeat(5 - Math.round(product.avgRating))}</span>
                <span>{Number(product.avgRating).toFixed(1)}</span>
                <span>·</span>
                <span>{product.reviewCount} đánh giá</span>
              </div>
            ) : (
              <div className="mt-2 flex items-center gap-2 text-sm text-muted">
                <span className="text-slate-300">☆☆☆☆☆</span>
                <span>Chưa có đánh giá</span>
              </div>
            )}

            {/* Price */}
            <div className="mt-4 flex items-baseline gap-3">
              <strong className="text-2xl font-bold text-ink">
                {money.format(displayPrice)}
              </strong>
              {hasDiscount && (
                <>
                  <s className="text-sm text-muted">{money.format(originalPrice!)}</s>
                  <span className="text-xs font-bold text-accent bg-accent/10 px-2 py-0.5 rounded">
                    -{Math.round((1 - displayPrice / originalPrice!) * 100)}%
                  </span>
                </>
              )}
            </div>

            {/* Divider */}
            <hr className="my-6 border-line" />

            {/* Variant selector */}
            {product.variants.length > 0 && (
              <VariantSelector
                variants={product.variants}
                onVariantChange={setSelectedVariant}
              />
            )}

            {/* Add to cart */}
            <button
              ref={addButtonRef}
              type="button"
              onClick={() => void addToCart()}
              disabled={!selectedVariant || !selectedVariant.active || actionBusy}
              className="mt-8 inline-flex w-full items-center justify-center gap-2 bg-primary text-white font-bold py-4 px-6 rounded-sm
                         hover:bg-primary-dark active:scale-[.98] transition-all duration-150
                         disabled:opacity-40 disabled:cursor-not-allowed
                         tracking-wide uppercase text-sm"
            >
              {actionBusy ? <><span className="cart-button-spinner" aria-hidden="true" />Đang thêm…</> : cartAdded ? 'Đã thêm vào giỏ' : 'Thêm vào giỏ hàng'}
            </button>

            <button
              type="button"
              onClick={() => void addToWishlist()}
              disabled={wishlistBusy}
              aria-pressed={auth.authenticated ? wishlisted : undefined}
              className={`wishlist-action mt-3 w-full border border-line text-ink font-semibold py-3.5 px-6 rounded-sm
                         hover:border-primary hover:text-primary transition-colors duration-150
                         tracking-wide uppercase text-sm disabled:opacity-40 disabled:cursor-not-allowed
                         ${wishlistSuccess ? 'wishlist-action--success' : ''}`}
            >
              {wishlistBusy && <span className="cart-button-spinner" aria-hidden="true" />}
              <svg className={`wishlist-heart size-5 ${wishlisted ? 'wishlist-heart--active' : ''}`} viewBox="0 0 24 24" fill="currentColor" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8l1.1 1.1L12 21l7.8-7.5 1.1-1.1a5.5 5.5 0 0 0-.1-7.8Z" />
              </svg>
              {wishlistBusy
                ? wishlisted ? 'Đang xóa…' : 'Đang lưu…'
                : wishlistSuccess ? wishlisted ? 'Đã lưu' : 'Đã xóa'
                  : auth.authenticated && wishlisted ? 'Bỏ yêu thích' : 'Yêu thích'}
            </button>
            {actionMessage && <div className="notice" role="status">{actionMessage}</div>}
            {actionError && <div className="notice error" role="alert">{actionError}</div>}

            {/* Divider */}
            <hr className="my-7 border-line" />

            {/* Product details accordion-style */}
            <div className="space-y-5 text-sm">
              <h2 className="font-bold text-base">Thông tin sản phẩm</h2>

              {product.description && (
                <ProductDescription key={product.id} description={product.description} />
              )}

              <dl className="grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
                {product.material && (
                  <>
                    <dt className="text-muted">Chất liệu</dt>
                    <dd className="font-medium">{product.material}</dd>
                  </>
                )}
                {product.style && (
                  <>
                    <dt className="text-muted">Phong cách</dt>
                    <dd className="font-medium">{product.style}</dd>
                  </>
                )}
                {product.gender && (
                  <>
                    <dt className="text-muted">Giới tính</dt>
                    <dd className="font-medium">
                      {{ MALE: 'Nam', FEMALE: 'Nữ', UNISEX: 'Unisex' }[product.gender]}
                    </dd>
                  </>
                )}
                {selectedVariant?.sku && (
                  <>
                    <dt className="text-muted">Mã sản phẩm</dt>
                    <dd className="font-mono text-xs text-muted">{selectedVariant!.sku}</dd>
                  </>
                )}
              </dl>
            </div>

          </section>
        </div>

        {/* Reviews Section */}
        {product && (
          <ProductReviewsSection
            productId={product.id}
            initialOrderItemId={new URLSearchParams(location.search).get('orderItemId')}
          />
        )}
        <RecommendationSection key={product.id} excludeProductId={product.id} contextProductId={product.id} title="Có thể bạn cũng thích" />
      </main>
    </StoreLayout>
  );
}
