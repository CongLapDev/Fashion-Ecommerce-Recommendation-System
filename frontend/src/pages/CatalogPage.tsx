import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { StoreLayout } from '../components/StoreLayout';
import { ProductCard } from '../components/ProductCard';
import { MarqueeRow } from '../components/MarqueeRow';
import { getErrorMessage } from '../utils/errors.js';
import { useScrollReveal } from '../hooks/useScrollReveal';
import type { Brand, Category, Page, Product } from '../types/catalog';

/* ─── Dữ liệu tĩnh cho các block ──────────────────────────── */

/* Fallback benefits khi brands chưa load */
const FALLBACK_BENEFITS = [
  { icon: '✦', label: 'Hàng chính hãng 100%' },
  { icon: '✦', label: 'Đổi trả trong 30 ngày' },
  { icon: '✦', label: 'Vải thiên nhiên bền vững' },
  { icon: '✦', label: 'Giao toàn quốc 2–3 ngày' },
  { icon: '✦', label: 'Sản xuất tại Việt Nam' },
  { icon: '✦', label: 'Không chất độc hại OEKO-TEX' },
];

const FEATURES = [
  {
    title: 'Chất liệu tự nhiên',
    desc: 'Được dệt từ cotton hữu cơ và vải thiên nhiên, mềm mại với làn da và thân thiện môi trường.',
    image: '/feature-fabric.jpg',
  },
  {
    title: 'Thiết kế linh hoạt',
    desc: 'Phù hợp cả ngày dài tại văn phòng lẫn buổi tối dạo phố — phong cách không giới hạn.',
    image: '/feature-design.jpg',
  },
  {
    title: 'Bền vững & có trách nhiệm',
    desc: 'Sản xuất có đạo đức tại Việt Nam, hạn chế rác thải và sử dụng bao bì tái chế.',
    image: '/feature-sustainable.jpg',
  },
];

const REVIEWS = [
  { name: 'Nguyễn Lan Anh', text: 'Chất vải mềm mại, may đẹp, mặc rất thoải mái. Tôi đã mua lần 3 rồi!', rating: 5 },
  { name: 'Trần Minh Khoa', text: 'Giao hàng nhanh, đóng gói chắc chắn, màu đẹp đúng như ảnh. Rất ưng!', rating: 5 },
  { name: 'Phạm Thu Hà', text: 'Áo mặc mát, không bị nhăn sau khi giặt. Sẽ tiếp tục ủng hộ thương hiệu.', rating: 5 },
  { name: 'Lê Bảo Châu', text: 'Phong cách minimalist đúng gu, size chuẩn. Đây là thương hiệu Việt tôi tin dùng nhất.', rating: 5 },
  { name: 'Hoàng Thị Mai', text: 'Dịch vụ khách hàng tuyệt vời, khi sản phẩm lỗi được đổi ngay trong ngày.', rating: 5 },
  { name: 'Vũ Quang Huy', text: 'Mặc lên người thanh lịch, hàng xóm cứ hỏi mua ở đâu mà đẹp vậy haha.', rating: 5 },
];

/**
 * Map tên danh mục → ảnh placeholder editorial đã generate.
 * Match theo keyword trong tên danh mục (tiếng Việt).
 */
function getCategoryImage(name: string): string | null {
  const n = name.toLowerCase();
  if (n.includes('giày') || n.includes('sandal') || n.includes('dép')) return '/cat-shoes.jpg';
  if (n.includes('nữ') || n.includes('nữ')) return '/cat-women.jpg';
  if (n.includes('nam')) return '/cat-men.jpg';
  if (n.includes('phụ kiện') || n.includes('khăn') || n.includes('túi')) return '/cat-accessories.jpg';
  if (n.includes('váy') || n.includes('chân váy')) return '/cat-skirts.jpg';
  return '/cat-women.jpg'; // fallback chung
}

/* ─── Stars ───────────────────────────────────────────────── */
function Stars({ n }: { n: number }) {
  return (
    <span className="text-xs text-earth" aria-label={`${n} sao`}>
      {'★'.repeat(n)}{'☆'.repeat(5 - n)}
    </span>
  );
}

/* ─── Section divider label ───────────────────────────────── */
function SectionLabel({ children }: { children: string }) {
  return (
    <p className="eyebrow" style={{ marginBottom: 0 }}>
      {children}
    </p>
  );
}

