import { useSearchParams } from 'react-router-dom'
import { adminCatalogApi } from '../api/catalog'
import { CatalogTabs } from '../components/catalog/CatalogTabs'
import { ReferenceManager } from '../components/catalog/ReferenceManager'
import { useCatalogReferences } from '../hooks/useCatalogReferences'

export function AdminCatalogReferencesPage() {
  const [params] = useSearchParams(), tab = params.get('tab') ?? 'categories'
  const { categories, brands, tags, loading, error, reload } = useCatalogReferences()
  return <main className="mx-auto max-w-7xl space-y-6 p-5 sm:p-8">
    <h1 className="text-3xl font-bold">Quản lý tham chiếu</h1><CatalogTabs />
    {error && <p role="alert" className="text-sm text-accent">{error} <button type="button" onClick={() => void reload().catch(() => {})} className="underline">Thử lại</button></p>}
    {loading ? <p role="status">Đang tải tham chiếu…</p> :
      tab === 'brands' ? <ReferenceManager key="brands" title="Thương hiệu" items={brands} save={adminCatalogApi.saveBrand} remove={adminCatalogApi.deleteBrand} reload={reload} /> :
      tab === 'tags' ? <ReferenceManager key="tags" title="Tag" items={tags} save={adminCatalogApi.saveTag} remove={adminCatalogApi.deleteTag} reload={reload} /> :
      <ReferenceManager key="categories" title="Danh mục" items={categories} categories={categories} save={adminCatalogApi.saveCategory} remove={adminCatalogApi.deleteCategory} reload={reload} />}
  </main>
}
