import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { adminCatalogApi } from '../../api/catalog'
import type { Product, Variant } from '../../types/catalog'
import { sortProductSizes } from '../../utils/productSizes'
import { button, catalogError, catalogErrorField, input, secondary } from './catalogForm'
import { duplicateVariant, letterSizes, normalizeAttribute, numberSizes, productColors, suggestVariantSku } from './variantHelpers'
import { colorImage, type VariantInput } from './variantImageHelpers'
import { ColorImageManager, type ColorChoice } from './ColorImageManager'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
export function ProductVariantsEditor({ product, reload, onBusy, onStage, onStageToggle, onStageRemove, stagedIds, onStageSku, onStageColorImage, onPendingColorsChange, hideFallbackColor = false }: {
  product: Product; reload: () => Promise<void>; onBusy: (busy: boolean) => void
  onStage?: (value: VariantInput, automaticSku: boolean) => Promise<Variant>
  onStageToggle?: (variant: Variant) => Promise<unknown>
  onStageRemove?: (variant: Variant) => void
  stagedIds?: Set<string>; onStageSku?: (variant: Variant, sku: string) => void
  onStageColorImage?: (color: string, url: string) => Promise<void>
  onPendingColorsChange?: (colors: ColorChoice[]) => void
  hideFallbackColor?: boolean
}) {
  const [busy, setBusy] = useState(false), [error, setError] = useState(''), [fieldError, setFieldError] = useState(''), [notice, setNotice] = useState('')
  const [created, setCreated] = useState<Variant[]>([])
  const variants = [...product.variants, ...created.filter(item => !product.variants.some(variant => variant.id === item.id))]
  const [colorMode, setColorMode] = useState<'unset' | 'palette' | 'none'>('unset')
  const [color, setColor] = useState(''), [hex, setHex] = useState<string | null>(null)
  const [sizeGroup, setSizeGroup] = useState('letters'), [size, setSize] = useState(''), [noSize, setNoSize] = useState(false)
  const [manualSku, setManualSku] = useState<string | null>(null)
  const [imageUrl, setImageUrl] = useState('')
  const [pendingColors, setPendingColors] = useState<ColorChoice[]>([])
  const storedColors = productColors(variants).map(item => ({ ...item, imageUrl: colorImage(variants, item.name) ?? '' }))
  const colors = [...storedColors, ...pendingColors.filter(item => !storedColors.some(existing => normalizeAttribute(existing.name) === normalizeAttribute(item.name))).map(item => ({ ...item, imageUrl: product.images.some(image => image.imageUrl === item.imageUrl) ? item.imageUrl : '' }))]
  const pendingSignature = JSON.stringify(colors.filter(item => !storedColors.some(existing => normalizeAttribute(existing.name) === normalizeAttribute(item.name))))
  useEffect(() => { onPendingColorsChange?.(JSON.parse(pendingSignature) as ColorChoice[]) }, [pendingSignature, onPendingColorsChange])
  const sizes = sortProductSizes([...new Map(variants.filter(item => item.size?.trim()).map(item => [normalizeAttribute(item.size), item.size!])).values()])
  const sku = manualSku ?? suggestVariantSku(product.name, product.id, color, size)
  const attributesReady = colorMode !== 'unset' && (colorMode === 'none' || !!color.trim()) && (noSize || !!size.trim())
  const duplicate = attributesReady ? duplicateVariant(variants, color, size) : undefined
  function chooseColor(name: string, colorHex: string | null) {
    const existing = colors.find(item => normalizeAttribute(item.name) === normalizeAttribute(name))
    setColor(existing?.name ?? name); setHex(existing ? existing.hex : colorHex); setColorMode('palette'); setFieldError('')
    setImageUrl(existing?.imageUrl ?? '')
  }
  function chooseSize(value: string) { setSize(value); setNoSize(false); setFieldError('') }
  const existingColor = colorMode !== 'none' ? colors.find(item => normalizeAttribute(item.name) === normalizeAttribute(color)) : undefined
  const effectiveColor = existingColor?.name ?? color.trim()
  const effectiveHex = colorMode === 'none' ? null : existingColor ? existingColor.hex : hex
  const effectiveSize = sizes.find(item => normalizeAttribute(item) === normalizeAttribute(size)) ?? size.trim()
  const existingImage = existingColor?.imageUrl
  const effectiveImage = colorMode === 'none' ? imageUrl : existingColor ? existingImage ?? '' : imageUrl
  const validHex = effectiveHex === null || /^#[0-9a-f]{6}$/i.test(effectiveHex)
  const chip = (selected: boolean) => `rounded-md border px-3 py-2 text-sm font-semibold disabled:opacity-50 ${selected ? 'border-primary bg-primary-soft text-primary' : 'border-line bg-white text-ink hover:bg-panel'}`
  async function run(action: () => Promise<unknown>, message: string) {
    setBusy(true); onBusy(true); setError(''); setFieldError(''); setNotice('')
    try { await action(); await reload(); setNotice(message) }
    catch (cause) { if (catalogErrorField(cause) === 'sku') setFieldError(catalogError(cause)); else setError(catalogError(cause)) }
    finally { setBusy(false); onBusy(false) }
  }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!attributesReady || duplicate || !validHex || !sku.trim() || busy) return
    const fields = new FormData(event.currentTarget)
    void run(async () => {
      const payload = { sku: sku.trim(), size: noSize ? null : effectiveSize, color: colorMode === 'none' ? null : effectiveColor,
        colorHex: effectiveHex, price: Number(fields.get('price')),
        originalPrice: fields.get('originalPrice') ? Number(fields.get('originalPrice')) : null, active: fields.get('active') === 'on', imageUrl: effectiveImage || null }
      const saved = onStage ? await onStage(payload, manualSku === null) : await adminCatalogApi.saveVariant(product.id, payload)
      if (!onStage) setCreated(items => [...items, saved])
      setSize(''); setNoSize(false); setManualSku(null)
      if (sizeGroup === 'none') setSizeGroup('letters')
      setNotice('Đã thêm biến thể. Màu và giá được giữ lại, hãy chọn kích cỡ tiếp theo.')
    }, onStage ? 'Đã thêm biến thể vào danh sách, chưa lưu lên hệ thống.' : 'Đã thêm biến thể.')
  }
  return <section id="variants" className="scroll-mt-28 space-y-4 rounded-lg border border-line bg-white p-5 sm:p-6">
    <h2 className="text-xl font-bold">Biến thể (SKU)</h2>
    <p className="rounded-md bg-primary-soft p-3 text-sm text-primary">Tồn kho mặc định là 0 — Cập nhật số lượng tại <Link to="/admin/inventory" className="font-bold underline">Kho hàng</Link>.</p>
    <ColorImageManager product={{ ...product, variants }} reload={reload} onBusy={value => { setBusy(value); onBusy(value) }} onAssign={onStageColorImage} showFallbackColor={!hideFallbackColor}
      pendingColors={colors.filter(item => !storedColors.some(existing => normalizeAttribute(existing.name) === normalizeAttribute(item.name)))}
      onConfigure={(item, previous) => {
        setPendingColors(current => [...current.filter(color => normalizeAttribute(color.name) !== normalizeAttribute(previous ?? item.name)), item])
        setColor(item.name); setHex(item.hex); setImageUrl(item.imageUrl); setColorMode('palette'); setFieldError('')
      }}
      onRemove={name => {
        setPendingColors(current => current.filter(item => normalizeAttribute(item.name) !== normalizeAttribute(name)))
        if (normalizeAttribute(color) === normalizeAttribute(name)) { setColor(''); setHex(null); setImageUrl(''); setColorMode('unset') }
      }} />
    <div className="overflow-x-auto"><table className="w-full min-w-[560px] text-left text-sm"><thead className="bg-panel text-muted"><tr>
      {['SKU', 'Màu', 'Size', 'Giá bán', 'Giá gốc', 'Trạng thái', 'Thao tác'].map(label => <th className="p-2" key={label}>{label}</th>)}</tr></thead>
      <tbody className="divide-y divide-line">{variants.map(variant => <tr key={variant.id}>
        <td className="p-2 font-semibold">{onStageSku && !stagedIds?.has(variant.id) ? <input aria-label={`SKU biến thể ${variant.color || 'không màu'} ${variant.size || 'không size'}`} className={input} value={variant.sku} maxLength={100} onChange={event => onStageSku(variant, event.target.value)} /> : variant.sku}</td><td className="p-2">{variant.imageUrl && <img src={variant.imageUrl} alt="" className="mb-1 h-12 w-10 rounded object-cover" />}{variant.color || '—'}</td><td className="p-2">{variant.size || '—'}</td>
        <td className="whitespace-nowrap p-2">{money.format(variant.price)}</td><td className="whitespace-nowrap p-2">{variant.originalPrice == null ? '—' : money.format(variant.originalPrice)}</td>
        <td className="p-2">{variant.active ? 'Kích hoạt' : 'Tạm ẩn'}</td><td className="p-2"><button type="button" disabled={busy} className="whitespace-nowrap text-primary underline" onClick={() => {
          void run(() => onStageToggle ? onStageToggle(variant) : variant.active ? adminCatalogApi.deleteVariant(product.id, variant.id) : adminCatalogApi.activateVariant(product.id, variant.id), 'Đã cập nhật trạng thái biến thể.')
        }}>{variant.active ? 'Ẩn' : 'Kích hoạt lại'}</button>{onStageRemove && !stagedIds?.has(variant.id) && <button type="button" className="ml-3 text-accent underline" onClick={() => onStageRemove(variant)}>Bỏ</button>}{stagedIds?.has(variant.id) && <span className="ml-2 text-xs text-muted">Đã lưu</span>}</td>
      </tr>)}</tbody></table></div>
    {!variants.length && <p className="text-sm text-muted">Chưa có biến thể.</p>}
    <form onSubmit={submit} className="grid gap-4 border-t border-line pt-4 sm:grid-cols-2">
      <h3 className="font-semibold sm:col-span-2">Thêm biến thể mới</h3>
      <fieldset disabled={busy} className="min-w-0 space-y-3 sm:col-span-2"><legend className="mb-2 text-sm font-semibold">Chọn màu đã thiết lập</legend>
        <div className="flex flex-wrap gap-2">{colors.map(item => <button type="button" key={item.name} aria-pressed={colorMode === 'palette' && normalizeAttribute(color) === normalizeAttribute(item.name)} className={chip(colorMode === 'palette' && normalizeAttribute(color) === normalizeAttribute(item.name))} onClick={() => chooseColor(item.name, item.hex)}>
          {item.imageUrl ? <img src={item.imageUrl} alt="" className="mr-2 inline-block h-14 w-11 rounded object-cover align-middle" /> : <span aria-hidden="true" className="mr-2 inline-block size-4 rounded-full border border-line align-middle" style={{ backgroundColor: item.hex ?? undefined }} />}{item.name}</button>)}
          <button type="button" className={chip(colorMode === 'none')} aria-pressed={colorMode === 'none'} onClick={() => { setColorMode('none'); setColor(''); setHex(null); setImageUrl('') }}>Không phân màu</button>
        </div>
        <p className="text-xs text-muted">Chọn thẻ màu để dùng lại ảnh và tên cho size tiếp theo. Thêm hoặc đổi ảnh tại “Màu sắc & ảnh đại diện” phía trên.</p>
      </fieldset>
      <fieldset disabled={busy} className="min-w-0 space-y-3 sm:col-span-2"><legend className="mb-2 text-sm font-semibold">Kích cỡ</legend>
        {!!sizes.length && <div><p className="mb-2 text-xs text-muted">Kích cỡ đã có trong sản phẩm</p><div className="flex flex-wrap gap-2">{sizes.map(item => <button type="button" key={item} className={chip(!noSize && size === item)} aria-pressed={!noSize && size === item} onClick={() => chooseSize(item)}>{item}</button>)}</div></div>}
        <label className="grid max-w-xs gap-1 text-sm">Nhóm kích cỡ<select className={input} value={sizeGroup} onChange={e => { setSizeGroup(e.target.value); setSize(''); setNoSize(e.target.value === 'none') }}>
          <option value="letters">Size chữ</option><option value="numbers">Size số</option><option value="one">Một cỡ</option><option value="custom">Tùy chỉnh</option><option value="none">Không phân kích cỡ</option>
        </select></label>
        {['letters', 'numbers', 'one'].includes(sizeGroup) && <div className="flex flex-wrap gap-2">{(sizeGroup === 'letters' ? letterSizes : sizeGroup === 'numbers' ? numberSizes : ['Freesize']).map(item =>
          <button type="button" key={item} className={chip(!noSize && normalizeAttribute(size) === normalizeAttribute(item))} aria-pressed={!noSize && normalizeAttribute(size) === normalizeAttribute(item)} onClick={() => chooseSize(sizes.find(existing => normalizeAttribute(existing) === normalizeAttribute(item)) ?? item)}>{item}</button>)}</div>}
        {sizeGroup === 'custom' && <label className="grid max-w-xs gap-1 text-sm">Kích cỡ tùy chỉnh<input className={input} maxLength={20} value={size} placeholder="Ví dụ: 29/30, 90, 4XL" onChange={e => chooseSize(e.target.value)} /></label>}
        <p className="text-xs text-muted">{noSize ? 'Không phân kích cỡ' : size ? `Đang chọn: ${size}` : 'Chọn một kích cỡ để thêm biến thể.'}</p>
      </fieldset>
      <div className="space-y-2 sm:col-span-2"><label className="grid gap-1 text-sm">Mã SKU *<input className={input} name="sku" required maxLength={100} disabled={busy} value={sku} onChange={e => { setManualSku(e.target.value); setFieldError('') }} />{fieldError && <span role="alert" className="text-accent">{fieldError}</span>}</label>
        <div className="flex flex-wrap items-center justify-between gap-2"><p className="text-xs text-muted">{manualSku === null ? 'Mã được gợi ý tự động, bạn có thể chỉnh sửa' : 'Đang dùng mã tự chỉnh sửa; thay đổi màu/size sẽ không ghi đè.'}</p>
          <button type="button" disabled={busy} className={`${secondary} text-xs`} onClick={() => { setManualSku(null); setFieldError('') }}>Tạo lại mã gợi ý</button></div></div>
      {duplicate && <p role="alert" className="text-sm text-accent sm:col-span-2">Biến thể Màu {effectiveColor || 'Không phân màu'} - Kích cỡ {size || 'Không phân kích cỡ'} {duplicate.active ? 'đã tồn tại trong sản phẩm.' : 'đã có và đang tạm ẩn. Hãy kích hoạt lại ở bảng phía trên.'}</p>}
      <label className="grid gap-1 text-sm">Giá bán *<input className={input} name="price" type="number" min="0" step="0.01" required disabled={busy} /></label>
      <label className="grid gap-1 text-sm">Giá gốc<input className={input} name="originalPrice" type="number" min="0" step="0.01" disabled={busy} /></label>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" name="active" defaultChecked disabled={busy} />Đang kích hoạt</label>
      <button className={button} disabled={busy || !attributesReady || !!duplicate || !validHex || !sku.trim()}>{busy ? 'Đang xử lý…' : 'Thêm biến thể'}</button>
    </form>
    {error && <p role="alert" className="text-sm text-accent">{error}</p>}{notice && <p role="status" className="text-sm text-primary">{notice}</p>}
  </section>
}