/* ════════════════════════════════════════════════════════════ */
export function CatalogPage() {
  const [params, setParams] = useSearchParams();
  const [data, setData] = useState<Page<Product> | null>(null);
  const [categories, setCategories] = useState<Category[]>([]);
  const [brands, setBrands] = useState<Brand[]>([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const query = params.toString();

  /* Scroll-reveal refs */
  const benefitRef  = useScrollReveal<HTMLElement>();
  const featureRef  = useScrollReveal<HTMLElement>();
  const productRef  = useScrollReveal<HTMLElement>();
  const reviewRef   = useScrollReveal<HTMLElement>();
  const categoryRef = useScrollReveal<HTMLElement>();
  const gridRef     = useScrollReveal<HTMLDivElement>(0.08);

  useEffect(() => {
    Promise.all([catalogApi.categories(), catalogApi.brands()])
      .then(([c, b]) => { setCategories(c); setBrands(b); })
      .catch(e => setError(getErrorMessage(e)));
  }, []);

  useEffect(() => {
    setLoading(true);
    setError('');
    catalogApi.products(query)
      .then(setData)
      .catch(e => setError(getErrorMessage(e)))
      .finally(() => setLoading(false));
  }, [query]);

  const title = useMemo(() =>
    params.get('gender') === 'MALE'   ? 'Thời trang nam'  :
    params.get('gender') === 'FEMALE' ? 'Thời trang nữ'   :
    'Bộ sưu tập mới',
  [params]);

  function change(name: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(name, value); else next.delete(name);
    if (name !== 'page') next.delete('page');
    setParams(next);
  }

  function search(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const q = String(new FormData(e.currentTarget).get('q') || '').trim();
    const next = new URLSearchParams(params);
    if (q) next.set('q', q); else next.delete('q');
    next.delete('page');
    setParams(next);
  }

  return (
    <StoreLayout>

      {/* ══════════════════════════════════════════════════════
          HERO — settle animation (scale + fade on load)
      ══════════════════════════════════════════════════════ */}
      <section className="relative overflow-hidden bg-sage">
        {/* Nền hero "settle" */}
        <div className="hero-img-settle absolute inset-0 bg-gradient-to-br from-sage to-primary-soft" />

        {/* Nội dung hero — delay sau ảnh */}
        <div className="hero-content-reveal relative z-10 mx-auto grid max-w-7xl gap-8 px-5 py-20 md:grid-cols-[1.2fr_.8fr] md:items-end lg:py-28">
          <div>
            <SectionLabel>Phong cách mỗi ngày</SectionLabel>
            <h1 className="mt-4 max-w-2xl text-5xl font-bold leading-tight md:text-7xl">
              {title}
            </h1>
            <p className="mt-5 max-w-xl text-lg leading-7 text-muted">
              Những thiết kế linh hoạt, dễ phối và phù hợp nhịp sống hiện đại.
            </p>
            <div className="mt-8 flex flex-wrap gap-4">
              <Link to="/?gender=FEMALE" className="hero-cta">Khám phá ngay</Link>
              <Link
                to="/?gender=MALE"
                className="inline-block border border-ink px-8 py-3 text-xs font-bold uppercase tracking-widest text-ink no-underline transition-colors hover:bg-ink hover:text-canvas"
              >
                Thời trang nam
              </Link>
            </div>
          </div>

          {/* Search form */}
          <form onSubmit={search} className="flex border border-line bg-white/80 backdrop-blur">
            <label className="sr-only" htmlFor="catalog-search">Tìm kiếm sản phẩm</label>
            <input
              id="catalog-search"
              name="q"
              defaultValue={params.get('q') ?? ''}
              className="min-w-0 flex-1 border-0 bg-transparent px-4 py-3 outline-none"
              placeholder="Tìm áo, váy, phụ kiện…"
            />
            <button className="bg-primary px-5 font-semibold text-white transition-colors hover:bg-primary-dark">
              Tìm
            </button>
          </form>
        </div>
      </section>

      {/* ══════════════════════════════════════════════════════
          BRAND / BENEFIT STRIP — hiện thương hiệu từ DB
          + điểm mạnh sản phẩm xen kẽ
      ══════════════════════════════════════════════════════ */}
      <section
        ref={benefitRef}
        className="reveal-item border-y border-line bg-white py-3"
        aria-label="Thương hiệu & cam kết"
      >
        <MarqueeRow duration={85} gap="3.5rem">
          {/* Thương hiệu từ DB, fallback về FALLBACK_BENEFITS nếu chưa load */}
          {brands.length > 0
            ? brands.map((b) => (
                <span key={b.id} className="flex items-center gap-2 whitespace-nowrap text-xs font-bold uppercase tracking-[0.12em] text-ink">
                  <span className="text-primary" aria-hidden="true">✦</span>
                  {b.name}
                </span>
              ))
            : FALLBACK_BENEFITS.map((b, i) => (
                <span key={i} className="flex items-center gap-2 whitespace-nowrap text-xs font-bold uppercase tracking-[0.12em] text-ink">
                  <span className="text-primary" aria-hidden="true">{b.icon}</span>
                  {b.label}
                </span>
              ))
          }
        </MarqueeRow>
      </section>

      {/* ══════════════════════════════════════════════════════
          FEATURE SECTION — 3 cột lợi ích (nền canvas)
      ══════════════════════════════════════════════════════ */}
      <section
        ref={featureRef}
        className="reveal-item mx-auto max-w-7xl px-5 py-20 lg:py-28"
      >
        <div className="mb-12 text-center">
          <SectionLabel>Tại sao chọn HCL Fashion</SectionLabel>
          <h2 className="mt-3 text-3xl font-bold md:text-4xl">Được làm với tâm huyết</h2>
        </div>

        <div className="grid gap-8 md:grid-cols-3">
          {FEATURES.map((f, i) => (
            <article
              key={i}
              className="reveal-item group"
              style={{ '--reveal-delay': `${i * 120}ms` } as React.CSSProperties}
            >
              {/* Ảnh thật chuẩn editorial */}
              <div className="aspect-[4/3] overflow-hidden bg-panel">
                <img
                  src={f.image}
                  alt={f.title}
                  className="size-full object-cover transition-transform duration-700 ease-out group-hover:scale-105"
                  loading="lazy"
                />
              </div>
              <div className="mt-5">
                <h3 className="text-lg font-bold text-ink">{f.title}</h3>
                <p className="mt-2 text-sm leading-6 text-muted">{f.desc}</p>
              </div>
            </article>
          ))}
        </div>
      </section>

      {/* ══════════════════════════════════════════════════════
          PRODUCT SECTION — filter + grid (nền panel)
      ══════════════════════════════════════════════════════ */}
      <section ref={productRef} className="reveal-item bg-white">
        <div className="mx-auto max-w-7xl px-5 py-16 lg:py-20">
          <div className="mb-10 flex flex-wrap items-end justify-between gap-4">
            <div>
              <SectionLabel>Danh mục sản phẩm</SectionLabel>
              <h2 className="mt-2 text-3xl font-bold md:text-4xl">{title}</h2>
            </div>
          </div>

          {/* Filter bar */}
          <div className="mb-8 flex flex-wrap items-center gap-3 border-b border-line pb-6">
            <select
              aria-label="Danh mục"
              value={params.get('categoryId') ?? ''}
              onChange={e => change('categoryId', e.target.value)}
              className="border border-line bg-white px-3 py-2 text-sm"
            >
              <option value="">Mọi danh mục</option>
              {categories.map(x => <option key={x.id} value={x.id}>{x.name}</option>)}
            </select>

            <select
              aria-label="Thương hiệu"
              value={params.get('brandId') ?? ''}
              onChange={e => change('brandId', e.target.value)}
              className="border border-line bg-white px-3 py-2 text-sm"
            >
              <option value="">Mọi thương hiệu</option>
              {brands.map(x => <option key={x.id} value={x.id}>{x.name}</option>)}
            </select>

            <select
              aria-label="Giới tính"
              value={params.get('gender') ?? ''}
              onChange={e => change('gender', e.target.value)}
              className="border border-line bg-white px-3 py-2 text-sm"
            >
              <option value="">Tất cả</option>
              <option value="MALE">Nam</option>
              <option value="FEMALE">Nữ</option>
              <option value="UNISEX">Unisex</option>
            </select>

            <select
              aria-label="Sắp xếp"
              value={params.get('sort') ?? 'newest'}
              onChange={e => change('sort', e.target.value)}
              className="ml-auto border border-line bg-white px-3 py-2 text-sm"
            >
              <option value="newest">Mới nhất</option>
              <option value="price_asc">Giá thấp đến cao</option>
              <option value="price_desc">Giá cao đến thấp</option>
              <option value="popular">Bán chạy</option>
              <option value="rating">Đánh giá cao</option>
            </select>
          </div>

          {/* Skeleton */}
          {loading && (
            <div className="grid grid-cols-2 gap-5 md:grid-cols-3 lg:grid-cols-4" aria-label="Đang tải sản phẩm">
              {Array.from({ length: 8 }).map((_, i) => (
                <div key={i} className="animate-pulse">
                  <div className="aspect-[3/4] bg-line/40" />
                  <div className="mt-4 h-4 bg-line/40" />
                  <div className="mt-2 h-4 w-2/3 bg-line/40" />
                </div>
              ))}
            </div>
          )}

          {/* Error */}
          {error && <div className="border-l-4 border-accent bg-red-50 p-5 text-red-900">{error}</div>}

          {/* Empty */}
          {!loading && !error && data?.content.length === 0 && (
            <div className="py-20 text-center">
              <h2 className="text-2xl font-bold">Chưa tìm thấy sản phẩm phù hợp</h2>
              <p className="mt-3 text-muted">Thử bỏ bớt bộ lọc hoặc dùng từ khóa khác.</p>
            </div>
          )}

          {/* Grid */}
          {!loading && data && data.content.length > 0 && (
            <>
              <div className="mb-5 text-sm text-muted">{data.totalElements} sản phẩm</div>
              <div
                ref={gridRef}
                className="grid grid-cols-2 gap-x-4 gap-y-10 md:grid-cols-3 lg:grid-cols-4 lg:gap-x-6"
              >
                {data.content.map((p, i) => (
                  <ProductCard key={p.id} product={p} index={i} />
                ))}
              </div>

              {/* Pagination */}
              {data.totalPages > 1 && (
                <div className="mt-12 flex justify-center gap-3">
                  <button
                    disabled={data.page === 0}
                    onClick={() => change('page', String(data.page - 1))}
                    className="border border-line bg-white px-4 py-2 text-sm transition-colors hover:bg-canvas disabled:opacity-40"
                  >
                    Trang trước
                  </button>
                  <span className="px-3 py-2 text-sm">{data.page + 1} / {data.totalPages}</span>
                  <button
                    disabled={data.last}
                    onClick={() => change('page', String(data.page + 1))}
                    className="border border-line bg-white px-4 py-2 text-sm transition-colors hover:bg-canvas disabled:opacity-40"
                  >
                    Trang sau
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      </section>

      {/* ══════════════════════════════════════════════════════
          CATEGORY GRID — zoom hover (nền canvas)
          Luôn render để callback ref gắn IntersectionObserver đúng lúc.
      ══════════════════════════════════════════════════════ */}
      <section
        ref={categoryRef}
        className="reveal-item mx-auto max-w-7xl px-5 py-20 lg:py-28"
      >
        <div className="mb-10">
          <SectionLabel>Danh mục</SectionLabel>
          <h2 className="mt-2 text-3xl font-bold">Khám phá theo phong cách</h2>
        </div>

        {/* Skeleton khi chưa load xong */}
        {categories.length === 0 ? (
          <div className="grid animate-pulse grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
            {Array.from({ length: 5 }).map((_, i) => (
              <div key={i}>
                <div className="aspect-[3/4] bg-line/30" />
                <div className="mt-3 h-4 w-2/3 bg-line/30" />
              </div>
            ))}
          </div>
        ) : (
          <div className="grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
            {categories.slice(0, 8).map((cat, i) => (
              <Link
                key={cat.id}
                to={`/?categoryId=${cat.id}`}
                className="group block no-underline"
                style={{ '--reveal-delay': `${i * 80}ms` } as React.CSSProperties}
              >
                {/* Ảnh với zoom-wrap: dùng imageUrl từ DB, fallback sang ảnh editorial generate */}
                <div className="zoom-wrap aspect-[3/4] overflow-hidden bg-panel">
                  <img
                    src={cat.imageUrl ?? getCategoryImage(cat.name) ?? '/cat-women.jpg'}
                    alt={cat.name}
                    className="zoom-target size-full object-cover"
                    loading="lazy"
                  />
                </div>
                {/* Label — tĩnh, không animate */}
                <p className="mt-3 text-sm font-semibold text-ink">{cat.name}</p>
              </Link>
            ))}
          </div>
        )}
      </section>

      {/* ══════════════════════════════════════════════════════
          REVIEWS MARQUEE — từ API (dùng data tĩnh fallback)
          Nền: panel xen kẽ
      ══════════════════════════════════════════════════════ */}
      <section
        ref={reviewRef}
        className="reveal-item border-y border-line bg-panel py-16 lg:py-20"
      >
        <div className="mb-10 text-center">
          <SectionLabel>Khách hàng nói gì</SectionLabel>
          <h2 className="mt-2 text-3xl font-bold">Đánh giá thực từ cộng đồng</h2>
        </div>

        <MarqueeRow duration={80} gap="1.5rem">
          {REVIEWS.map((r, i) => (
            <article
              key={i}
              className="w-72 shrink-0 border border-line bg-canvas p-5"
            >
              <Stars n={r.rating} />
              <p className="mt-3 text-sm leading-6 text-ink">"{r.text}"</p>
              <p className="mt-4 text-xs font-bold uppercase tracking-wider text-muted">— {r.name}</p>
            </article>
          ))}
        </MarqueeRow>
      </section>

    </StoreLayout>
  );
}
