import { useState } from 'react'
import { adminCatalogApi } from '../../api/catalog'
import type { Product } from '../../types/catalog'
import { button, catalogError, input, secondary } from './catalogForm'
import { colorPresets, normalizeAttribute, productColors } from './variantHelpers'
import { colorImage, variantPayload } from './variantImageHelpers'

export type ColorChoice = { name: string; hex: string | null; imageUrl: string }
export function ColorImageManager({ product, reload, onBusy, onAssign, pendingColors = [], onConfigure, onRemove, showFallbackColor = true }: {
  product: Product; reload: () => Promise<void>; onBusy: (busy: boolean) => void
  onAssign?: (color: string, url: string) => Promise<void>
  pendingColors?: ColorChoice[]; onConfigure?: (color: ColorChoice, previous?: string) => void; onRemove?: (name: string) => void
  showFallbackColor?: boolean
}) {
  const [busy, setBusy] = useState(false), [error, setError] = useState(''), [notice, setNotice] = useState('')
  const [editing, setEditing] = useState<string | null>(null), [name, setName] = useState(''), [url, setUrl] = useState(''), [hex, setHex] = useState<string | null>(null)
  const existing = productColors(product.variants).map(color => ({ ...color, imageUrl: colorImage(product.variants, color.name) ?? '' }))
  const colors = [...existing, ...pendingColors.filter(color => !existing.some(item => normalizeAttribute(item.name) === normalizeAttribute(color.name)))]
  const used = editing !== null && product.variants.some(variant => normalizeAttribute(variant.color) === normalizeAttribute(editing))
  const duplicate = colors.some(color => normalizeAttribute(color.name) === normalizeAttribute(name) && normalizeAttribute(color.name) !== normalizeAttribute(editing))
  const validHex = hex === null || /^#[0-9a-f]{6}$/i.test(hex)
  function open(color?: ColorChoice) { setEditing(color?.name ?? ''); setName(color?.name ?? ''); setUrl(color?.imageUrl ?? ''); setHex(color?.hex ?? null); setError(''); setNotice('') }
  async function save() {
    if (!name.trim() || duplicate || !validHex || busy) return
    const color = { name: used ? editing! : name.trim().replace(/\s+/g, ' '), hex, imageUrl: url }
    const variants = product.variants.filter(variant => normalizeAttribute(variant.color) === normalizeAttribute(color.name))
    let updated = 0
    setBusy(true); onBusy(true); setError(''); setNotice('')
    try {
      if (variants.length) {
        if (onAssign) await onAssign(color.name, url)
        else for (const variant of variants) {
          if ((variant.imageUrl ?? '') !== url) await adminCatalogApi.saveVariant(product.id, variantPayload(variant, url || null), variant.id)
          updated++
        }
        await reload()
      }
      onConfigure?.(color, editing || undefined); setEditing(null)
      setNotice(variants.length ? onAssign ? `Đã chọn ảnh màu ${color.name} cho mọi kích cỡ. Ảnh sẽ được áp dụng khi lưu sản phẩm.` : `Đã áp dụng ảnh màu ${color.name} cho ${variants.length} biến thể, gồm cả biến thể tạm ẩn.` : `Đã chuẩn bị màu ${color.name}. Hãy chọn màu và thêm kích cỡ bên dưới.`)
    } catch (cause) {
      setError(`Đã xử lý ${updated}/${variants.length} biến thể. ${catalogError(cause)} Chọn lại ảnh để tiếp tục phần còn lại.`)
      await reload().catch(() => {})
    } finally { setBusy(false); onBusy(false) }
  }
  return <section aria-label="Màu sắc và ảnh đại diện" className="space-y-4 rounded-lg border border-line bg-panel p-4">
    <div className="flex flex-wrap items-start justify-between gap-3"><div><h3 className="font-semibold">Màu sắc & ảnh đại diện</h3><p className="mt-1 text-sm text-muted">Chọn ảnh sản phẩm, đặt tên màu, sau đó thêm từng kích cỡ. Một màu dùng chung ảnh cho mọi size.</p></div>
      {onConfigure && <button type="button" disabled={busy} className={secondary} onClick={() => open()}>+ Thêm màu</button>}</div>
    {!colors.length && <p className="text-sm text-muted">Chưa có màu. Thêm màu bằng ảnh sản phẩm hoặc chọn “Không phân màu” khi thêm biến thể.</p>}
    <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">{colors.map(color => {
      const variants = product.variants.filter(variant => normalizeAttribute(variant.color) === normalizeAttribute(color.name))
      const mixed = new Set(variants.map(variant => variant.imageUrl || '')).size > 1
      return <div key={color.name} className="flex gap-3 rounded-lg border border-line bg-white p-3">
        {color.imageUrl ? <img src={color.imageUrl} alt={`Ảnh màu ${color.name}`} className="h-24 w-20 rounded object-cover" /> : <span aria-hidden="true" className="flex h-24 w-20 shrink-0 items-center justify-center rounded bg-panel text-xs text-muted">Chưa có ảnh</span>}
        <div className="min-w-0 space-y-2"><p className="flex items-center gap-2 font-semibold"><span aria-hidden="true" className="size-3 rounded-full border border-line" style={{ backgroundColor: color.hex ?? undefined }} />{color.name}</p>
          <p className="text-xs text-muted">{variants.length ? `${variants.length} biến thể` : 'Chưa thêm kích cỡ/biến thể — chưa lưu'}</p>
          {mixed && <p className="text-xs text-accent">Đang có nhiều ảnh khác nhau giữa các size.</p>}
          <button type="button" disabled={busy} className="text-sm font-semibold text-primary underline" onClick={() => open(color)}>Đổi ảnh / sửa màu {color.name}</button>
          {!variants.length && onRemove && <button type="button" disabled={busy} className="block text-xs text-accent underline" onClick={() => onRemove(color.name)}>Bỏ màu {color.name}</button>}
        </div>
      </div>
    })}</div>
    {editing !== null && <fieldset disabled={busy} className="space-y-4 rounded-lg border border-line bg-white p-4"><legend className="px-2 font-semibold">{editing ? `Thiết lập màu ${editing}` : 'Thêm màu mới'}</legend>
      <div><p className="mb-2 text-sm font-semibold">1. Chọn ảnh đại diện</p>
        {!product.images.length && <p className="mb-2 text-sm text-muted">Hãy thêm ảnh ở phần Hình ảnh phía trên. Bạn cũng có thể dùng tên màu trước.</p>}
        <div className="flex flex-wrap gap-3">{[{ id: 'none', imageUrl: '', primary: false }, ...product.images, ...(url && !product.images.some(image => image.imageUrl === url) ? [{ id: 'legacy', imageUrl: url, primary: false }] : [])].map((image, index) =>
          <button type="button" key={image.id} aria-label={image.imageUrl ? image.id === 'legacy' ? 'Giữ ảnh đang có ngoài thư viện' : `Chọn ảnh ${index}${image.primary ? ' (ảnh chính)' : ''}` : 'Không dùng ảnh đại diện'} aria-pressed={url === image.imageUrl} onClick={() => setUrl(image.imageUrl)} className={`w-24 overflow-hidden rounded-md border-2 p-1 text-xs ${url === image.imageUrl ? 'border-primary bg-primary-soft' : 'border-line'}`}>
            {image.imageUrl ? <img src={image.imageUrl} alt="" className="mb-1 h-24 w-full rounded object-cover" /> : <span className="flex h-24 items-center justify-center text-muted">Dùng tên màu</span>}{image.id === 'legacy' ? 'Ảnh đang có' : image.primary ? 'Ảnh chính' : image.imageUrl ? `Ảnh ${index}` : 'Không dùng ảnh'}
          </button>)}</div>
      </div>
      <label className="grid max-w-md gap-1 text-sm font-semibold">2. Tên màu<input className={input} value={name} maxLength={50} disabled={used} placeholder="Ví dụ: Đen, Trắng kem, Xanh rêu" onChange={event => setName(event.target.value)} /></label>
      {!used && <div className="flex flex-wrap gap-2" aria-label="Gợi ý tên màu">{colorPresets.map(color => <button type="button" key={color.name} className="rounded-full border border-line px-3 py-1 text-xs hover:bg-panel" onClick={() => { setName(color.name); setHex(color.hex) }}>{color.name}</button>)}</div>}
      {used && <p className="text-xs text-muted">Tên và mã màu đã gắn với SKU được giữ nguyên. Đổi ảnh sẽ áp dụng cho mọi size, kể cả biến thể tạm ẩn. Muốn bỏ màu, hãy xử lý các SKU đang dùng màu trước.</p>}
      {duplicate && <p role="alert" className="text-sm text-accent">Màu này đã có. Hãy chọn thẻ màu đã tạo thay vì thêm trùng.</p>}
      {showFallbackColor && <details><summary className="cursor-pointer text-sm font-semibold text-primary">Thiết lập màu dự phòng (không bắt buộc)</summary><p className="my-2 text-xs text-muted">Dùng cho chấm màu khi không có ảnh. Không cần nhập HEX để chọn ảnh sản phẩm.</p>
        <label className="flex items-center gap-3 text-sm">Chọn màu trực quan<input type="color" disabled={used} value={validHex && hex ? hex : '#3F5A3C'} onChange={event => setHex(event.target.value)} /></label>
        <label className="mt-2 grid max-w-xs gap-1 text-sm">Mã màu HEX<input className={input} disabled={used} maxLength={7} placeholder="#3F5A3C" value={hex ?? ''} onChange={event => setHex(event.target.value || null)} /></label>
        {!validHex && <p role="alert" className="text-sm text-accent">Mã màu cần có dạng # và 6 ký tự từ 0–9, A–F.</p>}
      </details>}
      <div className="flex flex-wrap gap-2"><button type="button" className={button} disabled={!name.trim() || duplicate || !validHex || busy} onClick={() => void save()}>{busy ? 'Đang áp dụng…' : 'Áp dụng màu'}</button><button type="button" className={secondary} onClick={() => setEditing(null)}>Hủy thiết lập màu</button></div>
    </fieldset>}
    <p className="text-xs text-muted">Màu chưa có biến thể chỉ được chuẩn bị trên trang hiện tại; hãy thêm ít nhất một size để lưu màu cùng sản phẩm.</p>
    {error && <p role="alert" className="text-sm text-accent">{error}</p>}{notice && <p role="status" className="text-sm text-primary">{notice}</p>}
  </section>
}
