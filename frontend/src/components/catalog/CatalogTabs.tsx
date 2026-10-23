import { Link, useLocation } from 'react-router-dom'

export function CatalogTabs() {
  const location = useLocation()
  const active = location.pathname.endsWith('/references') ? new URLSearchParams(location.search).get('tab') ?? 'categories' : 'products'
  return <nav className="flex flex-wrap gap-2 border-b border-line pb-3" aria-label="Quản lý sản phẩm">
    {[[ 'products', 'Sản phẩm', '/admin/catalog' ], [ 'categories', 'Danh mục', '/admin/catalog/references?tab=categories' ],
      [ 'brands', 'Thương hiệu', '/admin/catalog/references?tab=brands' ], [ 'tags', 'Tag', '/admin/catalog/references?tab=tags' ]].map(([key, label, path]) =>
      <Link key={key} to={path} aria-current={active === key ? 'page' : undefined}
        className={`rounded-md px-4 py-2 text-sm font-semibold ${active === key ? 'bg-primary-soft text-primary' : 'text-muted hover:bg-panel'}`}>{label}</Link>)}
  </nav>
}
