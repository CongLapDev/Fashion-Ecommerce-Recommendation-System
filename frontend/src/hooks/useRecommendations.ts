import { useEffect, useRef, useState } from 'react'
import { fetchRecommendations, type RecommendationResult } from '../api/recommendation'
import { getSessionId } from '../api/session'

export function useRecommendations(excludeProductId?: string, enabled = true, identity: string | null = null,
  contextProductId?: string) {
  const key = JSON.stringify([excludeProductId ?? '', contextProductId ?? '', identity, getSessionId()])
  const request = useRef<{ key: string; promise: Promise<RecommendationResult> } | null>(null)
  const [settled, setSettled] = useState<{ key: string; data: RecommendationResult | null } | null>(null)

  useEffect(() => {
    if (!enabled) return
    let active = true
    // Reuse the in-flight request during React StrictMode's effect replay.
    if (request.current?.key !== key) {
      request.current = { key, promise: fetchRecommendations({ excludeProductId, contextProductId }) }
    }
    request.current.promise.then(
      data => { if (active) setSettled({ key, data }) },
      () => { if (active) setSettled({ key, data: null }) },
    )
    return () => { active = false }
  }, [excludeProductId, contextProductId, key, enabled])

  const loading = !enabled || settled?.key !== key
  const data = loading ? null : settled?.data
  const productIds = [...new Set(data?.recommendations.map(item => item.productId) ?? [])]
    .filter(id => id !== excludeProductId)
  const error = !loading && settled?.data === null && settled?.key === key
  return { productIds, source: data?.source ?? null, telemetryResponse: data ?? null, loading, error,
    empty: !loading && !error && productIds.length === 0 }
}
