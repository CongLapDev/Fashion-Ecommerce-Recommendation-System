import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { StoreLayout } from '../components/StoreLayout';
import { ProductCard } from '../components/ProductCard';
import { RecommendationSection } from '../components/RecommendationSection';
import { MarqueeRow } from '../components/MarqueeRow';
import { getErrorMessage } from '../utils/errors.js';
import { useScrollReveal } from '../hooks/useScrollReveal';
import type { Brand, Category, Product } from '../types/catalog';

/* ─── Dữ liệu tĩnh cho các marketing block ──────────────────────────── */
const FALLBACK_BENEFITS = [
  { icon: '✦', label: 'Hàng chính hãng 100%' },
  { icon: '✦', label: 'Đổi trả trong 30 ngày' },
  { icon: '✦', label: 'Vải thiên nhiên bền vững' },
  { icon: '✦', label: 'Giao toàn quốc 2–3 ngày' },
  { icon: '✦', label: 'Sản xuất tại Việt Nam' },
  { icon: '✦', label: 'Không chất độc hại OEKO-TEX' },
];

const FEATURED_CATEGORY_SLUGS = [
  'ao-thun-nam',
  'ao-so-mi-nam',
  'quan-dai-nam',
  'dam-nu',
  'chan-vay',
  'phu-kien-thoi-trang-nam',
];

const CATEGORY_LABELS: Record<string, string> = {
  'ao-thun-nam': 'Áo thun',
  'ao-so-mi-nam': 'Sơ mi',
  'quan-dai-nam': 'Quần',
  'dam-nu': 'Đầm',
  'chan-vay': 'Chân váy',
  'phu-kien-thoi-trang-nam': 'Phụ kiện',
};

const CATEGORY_CUTOUTS: Record<string, string> = {
  'ao-thun-nam': '/generated/category-tshirt-cutout.png',
  'ao-so-mi-nam': '/generated/category-shirt-cutout.png',
  'quan-dai-nam': '/generated/category-trousers-cutout.png',
  'dam-nu': '/generated/category-dress-cutout.png',
  'chan-vay': '/generated/category-skirt-cutout.png',
  'phu-kien-thoi-trang-nam': '/generated/category-accessories-cutout.png',
};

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

function Stars({ n }: { n: number }) {
  return (
    <span className="text-xs text-earth" aria-label={`${n} sao`}>
      {'★'.repeat(n)}{'☆'.repeat(5 - n)}
    </span>
  );
}

function SectionLabel({ children }: { children: string }) {
  return (
    <p className="eyebrow" style={{ marginBottom: 0 }}>
      {children}
    </p>
  );
}

function resolveCategoryImage(cat: Category): string {
  return CATEGORY_CUTOUTS[cat.slug] ?? cat.imageUrl ?? getCategoryFallback(cat.slug);
}

function getCategoryFallback(slug: string): string {
  if (slug.includes('men') || slug.includes('nam')) return '/cat-men.jpg';
  if (slug.includes('dam') || slug.includes('dress') || slug.includes('nu') || slug.includes('women')) return '/cat-women.jpg';
  if (slug.includes('chan-vay') || slug.includes('skirt')) return '/cat-skirts.jpg';
  if (slug.includes('phu-kien') || slug.includes('accessories')) return '/cat-accessories.jpg';
  return '/cat-women.jpg';
}

function selectFeaturedCategories(categories: Category[]): Category[] {
  const categoriesBySlug = new Map(categories.map((category) => [category.slug, category]));
  return FEATURED_CATEGORY_SLUGS
    .map((slug) => categoriesBySlug.get(slug))
    .filter((category): category is Category => Boolean(category));
}

