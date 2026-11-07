import { useCallback } from 'react'
import type { Product } from '../types/catalog'
import type { EventSource } from '../api/events'
import type { TelemetryPresentation } from '../api/recommendation'
import { useRecommendationTelemetry } from '../hooks/useRecommendationTelemetry'
import { ProductCard } from './ProductCard'

export function ProductRail({ title, products, presentation = null, popup = false, history = false, loading = false, source = 'recommendation', onNavigate, availableProductIds }: {
  title: string; products: Product[]; presentation?: TelemetryPresentation | null; popup?: boolean; history?: boolean
  loading?: boolean; source?: EventSource; onNavigate?: () => void; availableProductIds?: string[]
}) {
  const tracking = useRecommendationTelemetry(presentation)
  if (!loading && !products.length) return null
  return <section className="mt-10 sm:mt-14" aria-label={title} data-render-id={presentation?.renderId}>
    <h2 className="mb-6 text-xl font-semibold sm:text-2xl">{title}</h2>
    {loading ? <p className="text-sm text-muted" role="status">Đang tải sản phẩm…</p> : <div className={popup ? 'commerce-product-rail' : 'grid grid-cols-2 gap-x-4 gap-y-10 lg:grid-cols-4 lg:gap-x-6'}>
      {products.map((product, index) => <RailCard key={`${presentation?.renderId ?? ''}:${product.id}`} product={product} index={index}
        mode={popup ? 'compact' : history ? 'history' : 'default'} source={source} onNavigate={onNavigate}
        available={availableProductIds ? availableProductIds.includes(product.id) : undefined} observe={tracking.observe} click={tracking.click} />)}
    </div>}
  </section>
}

function RailCard({ product, index, mode, source, onNavigate, available, observe, click }: {
  product: Product; index: number; mode: 'compact' | 'history' | 'default'; source: EventSource
  onNavigate?: () => void; available?: boolean; observe: (id: string, element: HTMLElement | null) => void; click: (id: string) => void
}) {
  const ref = useCallback((node: HTMLDivElement | null) => observe(product.id, node), [observe, product.id])
  function track(target: EventTarget) { if (target instanceof Element && target.closest('a[href^="/products/"]')) click(product.id) }
  return <div ref={ref} data-product-id={product.id} onClickCapture={event => track(event.target)} onAuxClickCapture={event => { if (event.button === 1) track(event.target) }}>
    <ProductCard product={product} index={index} mode={mode} source={source} onNavigate={onNavigate} available={available} />
  </div>
}
