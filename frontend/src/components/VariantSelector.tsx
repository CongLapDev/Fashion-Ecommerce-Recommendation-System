import { useEffect, useMemo, useState } from 'react'
import type { Variant } from '../types/catalog'
import { sortProductSizes } from '../utils/productSizes'
import { colorImage } from './catalog/variantImageHelpers'

export function VariantSelector({ variants, onVariantChange, onColorImageChange }: {
  variants: Variant[]; onVariantChange: (variant: Variant | undefined) => void
  onColorImageChange: (url: string | undefined) => void
}) {
  const active = useMemo(() => variants.filter(variant => variant.active), [variants])
  const colors = [...new Set(active.map(variant => variant.color).filter((color): color is string => !!color))]
  const hasSizes = active.some(variant => variant.size)
  const [color, setColor] = useState<string | null>(() => colors.length === 1 ? colors[0] : null)
  const [size, setSize] = useState<string | null>(null)
  const [sku, setSku] = useState<string | null>(null)
  const sizes = sortProductSizes(active.filter(variant => !colors.length || variant.color === color).map(variant => variant.size).filter((value): value is string => !!value))
  useEffect(() => {
    const match = !colors.length && !hasSizes
      ? active.find(variant => variant.id === sku) ?? (active.length === 1 ? active[0] : undefined)
      : active.find(variant => (!colors.length || variant.color === color) && (!hasSizes || variant.size === size))
    onVariantChange(match)
  }, [active, color, size, sku, hasSizes, colors.length, onVariantChange])
  useEffect(() => { onColorImageChange(colorImage(active, color)) }, [active, color, onColorImageChange])

  function pickColor(next: string) {
    setColor(next)
    if (!active.some(variant => variant.color === next && variant.size === size)) setSize(null)
  }
  return <div className="space-y-6">
    {!!colors.length && <fieldset><legend className="mb-3 text-sm font-semibold">Màu sắc: <span className="font-normal text-muted">{color ?? 'Chưa chọn'}</span></legend>
      <div className="flex flex-wrap gap-2.5">{colors.map(value => <button type="button" key={value} aria-pressed={color === value} aria-label={value}
        onClick={() => pickColor(value)} className={`flex items-center gap-2 rounded-md border px-2 py-1.5 text-sm ${color === value ? 'border-primary bg-primary-soft text-primary' : 'border-line bg-white hover:border-primary/60'}`}>
        {colorImage(active, value) && <img className="h-10 w-8 object-cover" src={colorImage(active, value)} alt="" />}{value}
      </button>)}</div></fieldset>}
    {hasSizes && <fieldset><legend className="mb-3 text-sm font-semibold">Kích cỡ</legend>
      {!sizes.length && <p className="text-sm text-muted">Vui lòng chọn màu sắc trước.</p>}
      <div className="flex flex-wrap gap-2">{sizes.map(value => <button type="button" key={value} aria-pressed={size === value} onClick={() => setSize(value)}
        className={`min-w-14 rounded border px-3.5 py-2 text-sm font-medium ${size === value ? 'border-primary bg-primary text-white' : 'border-line bg-white hover:border-primary/60'}`}>{value}</button>)}</div>
    </fieldset>}
    {!colors.length && !hasSizes && <div className="flex flex-wrap gap-2">{active.map(variant => <button type="button" key={variant.id} aria-pressed={sku === variant.id}
      onClick={() => setSku(variant.id)} className="rounded border border-line px-4 py-2.5 text-sm">{variant.sku}</button>)}</div>}
    {!active.length && <p className="text-sm text-muted">Sản phẩm hiện không có biến thể đang bán.</p>}
  </div>
}