export function HomePage() {
  const [newestProducts, setNewestProducts] = useState<Product[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [brands, setBrands] = useState<Brand[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const featuredCategories = selectFeaturedCategories(categories);

  /* Scroll-reveal refs */
  const benefitRef = useScrollReveal<HTMLElement>();
  const productPreviewRef = useScrollReveal<HTMLElement>();
  const featureRef = useScrollReveal<HTMLElement>();
  const categoryRef = useScrollReveal<HTMLElement>();
  const reviewRef = useScrollReveal<HTMLElement>();
  const gridRef = useScrollReveal<HTMLDivElement>(0.08);

  useEffect(() => {
    Promise.all([
      catalogApi.products('size=8&sort=newest'),
      catalogApi.categories(),
      catalogApi.brands(),
    ])
      .then(([prodPage, cats, brs]) => {
        setNewestProducts(prodPage.content);
        setCategories(cats);
        setBrands(brs);
      })
      .catch((err) => setError(getErrorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  return (
    <StoreLayout>
      {/* ══════════════════════════════════════════════════════
          HERO — Gọn gàng, cho phép nhìn thấy sản phẩm ở viewport 1366x768
      ══════════════════════════════════════════════════════ */}
      <section className="relative overflow-hidden border-b border-line bg-canvas">
        <div className="mx-auto max-w-7xl px-4 py-5 sm:px-6 md:py-6 lg:px-8">
          <div className="grid items-center gap-6 md:grid-cols-[1.1fr_1.3fr] lg:gap-10">
            {/* Cột trái: Văn bản & CTA (40-45%) */}
            <div className="flex flex-col justify-center">
              <SectionLabel>Phong cách mỗi ngày</SectionLabel>
              <h1 className="mt-2 text-2xl font-bold tracking-tight text-ink sm:text-3xl lg:text-4xl lg:leading-tight">
                Thời trang hợp nhịp sống Việt
              </h1>
              <p className="mt-2.5 max-w-lg text-sm leading-relaxed text-muted sm:text-base">
                Những thiết kế dễ mặc, dễ phối và phù hợp từ công sở đến phố thị.
              </p>
              <div className="mt-4 flex flex-wrap items-center gap-3">
                <Link
                  to="/products?sort=newest"
                  className="hero-cta bg-primary px-5 py-2.5 text-xs font-bold uppercase tracking-wider text-white transition-colors hover:bg-primary-dark"
                >
                  Khám phá ngay
                </Link>
                <Link
                  to="/products?sort=popular"
                  className="inline-block border border-ink px-5 py-2.5 text-xs font-bold uppercase tracking-wider text-ink no-underline transition-colors hover:bg-ink hover:text-white"
                >
                  Sản phẩm bán chạy
                </Link>
              </div>
            </div>

            {/* Cột phải: Editorial Campaign Visual (55-60%) */}
            <div className="relative aspect-[16/10] max-h-[300px] overflow-hidden bg-panel sm:aspect-[3/2] md:aspect-[16/10]">
              <picture>
                <source
                  media="(max-width: 640px)"
                  srcSet="/generated/home-hero-fashion-mobile.webp"
                  type="image/webp"
                />
                <img
                  src="/generated/home-hero-fashion.webp"
                  alt="Bộ sưu tập thời trang thường nhật phong cách Việt Nam hiện đại của HCL Fashion"
                  className="h-full w-full object-cover object-right-top transition-transform duration-700 ease-out hover:scale-102"
                  loading="eager"
                />
              </picture>
            </div>
          </div>
        </div>
      </section>

      {/* ══════════════════════════════════════════════════════
          BRAND / BENEFIT STRIP
      ══════════════════════════════════════════════════════ */}
      <section
        ref={benefitRef}
        className="reveal-item border-b border-line bg-white py-3.5"
        aria-label="Thương hiệu và cam kết"
      >
        <MarqueeRow
          duration={85}
          gap="3.5rem"
          ariaLabel="Các thương hiệu và cam kết của HCL Fashion"
          showControls
          className="pr-24"
        >
          {brands.length > 0
            ? brands.map((b) => (
                <span
                  key={b.id}
                  className="flex items-center gap-2 whitespace-nowrap text-xs font-bold uppercase tracking-[0.12em] text-ink"
                >
                  <span className="text-primary" aria-hidden="true">✦</span>
                  {b.name}
                </span>
              ))
            : FALLBACK_BENEFITS.map((b, i) => (
                <span
                  key={i}
                  className="flex items-center gap-2 whitespace-nowrap text-xs font-bold uppercase tracking-[0.12em] text-ink"
                >
                  <span className="text-primary" aria-hidden="true">{b.icon}</span>
                  {b.label}
                </span>
              ))}
        </MarqueeRow>
      </section>

      <section
        ref={categoryRef}
        className="reveal-item border-b border-line bg-canvas py-4 sm:py-5"
        aria-label="Danh mục sản phẩm nổi bật"
      >
        <div className="mx-auto max-w-7xl rounded-[2rem] bg-white px-4 py-4 shadow-[0_8px_30px_rgba(41,38,31,0.06)] sm:px-6 sm:py-5 lg:px-8">
          {categories.length === 0 ? (
            <div className="flex justify-center gap-5 overflow-hidden" aria-hidden="true">
              {Array.from({ length: 6 }).map((_, index) => (
                <div key={index} className="w-24 shrink-0 animate-pulse sm:w-28 lg:w-32">
                  <div className="aspect-square rounded-full bg-line/30" />
                  <div className="mx-auto mt-2 h-3 w-14 bg-line/30" />
                </div>
              ))}
            </div>
          ) : (
            <nav aria-label="Danh mục sản phẩm nổi bật">
              <div className="flex snap-x snap-mandatory gap-5 overflow-x-auto px-1 pb-1 sm:gap-7 lg:justify-around lg:overflow-visible">
                {featuredCategories.map((cat, index) => (
                  <Link
                    key={cat.id}
                    to={`/products?categoryId=${cat.id}#products`}
                    className="group w-24 shrink-0 snap-start text-center text-ink no-underline sm:w-28 lg:w-32"
                    aria-label={`Xem danh mục ${CATEGORY_LABELS[cat.slug] ?? cat.name}`}
                  >
                    <span className="block aspect-square overflow-hidden rounded-full border border-line/70 bg-[#f2eee8] p-2 transition-colors group-hover:border-primary group-focus-visible:border-primary sm:p-2.5">
                      <img
                        src={resolveCategoryImage(cat)}
                        alt=""
                        width="384"
                        height="384"
                        className="h-full w-full object-contain transition-transform duration-500 group-hover:scale-105"
                        loading={index < 4 ? 'eager' : 'lazy'}
                        onError={(event) => {
                          const fallback = getCategoryFallback(cat.slug);
                          if (event.currentTarget.src !== fallback) event.currentTarget.src = fallback;
                        }}
                      />
                    </span>
                    <span className="mt-2.5 block text-xs font-bold leading-tight text-ink transition-colors group-hover:text-primary sm:text-sm">
                      {CATEGORY_LABELS[cat.slug] ?? cat.name}
                    </span>
                  </Link>
                ))}
              </div>
            </nav>
          )}
        </div>
      </section>

      {/* ══════════════════════════════════════════════════════
          PRODUCT PREVIEW — Hiển thị ngay sau hero, không lặp tiêu đề lớn
      ══════════════════════════════════════════════════════ */}
      <section
        ref={productPreviewRef}
        id="products"
        className="reveal-item bg-white py-6 sm:py-8"
      >
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
          <div className="mb-4 flex items-center justify-between border-b border-line pb-3">
            <div className="flex items-center gap-2 sm:gap-3">
              <h2 className="text-base font-bold uppercase tracking-wider text-ink sm:text-lg">
                Thiết kế mới nhất
              </h2>
              <span className="hidden text-xs text-muted sm:inline">— Bộ sưu tập tuyển chọn</span>
            </div>
            <Link
              to="/products"
              className="text-xs font-bold uppercase tracking-wider text-primary hover:underline"
            >
              Xem tất cả sản phẩm →
            </Link>
          </div>

          {/* Skeletons */}
          {loading && (
            <div className="grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4">
              {Array.from({ length: 8 }).map((_, i) => (
                <div key={i} className="animate-pulse">
                  <div className="aspect-[3/4] bg-line/40" />
                  <div className="mt-3 h-4 bg-line/40" />
                  <div className="mt-2 h-4 w-2/3 bg-line/40" />
                </div>
              ))}
            </div>
          )}

          {/* Error */}
          {error && <div className="border-l-4 border-accent bg-red-50 p-4 text-red-900">{error}</div>}

          {/* Product grid */}
          {!loading && !error && newestProducts.length > 0 && (
            <div
              ref={gridRef}
              className="grid grid-cols-2 gap-x-4 gap-y-10 md:grid-cols-3 lg:grid-cols-4 lg:gap-x-6"
            >
              {newestProducts.map((p, i) => (
                <ProductCard key={p.id} product={p} index={i} />
              ))}
            </div>
          )}

          {/* Bottom link to full catalog */}
          <div className="mt-10 text-center">
            <Link
              to="/products"
              className="inline-block border border-line bg-canvas px-8 py-3 text-xs font-bold uppercase tracking-wider text-ink transition-colors hover:bg-ink hover:text-white"
            >
              Xem tất cả sản phẩm ({newestProducts.length > 0 ? 'Toàn bộ danh mục' : 'Khám phá'}) →
            </Link>
          </div>
        </div>
      </section>

      {/* ══════════════════════════════════════════════════════
          FEATURE SECTION — 3 cột giá trị
      ══════════════════════════════════════════════════════ */}
      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <RecommendationSection />
      </div>
      <section
        ref={featureRef}
        className="reveal-item mx-auto max-w-7xl px-4 py-16 sm:px-6 lg:px-8 lg:py-24"
      >
        <div className="mb-10 text-center">
          <SectionLabel>Tại sao chọn HCL Fashion</SectionLabel>
          <h2 className="mt-2 text-2xl font-bold text-ink sm:text-3xl">Được làm với tâm huyết</h2>
        </div>

        <div className="grid gap-8 md:grid-cols-3">
          {FEATURES.map((f, i) => (
            <article
              key={i}
              className="group"
              style={{ '--reveal-delay': `${i * 120}ms` } as React.CSSProperties}
            >
              <div className="aspect-[4/3] overflow-hidden bg-panel">
                <img
                  src={f.image}
                  alt={f.title}
                  className="h-full w-full object-cover transition-transform duration-700 ease-out group-hover:scale-105"
                  loading="lazy"
                />
              </div>
              <div className="mt-4">
                <h3 className="text-base font-bold text-ink">{f.title}</h3>
                <p className="mt-1.5 text-sm leading-relaxed text-muted">{f.desc}</p>
              </div>
            </article>
          ))}
        </div>
      </section>

      {/* ══════════════════════════════════════════════════════
          CUSTOMER REVIEWS
      ══════════════════════════════════════════════════════ */}
      <section
        ref={reviewRef}
        className="reveal-item border-y border-line bg-panel py-16 lg:py-20"
      >
        <div className="mb-8 text-center">
          <SectionLabel>Khách hàng nói gì</SectionLabel>
          <h2 className="mt-1 text-2xl font-bold text-ink sm:text-3xl">Đánh giá thực từ cộng đồng</h2>
        </div>

        <MarqueeRow
          duration={80}
          gap="1.5rem"
          ariaLabel="Đánh giá thực từ cộng đồng"
        >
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
