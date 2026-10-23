import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { adminCatalogApi } from '../../api/catalog'
import type { Product } from '../../types/catalog'
import { button, catalogError, catalogErrorField, input } from './catalogForm'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
export function ProductVariantsEditor({ product, reload, onBusy }: { product: Product; reload: () => Promise<void>; onBusy: (busy: boolean) => void }) {
  const [busy, setBusy] = useState(false), [error, setError] = useState(''), [fieldError, setFieldError] = useState(''), [notice, setNotice] = useState('')
  async function run(action: () => Promise<unknown>, message: string) {
    setBusy(true); onBusy(true); setError(''); setFieldError(''); setNotice('')
    try { await action(); await reload(); setNotice(message) }
    catch (cause) { if (catalogErrorField(cause) === 'sku') setFieldError(catalogError(cause)); else setError(catalogError(cause)) }
    finally { setBusy(false); onBusy(false) }
  }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget, fields = new FormData(form)
    void run(async () => {
      await adminCatalogApi.saveVariant(product.id, { sku: fields.get('sku'), size: fields.get('size') || null, color: fields.get('color') || null,
        colorHex: fields.get('colorHex') || null, price: Number(fields.get('price')),
        originalPrice: fields.get('originalPrice') ? Number(fields.get('originalPrice')) : null, active: fields.get('active') === 'on' })
      form.reset()
    }, 'Đã thêm biến thể.')
  }
  return <section id="variants" className="scroll-mt-28 space-y-4 rounded-lg border border-line bg-white p-5 sm:p-6">
    <h2 className="text-xl font-bold">Biến thể (SKU)</h2>
    <p className="rounded-md bg-primary-soft p-3 text-sm text-primary">Tồn kho mặc định là 0 — Cập nhật số lượng tại <Link to="/admin/inventory" className="font-bold underline">Kho hàng</Link>.</p>
    <div className="overflow-x-auto"><table className="w-full min-w-[560px] text-left text-sm"><thead className="bg-panel text-muted"><tr>
      {['SKU', 'Màu', 'Size', 'Giá bán', 'Giá gốc', 'Trạng thái', 'Thao tác'].map(label => <th className="p-2" key={label}>{label}</th>)}</tr></thead>
      <tbody className="divide-y divide-line">{product.variants.map(variant => <tr key={variant.id}>
        <td className="p-2 font-semibold">{variant.sku}</td><td className="p-2">{variant.color || '—'}</td><td className="p-2">{variant.size || '—'}</td>
        <td className="whitespace-nowrap p-2">{money.format(variant.price)}</td><td className="whitespace-nowrap p-2">{variant.originalPrice == null ? '—' : money.format(variant.originalPrice)}</td>
        <td className="p-2">{variant.active ? 'Kích hoạt' : 'Tạm ẩn'}</td><td className="p-2"><button type="button" disabled={busy} className="whitespace-nowrap text-primary underline" onClick={() => {
          void run(() => variant.active ? adminCatalogApi.deleteVariant(product.id, variant.id) : adminCatalogApi.activateVariant(product.id, variant.id), 'Đã cập nhật trạng thái biến thể.')
        }}>{variant.active ? 'Ẩn' : 'Kích hoạt lại'}</button></td>
      </tr>)}</tbody></table></div>
    {!product.variants.length && <p className="text-sm text-muted">Chưa có biến thể.</p>}
    <form onSubmit={submit} className="grid gap-3 border-t border-line pt-4 sm:grid-cols-2">
      <h3 className="font-semibold sm:col-span-2">Thêm biến thể mới</h3>
      <label className="grid gap-1 text-sm">Mã SKU *<input className={input} name="sku" required maxLength={100} disabled={busy} />{fieldError && <span role="alert" className="text-accent">{fieldError}</span>}</label>
      <label className="grid gap-1 text-sm">Giá bán *<input className={input} name="price" type="number" min="0" step="0.01" required disabled={busy} /></label>
      <label className="grid gap-1 text-sm">Kích cỡ<input className={input} name="size" maxLength={20} disabled={busy} /></label>
      <label className="grid gap-1 text-sm">Màu sắc<input className={input} name="color" maxLength={50} disabled={busy} /></label>
      <label className="grid gap-1 text-sm">Mã màu<input className={input} name="colorHex" placeholder="#3F5A3C" pattern="#[0-9A-Fa-f]{6}" title="Mã màu gồm dấu # và 6 ký tự thập lục phân" disabled={busy} /></label>
      <label className="grid gap-1 text-sm">Giá gốc<input className={input} name="originalPrice" type="number" min="0" step="0.01" disabled={busy} /></label>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" name="active" defaultChecked disabled={busy} />Đang kích hoạt</label>
      <button className={button} disabled={busy}>{busy ? 'Đang xử lý…' : 'Thêm biến thể'}</button>
    </form>
    {error && <p role="alert" className="text-sm text-accent">{error}</p>}{notice && <p role="status" className="text-sm text-primary">{notice}</p>}
  </section>
}
