import { useCallback, useEffect, useState } from 'react'
import { adminCatalogApi } from '../api/catalog'
import type { Brand, Category, Tag } from '../types/catalog'
import { catalogError } from '../components/catalog/catalogForm'

export function useCatalogReferences() {
  const [references, setReferences] = useState<{ categories: Category[]; brands: Brand[]; tags: Tag[] }>({ categories: [], brands: [], tags: [] })
  const [error, setError] = useState(''), [loading, setLoading] = useState(true)
  const reload = useCallback(async () => {
    setError('')
    try {
      const [categories, brands, tags] = await Promise.all([adminCatalogApi.categories(), adminCatalogApi.brands(), adminCatalogApi.tags()])
      setReferences({ categories, brands, tags })
    } catch (cause) { setError(catalogError(cause)); throw cause }
    finally { setLoading(false) }
  }, [])
  useEffect(() => { void reload().catch(() => {}) }, [reload])
  return { ...references, error, loading, reload }
}
