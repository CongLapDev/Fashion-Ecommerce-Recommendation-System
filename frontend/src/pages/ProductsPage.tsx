import { useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { StoreLayout } from '../components/StoreLayout';
import { ProductCard } from '../components/ProductCard';
import { getErrorMessage } from '../utils/errors.js';
import { useScrollReveal } from '../hooks/useScrollReveal';
import type { Brand, Category, Page, Product } from '../types/catalog';

function SectionLabel({ children }: { children: string }) {
  return (
    <p className="eyebrow" style={{ marginBottom: 0 }}>
      {children}
    </p>
  );
}

export function ProductsPage() {
  const [params, setParams] = useSearchParams();
  const [data, setData] = useState<Page<Product> | null>(null);
  const [categories, setCategories] = useState<Category[]>([]);
  const [brands, setBrands] = useState<Brand[]>([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const resultsTopRef = useRef<HTMLDivElement>(null);
  const gridRef = useScrollReveal<HTMLDivElement>(0.08);

  const query = params.toString();
  const searchParam = params.get('q') ?? '';
  const requestedSort = params.get('sort');
  const activeSort = requestedSort === 'best-selling'
    ? 'popular'
    : requestedSort ?? (searchParam ? 'relevance' : 'newest');

  useEffect(() => {
    Promise.all([catalogApi.categories(), catalogApi.brands()])
      .then(([c, b]) => {
        setCategories(c);
        setBrands(b);
      })
      .catch((e) => setError(getErrorMessage(e)));
  }, []);

  useEffect(() => {
    setLoading(true);
    setError('');
    catalogApi
      .products(query)
      .then((res) => {
        setData(res);
      })
      .catch((e) => setError(getErrorMessage(e)))
      .finally(() => {
        setLoading(false);
      });
  }, [query]);

  useEffect(() => {
    if (window.location.hash === '#products' && resultsTopRef.current && !loading) {
      const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
      resultsTopRef.current.scrollIntoView({
        behavior: prefersReducedMotion ? 'auto' : 'smooth',
        block: 'start',
      });
    }
  }, [loading]);

  // Contextual Heading calculation
  const title = useMemo(() => {
    if (searchParam) {
      return `Kết quả tìm kiếm cho "${searchParam}"`;
    }
    const catId = params.get('categoryId');
    if (catId) {
      const foundCat = categories.find((c) => c.id === catId);
      if (foundCat) return foundCat.name;
    }
    const gender = params.get('gender');
    if (gender === 'MALE') return 'Thời trang nam';
    if (gender === 'FEMALE') return 'Thời trang nữ';
    if (gender === 'UNISEX') return 'Thời trang Unisex';

    const sort = params.get('sort');
    if (sort === 'popular') return 'Sản phẩm bán chạy';
    if (sort === 'newest') return 'Sản phẩm mới nhất';
    if (sort === 'rating') return 'Sản phẩm đánh giá cao';

    return 'Tất cả sản phẩm';
  }, [searchParam, params, categories]);

  function changeFilter(name: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(name, value);
    else next.delete(name);
    if (name !== 'page') next.delete('page');
    setParams(next);
    scrollToResultsTop();
  }

  function clearSearch() {
    const next = new URLSearchParams(params);
    next.delete('q');
    next.delete('page');
    if (next.get('sort') === 'relevance') next.delete('sort');
    setParams(next);
    scrollToResultsTop();
  }

  function scrollToResultsTop() {
    if (resultsTopRef.current) {
      const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
      resultsTopRef.current.scrollIntoView({
        behavior: prefersReducedMotion ? 'auto' : 'smooth',
        block: 'start',
      });
    }
  }

  return (
    <StoreLayout>
      <div ref={resultsTopRef} id="products" className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8 lg:py-12">
        {/* Header bar with contextual title & active search indicator */}
        <div className="mb-6 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <SectionLabel>Cửa hàng</SectionLabel>
            <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink sm:text-3xl md:text-4xl">
              {title}
            </h1>
          </div>

          {searchParam && (
            <div className="flex items-center gap-2 self-start rounded-full border border-line bg-surface px-3.5 py-1.5 text-sm text-ink sm:self-auto">
              <span>
                Từ khóa: <strong className="font-semibold">"{searchParam}"</strong>
              </span>
              <span className="text-xs text-muted">
                ({data?.totalElements ?? 0} kết quả)
              </span>
              <button
                type="button"
                onClick={clearSearch}
                className="ml-1 inline-flex h-5 w-5 items-center justify-center rounded-full text-xs text-muted hover:bg-neutral-200 hover:text-ink transition-colors"
                title="Xóa từ khóa tìm kiếm"
                aria-label="Xóa từ khóa tìm kiếm"
              >
                ✕
              </button>
            </div>
          )}
        </div>

        {/* Filters and Sort Controls */}
        <div className="mb-8 flex flex-wrap items-center gap-3 border-b border-line pb-5">
          <select
            aria-label="Lọc theo danh mục"
            value={params.get('categoryId') ?? ''}
            onChange={(e) => changeFilter('categoryId', e.target.value)}
            className="border border-line bg-white px-3 py-2 text-sm text-ink outline-none"
          >
            <option value="">Tất cả danh mục</option>
            {Array.isArray(categories) && categories.map((x) => (
              <option key={x.id} value={x.id}>
                {x.name}
              </option>
            ))}
          </select>

          <select
            aria-label="Lọc theo thương hiệu"
            value={params.get('brandId') ?? ''}
            onChange={(e) => changeFilter('brandId', e.target.value)}
            className="border border-line bg-white px-3 py-2 text-sm text-ink outline-none"
          >
            <option value="">Tất cả thương hiệu</option>
            {Array.isArray(brands) && brands.map((x) => (
              <option key={x.id} value={x.id}>
                {x.name}
              </option>
            ))}
          </select>

          <select
            aria-label="Lọc theo giới tính"
            value={params.get('gender') ?? ''}
            onChange={(e) => changeFilter('gender', e.target.value)}
            className="border border-line bg-white px-3 py-2 text-sm text-ink outline-none"
          >
            <option value="">Giới tính: Tất cả</option>
            <option value="MALE">Nam</option>
            <option value="FEMALE">Nữ</option>
            <option value="UNISEX">Unisex</option>
          </select>

          <select
            aria-label="Sắp xếp sản phẩm"
            value={activeSort}
            onChange={(e) => changeFilter('sort', e.target.value)}
            className="ml-auto border border-line bg-white px-3 py-2 text-sm text-ink outline-none"
          >
            {searchParam && <option value="relevance">Phù hợp nhất</option>}
            <option value="newest">Mới nhất</option>
            <option value="popular">Bán chạy nhất</option>
            <option value="rating">Đánh giá cao</option>
            <option value="price_asc">Giá: Thấp đến cao</option>
            <option value="price_desc">Giá: Cao đến thấp</option>
          </select>
        </div>

        {/* Aria-live region announcing result count */}
        <div className="sr-only" aria-live="polite" role="status">
          {loading ? 'Đang tải danh sách sản phẩm' : `${data?.totalElements ?? 0} sản phẩm tìm thấy`}
        </div>

        {/* Skeletons */}
        {loading && (
          <div className="grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4" aria-label="Đang tải sản phẩm">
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
        {error && <div className="border-l-4 border-accent bg-red-50 p-4 text-red-900">{error}</div>}

        {/* Empty state */}
        {!loading && !error && data?.content.length === 0 && (
          <div className="py-20 text-center">
            <h2 className="text-2xl font-bold text-ink">Chưa tìm thấy sản phẩm phù hợp</h2>
            <p className="mt-3 text-muted">
              Thử tìm kiếm với từ khóa khác hoặc điều chỉnh các bộ lọc.
            </p>
            <button
              onClick={() => setParams(new URLSearchParams())}
              className="mt-6 border border-line bg-white px-5 py-2.5 text-xs font-bold uppercase tracking-wider text-ink hover:bg-canvas"
            >
              Xóa toàn bộ bộ lọc
            </button>
          </div>
        )}

        {/* Product grid & count */}
        {!loading && data && data.content.length > 0 && (
          <>
            <div className="mb-4 text-xs font-medium text-muted">
              Hiển thị {data.totalElements} sản phẩm
            </div>

            <div
              ref={gridRef}
              className="grid grid-cols-2 gap-x-4 gap-y-10 md:grid-cols-3 lg:grid-cols-4 lg:gap-x-6"
            >
              {data.content.map((p, i) => (
                <ProductCard key={p.id} product={p} index={i} />
              ))}
            </div>

            {/* Pagination controls */}
            {data.totalPages > 1 && (
              <nav aria-label="Phân trang sản phẩm" className="mt-12 flex justify-center gap-2">
                <button
                  disabled={data.page === 0}
                  onClick={() => changeFilter('page', String(data.page - 1))}
                  className="border border-line bg-white px-4 py-2 text-xs font-semibold text-ink transition-colors hover:bg-canvas disabled:opacity-40"
                  aria-label="Trang trước"
                >
                  ← Trước
                </button>
                <span className="flex items-center px-3 py-2 text-xs font-medium text-muted">
                  Trang {data.page + 1} / {data.totalPages}
                </span>
                <button
                  disabled={data.last}
                  onClick={() => changeFilter('page', String(data.page + 1))}
                  className="border border-line bg-white px-4 py-2 text-xs font-semibold text-ink transition-colors hover:bg-canvas disabled:opacity-40"
                  aria-label="Trang sau"
                >
                  Sau →
                </button>
              </nav>
            )}
          </>
        )}
      </div>
    </StoreLayout>
  );
}
