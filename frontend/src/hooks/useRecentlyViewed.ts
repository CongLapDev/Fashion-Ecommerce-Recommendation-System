import { useEffect, useState } from 'react'
import { useAuth } from '../auth/auth-context'
import { catalogApi } from '../api/catalog'
import { fetchRecentlyViewed } from '../api/recentlyViewed'
import { mergeRecentlyViewed, readRecentlyViewed, RECENTLY_VIEWED_CHANGED, type ViewedProduct } from '../utils/recentlyViewed'
import type { Product } from '../types/catalog'

type HistoryCards = { products: Product[]; availableProductIds: string[] }
export function useRecentlyViewed() {
  const auth = useAuth()
  const identity = auth.authenticated ? auth.userId : null
  const [version, setVersion] = useState(0)
  const key = JSON.stringify([identity, auth.authenticated, version])
  const [settled, setSettled] = useState<{ key: string; data: HistoryCards } | null>(null)
  useEffect(() => {
    const changed = () => setVersion(value => value + 1)
    const storage = (event: StorageEvent) => { if (event.key === null || event.key === `hcl_recently_viewed:${identity ?? 'guest'}`) changed() }
    window.addEventListener(RECENTLY_VIEWED_CHANGED, changed)
    window.addEventListener('storage', storage)
    return () => { window.removeEventListener(RECENTLY_VIEWED_CHANGED, changed); window.removeEventListener('storage', storage) }
  }, [identity])
  useEffect(() => {
    if (!auth.ready) return
    const abort = new AbortController()
    const local = readRecentlyViewed(identity)
    async function hydrate(history: ViewedProduct[]) {
      const cards = history.length ? await catalogApi.cards(history.map(item => item.productId), abort.signal).catch(() => ({ products: [], availableProductIds: [] })) : { products: [], availableProductIds: [] }
      if (abort.signal.aborted) return
      const byId = new Map(cards.products.map(product => [product.id, product]))
      const products = history.flatMap(item => { const product = byId.get(item.productId); return product ? [product] : [] }).slice(0, 8)
      setSettled({ key, data: { products, availableProductIds: cards.availableProductIds } })
    }
    async function load() {
      const serverRequest = identity ? fetchRecentlyViewed(abort.signal).catch(() => []) : Promise.resolve([])
      await hydrate(local)
      const server = await serverRequest
      if (abort.signal.aborted) return
      const history = mergeRecentlyViewed(local, Array.isArray(server) ? server : [])
      if (JSON.stringify(history.map(item => item.productId)) !== JSON.stringify(local.map(item => item.productId))) await hydrate(history)
    }
    void load()
    return () => abort.abort()
  }, [identity, key, auth.ready])
  return settled?.key === key ? settled.data : { products: [], availableProductIds: [] }
}
