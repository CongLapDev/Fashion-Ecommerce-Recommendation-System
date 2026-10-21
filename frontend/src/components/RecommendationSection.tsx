import { useCallback, useEffect, useRef, useState } from 'react'
import { catalogApi } from '../api/catalog'
import { useAuth } from '../auth/auth-context'
import { useRecommendations } from '../hooks/useRecommendations'
import type { Product } from '../types/catalog'
import { ProductCard } from './ProductCard'
import { useRecommendationTelemetry } from '../hooks/useRecommendationTelemetry'

const grid = 'grid grid-cols-2 gap-x-4 gap-y-10 md:grid-cols-3 lg:grid-cols-4 lg:gap-x-6'

export function RecommendationSection({ excludeProductId, contextProductId, title }: {
  excludeProductId?: string; contextProductId?: string; title?: string
}) {
  const { ready, userId } = useAuth()
  const { productIds, source, telemetryResponse, loading, empty, error } = useRecommendations(excludeProductId, ready, userId, contextProductId)
  const tracking = useRecommendationTelemetry(telemetryResponse)
  const key = JSON.stringify(productIds)
  const request = useRef<{ key: string; promise: Promise<Product[]> } | null>(null)
  const [hydrated, setHydrated] = useState<{ key: string; products: Product[] } | null>(null)

  useEffect(() => {
    if (loading || empty || error) return
    let active = true
    if (request.current?.key !== key) {
      const ids: string[] = JSON.parse(key)
      request.current = {
        key,
        promise: Promise.allSettled(ids.map(id => catalogApi.detail(id))).then(results => results
          .flatMap(result => result.status === 'fulfilled' ? [result.value] : [])),
      }
    }
    request.current.promise.then(products => { if (active) setHydrated({ key, products }) })
    return () => { active = false }
  }, [key, loading, empty, error])

  if (empty || error) return null
  const pending = loading || hydrated?.key !== key
  const products = pending ? [] : hydrated?.products ?? []
  if (!pending && products.length === 0) return null
  const heading = title ?? (source === 'trending' ? 'Xu hướng' : 'Gợi ý cho bạn')

  return (
    <section className="py-12 lg:py-16" aria-label={heading} data-recommendation-source={source ?? undefined}>
      <div className="mb-8 flex items-center gap-3">
        <h2 className="text-2xl font-semibold tracking-tight lg:text-3xl">{heading}</h2>
        {title && source === 'trending' && <span className="text-xs text-gray-500">Xu hướng</span>}
      </div>
      {pending ? (
        <div className={grid} role="status" aria-label="Đang tải gợi ý">
          {Array.from({ length: 4 }, (_, index) => (
            <div key={index} className="animate-pulse" aria-hidden="true">
              <div className="aspect-[3/4] bg-gray-100" />
              <div className="mt-4 h-4 w-3/4 bg-gray-100" />
              <div className="mt-2 h-4 w-1/3 bg-gray-100" />
            </div>
          ))}
        </div>
      ) : (
        <div className={grid}>{products.map((product, index) => <TrackedCard key={`${telemetryResponse?.renderId ?? ''}:${product.id}`} product={product} index={index} observe={tracking.observe} click={tracking.click} />)}</div>
      )}
    </section>
  )
}

function TrackedCard({ product, index, observe, click }: { product: Product; index: number; observe: (id: string, element: HTMLElement | null) => void; click: (id: string) => void }) {
  const ref = useCallback((element: HTMLDivElement | null) => observe(product.id, element), [observe, product.id])
  const track = (target: EventTarget) => { if (target instanceof Element && target.closest('a[href^="/products/"]')) click(product.id) }
  return <div ref={ref} onClickCapture={event => track(event.target)} onAuxClickCapture={event => { if (event.button === 1) track(event.target) }}><ProductCard product={product} index={index} /></div>
}
