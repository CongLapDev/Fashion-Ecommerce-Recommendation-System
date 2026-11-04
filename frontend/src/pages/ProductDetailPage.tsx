import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { StoreLayout } from '../components/StoreLayout';
import { getErrorMessage } from '../utils/errors.js';
import { wishlistApi } from '../api/commerce';
import { useAuth } from '../auth/auth-context';
import { useCart } from '../cart/cart-context';
import { VariantSelector } from '../components/VariantSelector';
import { QuantitySelector } from '../components/QuantitySelector';
import { recordRecentlyViewed } from '../utils/recentlyViewed';
import type { Product, Variant } from '../types/catalog';
import { ProductReviewsSection } from '../components/ProductReviewsSection';
import { RecommendationSection } from '../components/RecommendationSection';
import { recordEvent } from '../api/events';
import { ProductDescription } from '../components/ProductDescription';
import { ProductGallery } from '../components/ProductGallery';

// ─── Formatters ───────────────────────────────────────────────────────────────
const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });

// ─── Main page ────────────────────────────────────────────────────────────────

export function ProductDetailPage() {
  const auth = useAuth();
  const cart = useCart();
  const historyIdentity = useRef({ ready: auth.ready, userId: auth.authenticated ? auth.userId : null });
  historyIdentity.current = { ready: auth.ready, userId: auth.authenticated ? auth.userId : null };
  const pendingHistory = useRef<{ productId: string; viewedAt: number }[]>([]);
  useEffect(() => {
    if (!auth.ready) return;
    const pending = pendingHistory.current;
    pendingHistory.current = [];
    pending.forEach(view => recordRecentlyViewed(view.productId, auth.authenticated ? auth.userId : null, view.viewedAt, Date.now()));
  }, [auth.ready, auth.authenticated, auth.userId]);
  const [quantity, setQuantity] = useState(1);
  const location = useLocation();
  const { slug = '' } = useParams();
  const [product, setProduct] = useState<Product | null>(null);
  const [error, setError] = useState('');
  const [selectedVariant, setSelectedVariant] = useState<Variant | undefined>(undefined);
  const [selectedColorImage, setSelectedColorImage] = useState<string>();
  const [actionMessage, setActionMessage] = useState('');
  const [actionError, setActionError] = useState('');
  const [actionBusy, setActionBusy] = useState(false);
  const [wishlisted, setWishlisted] = useState(false);
  const [wishlistBusy, setWishlistBusy] = useState(false);
  const [wishlistSuccess, setWishlistSuccess] = useState(false);
  const actionLockRef = useRef(false);
  const wishlistLockRef = useRef(false);
  const addButtonRef = useRef<HTMLButtonElement>(null);
  const wishlistTimerRef = useRef(0);

  useEffect(() => {
    let active = true;
    setProduct(null);
    setQuantity(1);
    setError('');
    setSelectedVariant(undefined);
    setSelectedColorImage(undefined);
    catalogApi.detail(slug)
      .then(p => {
        if (!active) return;
        setProduct(p);
        const viewedAt = Date.now();
        if (historyIdentity.current.ready) recordRecentlyViewed(p.id, historyIdentity.current.userId, viewedAt);
        else pendingHistory.current = [...pendingHistory.current, { productId: p.id, viewedAt }].slice(-20);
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
    try {
      await cart.add(product, selectedVariant, quantity, 'product-detail', addButtonRef.current);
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
          <ProductGallery key={product.id} selectedColor={selectedVariant?.color ?? product.variants.find(variant => variant.imageUrl === selectedColorImage)?.color} images={product.images} productName={product.name} selectedImageUrl={selectedVariant?.imageUrl ?? selectedColorImage} />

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
                onColorImageChange={setSelectedColorImage}
              />
            )}

            <div className="mt-6"><QuantitySelector value={quantity} onChange={setQuantity} disabled={actionBusy || cart.pending} /></div>
            {!selectedVariant && <p className="mt-3 text-sm text-muted">Vui lòng chọn kích cỡ/màu sắc.</p>}
            {/* Add to cart */}
            <button
              ref={addButtonRef}
              type="button"
              onClick={() => void addToCart()}
              disabled={!selectedVariant || !selectedVariant.active || actionBusy || cart.pending}
              className="mt-8 inline-flex w-full items-center justify-center gap-2 bg-primary text-white font-bold py-4 px-6 rounded-sm
                         hover:bg-primary-dark active:scale-[.98] transition-all duration-150
                         disabled:opacity-40 disabled:cursor-not-allowed
                         tracking-wide uppercase text-sm"
            >
              {actionBusy ? <><span className="cart-button-spinner" aria-hidden="true" />Đang thêm…</> : 'Thêm vào giỏ hàng'}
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
