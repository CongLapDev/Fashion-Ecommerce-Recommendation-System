import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { ApiError } from '../api/client'
import { adminInventoryApi } from '../api/inventory'
import { InventoryEditDialog } from '../components/InventoryEditDialog'
import { getErrorMessage } from '../utils/errors.js'
import type { Page } from '../types/catalog'
import type { InventoryItem, InventoryUpdate } from '../types/inventory'

const pageSize = 20
const controlClass = 'rounded-md border border-line bg-white px-3 py-2 text-sm disabled:opacity-40'

function InventoryStatus({ item }: { item: InventoryItem }) {
  if (item.availableQuantity <= 0) {
    return <span className="rounded-full bg-red-100 px-2.5 py-1 text-xs font-semibold text-red-800">Hết hàng</span>
  }
  if (item.lowStock) {
    return <span className="rounded-full bg-amber-100 px-2.5 py-1 text-xs font-semibold text-amber-800">Sắp hết</span>
  }
  return <span className="rounded-full bg-emerald-100 px-2.5 py-1 text-xs font-semibold text-emerald-800">Ổn</span>
}

function variantLabel(item: InventoryItem) {
  const values = [item.color, item.size].filter(Boolean)
  return values.length ? values.join(' / ') : '—'
}

export function AdminInventoryPage() {
  const [params, setParams] = useSearchParams()
  const rawPage = Number(params.get('page') ?? 0), page = Number.isInteger(rawPage) && rawPage >= 0 ? rawPage : 0
  const query = params.get('q') ?? ''
  const variantId = params.get('variantId') ?? undefined
  const rawStatus = params.get('stockStatus'), stockStatus = rawStatus === 'LOW' || rawStatus === 'OUT_OF_STOCK' || rawStatus === 'HEALTHY' ? rawStatus : undefined
  const lowStock = !stockStatus && params.get('lowStock') === 'true', activeOnly = params.get('activeOnly') === 'true'
  const requestGeneration = useRef({ value: 0 })
  const [inventoryPage, setInventoryPage] = useState<Page<InventoryItem> | null>(null)
  const [searchInput, setSearchInput] = useState(query)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [editing, setEditing] = useState<InventoryItem | null>(null)
  const [dialogError, setDialogError] = useState('')
  const [saving, setSaving] = useState(false)

  const load = useCallback(async () => {
    const generation = ++requestGeneration.current.value
    setLoading(true)
    setError('')
    try {
      const result = await adminInventoryApi.list({
        page,
        size: pageSize,
        q: query || undefined,
        lowStock: lowStock || undefined,
        stockStatus,
        activeOnly: activeOnly || undefined,
        variantId,
      })
      if (generation === requestGeneration.current.value) setInventoryPage(result)
    } catch (cause) {
      if (generation === requestGeneration.current.value) setError(getErrorMessage(cause))
    } finally {
      if (generation === requestGeneration.current.value) setLoading(false)
    }
  }, [lowStock, page, query, stockStatus, activeOnly, variantId])

  useEffect(() => { const state = requestGeneration.current; void load(); return () => { state.value++ } }, [load])
  useEffect(() => { setSearchInput(query) }, [query])

  function changeFilters(values: Record<string, string | undefined>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      next.delete('page')
      Object.entries(values).forEach(([key, value]) => { if (value) next.set(key, value); else next.delete(key) })
      return next
    })
  }

  function submitSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    changeFilters({ q: searchInput.trim() || undefined })
  }

  function replaceItem(item: InventoryItem) {
    setInventoryPage(current => current ? {
      ...current,
      content: current.content.map(existing => existing.variantId === item.variantId ? item : existing),
    } : current)
  }

  async function updateInventory(value: InventoryUpdate) {
    if (!editing) return
    setSaving(true)
    setDialogError('')
    setNotice('')
    try {
      const updated = await adminInventoryApi.update(editing.variantId, value)
      replaceItem(updated)
      setEditing(null)
      setNotice(`Đã cập nhật tồn kho cho SKU ${updated.sku}.`)
      await load()
    } catch (cause) {
      setDialogError(getErrorMessage(cause))
      if (cause instanceof ApiError && cause.code === 'INVENTORY_VERSION_CONFLICT') {
        try {
          const refreshed = await adminInventoryApi.getByVariantId(editing.variantId)
          if (refreshed) {
            replaceItem(refreshed)
            setEditing(refreshed)
          }
        } catch (refreshCause) {
          setDialogError(getErrorMessage(refreshCause))
        }
      }
    } finally {
      setSaving(false)
    }
  }

  const items = inventoryPage?.content ?? []

  return (
    <section className="mx-auto max-w-7xl px-5 py-8">
      <header className="mb-7 flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-bold uppercase tracking-[.18em] text-accent">Quản trị vận hành</p>
          <h1 className="mt-2 font-display text-3xl font-bold">Tồn kho</h1>
          <p className="mt-2 text-sm text-muted">Theo dõi tồn thực, tồn đã giữ và ngưỡng cảnh báo theo từng SKU.</p>
        </div>
        <p className="text-sm text-muted"><strong className="text-ink">{inventoryPage?.totalElements ?? 0}</strong> SKU</p>
      </header>
      {variantId && <p className="mb-4 flex flex-wrap items-center gap-3 text-sm text-muted">Đang xem tồn kho của biến thể được chọn.
        <button type="button" className="font-semibold text-primary underline" onClick={() => changeFilters({ variantId: undefined })}>Xem toàn bộ tồn kho</button></p>}

      <div className="mb-5 rounded-lg border border-line bg-panel p-4">
        <form className="flex flex-wrap items-end gap-3" onSubmit={submitSearch}>
          <label className="min-w-60 flex-1 text-sm font-semibold">
            SKU hoặc tên sản phẩm
            <input className={`${controlClass} mt-1 w-full`} type="search" value={searchInput}
              onChange={event => setSearchInput(event.target.value)} placeholder="Ví dụ: SKU-001 hoặc Áo sơ mi" />
          </label>
          <button className="rounded-md bg-primary px-4 py-2 font-semibold text-white" type="submit">Tìm kiếm</button>
          <label className="text-sm font-semibold">Trạng thái tồn kho<select aria-label="Trạng thái tồn kho" className={`${controlClass} mt-1 block`} value={stockStatus ?? (lowStock ? 'LOW_OR_OUT' : '')} onChange={event => changeFilters({ stockStatus: event.target.value === 'LOW_OR_OUT' ? undefined : event.target.value || undefined, lowStock: event.target.value === 'LOW_OR_OUT' ? 'true' : undefined })}><option value="">Tất cả tồn kho</option><option value="LOW">Sắp hết hàng (còn hàng)</option><option value="OUT_OF_STOCK">Hết hàng</option><option value="HEALTHY">Tồn kho ổn định</option>{lowStock && <option value="LOW_OR_OUT">Sắp hết hoặc hết hàng</option>}</select></label>
          <label className={`${controlClass} flex items-center gap-2`}><input type="checkbox" checked={activeOnly} onChange={event => changeFilters({ activeOnly: event.target.checked ? 'true' : undefined })} />Chỉ SKU đang bán</label>
        </form>
      </div>

      {notice && <p className="mb-4 border-l-4 border-primary bg-primary-soft p-3" role="status">{notice}</p>}
      {error && (
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3 border-l-4 border-accent bg-red-50 p-3 text-red-900" role="alert">
          <span>{error}</span>
          <button className="font-semibold underline" onClick={() => void load()}>Thử lại</button>
        </div>
      )}

      {loading ? (
        <div className="rounded-lg border border-line bg-white p-10 text-center text-muted" role="status">Đang tải tồn kho…</div>
      ) : !error && items.length === 0 ? (
        <div className="rounded-lg border border-dashed border-line bg-white p-10 text-center">
          <h2 className="font-semibold">Không có SKU phù hợp</h2>
          <p className="mt-1 text-sm text-muted">Hãy đổi từ khóa hoặc điều chỉnh bộ lọc tồn kho.</p>
        </div>
      ) : !error && (
        <div className="overflow-x-auto rounded-lg border border-line bg-white">
          <table className="w-full min-w-[980px] border-collapse text-left text-sm">
            <thead className="bg-panel text-xs uppercase tracking-wide text-muted">
              <tr>
                <th className="px-4 py-3">SKU</th><th className="px-4 py-3">Sản phẩm</th>
                <th className="px-4 py-3">Màu / Size</th><th className="px-4 py-3 text-right">Tổng tồn</th>
                <th className="px-4 py-3 text-right">Đã giữ</th><th className="px-4 py-3 text-right">Khả dụng</th>
                <th className="px-4 py-3 text-right">Ngưỡng</th><th className="px-4 py-3">Trạng thái</th>
                <th className="px-4 py-3"><span className="sr-only">Thao tác</span></th>
              </tr>
            </thead>
            <tbody>
              {items.map(item => (
                <tr key={item.variantId} className="border-t border-line">
                  <td className="px-4 py-3 font-mono font-semibold">{item.sku}</td>
                  <td className="max-w-64 px-4 py-3"><span className="block truncate font-medium">{item.productName}</span>
                    {!item.variantActive && <span className="text-xs text-muted">Biến thể đã ẩn</span>}</td>
                  <td className="px-4 py-3 text-muted">{variantLabel(item)}</td>
                  <td className="px-4 py-3 text-right tabular-nums">{item.quantity}</td>
                  <td className="px-4 py-3 text-right tabular-nums">{item.reservedQuantity}</td>
                  <td className="px-4 py-3 text-right font-semibold tabular-nums">{item.availableQuantity}</td>
                  <td className="px-4 py-3 text-right tabular-nums">{item.reorderThreshold}</td>
                  <td className="px-4 py-3"><InventoryStatus item={item} /></td>
                  <td className="px-4 py-3 text-right"><button className="font-semibold text-primary underline underline-offset-2"
                    onClick={() => { setDialogError(''); setEditing(item) }}>Cập nhật</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {inventoryPage && inventoryPage.totalPages > 1 && (
        <nav className="mt-6 flex items-center justify-center gap-3" aria-label="Phân trang tồn kho">
          <button className={controlClass} disabled={inventoryPage.page === 0 || loading} onClick={() => changeFilters({ page: String(page - 1) })}>Trang trước</button>
          <span className="text-sm text-muted">Trang {inventoryPage.page + 1} / {inventoryPage.totalPages}</span>
          <button className={controlClass} disabled={inventoryPage.last || loading} onClick={() => changeFilters({ page: String(page + 1) })}>Trang sau</button>
        </nav>
      )}

      <InventoryEditDialog item={editing} busy={saving} serverError={dialogError}
        onClose={() => { if (!saving) setEditing(null) }} onSubmit={updateInventory} />
    </section>
  )
}
