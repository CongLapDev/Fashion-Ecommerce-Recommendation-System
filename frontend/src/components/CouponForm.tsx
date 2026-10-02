import { useEffect, useState, type FormEvent } from 'react'
import type { Category } from '../types/catalog'
import type { Coupon, CouponInput, CouponType } from '../types/promotion'

type Props = {
  coupon: Coupon | null
  categories: Category[]
  busy: boolean
  serverError: string
  onCancel: () => void
  onSubmit: (value: CouponInput) => Promise<void>
}

type FormState = {
  code: string
  type: CouponType
  value: string
  minOrderAmount: string
  maxDiscountAmount: string
  maxUses: string
  startsAt: string
  expiresAt: string
  active: boolean
  categoryIds: string[]
}

function localDateTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  const offset = date.getTimezoneOffset() * 60_000
  return new Date(date.getTime() - offset).toISOString().slice(0, 16)
}

function initialState(coupon: Coupon | null): FormState {
  const now = new Date()
  const tomorrow = new Date(now.getTime() + 24 * 60 * 60 * 1000)
  return {
    code: coupon?.code ?? '',
    type: coupon?.type ?? 'PERCENTAGE',
    value: String(coupon?.value ?? 10),
    minOrderAmount: String(coupon?.minOrderAmount ?? 0),
    maxDiscountAmount: coupon?.maxDiscountAmount == null ? '' : String(coupon.maxDiscountAmount),
    maxUses: coupon?.maxUses == null ? '' : String(coupon.maxUses),
    startsAt: localDateTime(coupon?.startsAt ?? now.toISOString()),
    expiresAt: localDateTime(coupon?.expiresAt ?? tomorrow.toISOString()),
    active: coupon?.active ?? true,
    categoryIds: coupon?.categoryIds ?? [],
  }
}

const inputClass = 'mt-1 w-full rounded-md border border-line bg-white px-3 py-2 text-sm'

export function CouponForm({ coupon, categories, busy, serverError, onCancel, onSubmit }: Props) {
  const [form, setForm] = useState<FormState>(() => initialState(coupon))
  const [error, setError] = useState('')

  useEffect(() => { setForm(initialState(coupon)); setError('') }, [coupon])

  function set<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm(current => ({ ...current, [key]: value }))
  }

  function toggleCategory(id: string) {
    set('categoryIds', form.categoryIds.includes(id)
      ? form.categoryIds.filter(categoryId => categoryId !== id)
      : [...form.categoryIds, id])
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError('')
    if (new Date(form.startsAt) >= new Date(form.expiresAt)) {
      setError('Thời điểm kết thúc phải sau thời điểm bắt đầu.')
      return
    }
    const value = Number(form.value)
    if (form.type === 'PERCENTAGE' && value > 100) {
      setError('Coupon phần trăm không được vượt quá 100%.')
      return
    }
    await onSubmit({
      code: form.code.trim().toUpperCase(),
      type: form.type,
      value,
      minOrderAmount: Number(form.minOrderAmount),
      maxDiscountAmount: form.maxDiscountAmount ? Number(form.maxDiscountAmount) : null,
      maxUses: form.maxUses ? Number(form.maxUses) : null,
      startsAt: new Date(form.startsAt).toISOString(),
      expiresAt: new Date(form.expiresAt).toISOString(),
      active: form.active,
      categoryIds: form.categoryIds,
      ...(coupon ? { expectedVersion: coupon.version } : {}),
    })
  }

  return (
    <form className="rounded-lg border border-line bg-panel p-5" onSubmit={submit}>
      <div className="mb-5 flex items-start justify-between gap-4">
        <div>
          <p className="text-xs font-bold uppercase tracking-[.18em] text-accent">Cấu hình</p>
          <h2 className="mt-1 font-display text-xl font-bold">{coupon ? `Sửa ${coupon.code}` : 'Tạo coupon'}</h2>
        </div>
        {coupon && <button className="text-sm font-semibold underline" type="button" onClick={onCancel}>Hủy sửa</button>}
      </div>

      <div className="grid gap-4 md:grid-cols-2">
        <label className="text-sm font-semibold">Mã coupon
          <input className={inputClass} required minLength={3} maxLength={50} pattern="[A-Za-z0-9_-]+"
            value={form.code} onChange={event => set('code', event.target.value)} placeholder="SAVE10" />
        </label>
        <label className="text-sm font-semibold">Loại giảm
          <select className={inputClass} value={form.type} onChange={event => set('type', event.target.value as CouponType)}>
            <option value="PERCENTAGE">Phần trăm</option>
            <option value="FIXED_AMOUNT">Số tiền cố định</option>
          </select>
        </label>
        <label className="text-sm font-semibold">Giá trị
          <input className={inputClass} required type="number" min="0.01" max={form.type === 'PERCENTAGE' ? 100 : undefined}
            step="0.01" value={form.value} onChange={event => set('value', event.target.value)} />
        </label>
        <label className="text-sm font-semibold">Đơn tối thiểu
          <input className={inputClass} required type="number" min="0" step="0.01"
            value={form.minOrderAmount} onChange={event => set('minOrderAmount', event.target.value)} />
        </label>
        <label className="text-sm font-semibold">Giảm tối đa <span className="font-normal text-muted">(để trống nếu không giới hạn)</span>
          <input className={inputClass} type="number" min="0.01" step="0.01"
            value={form.maxDiscountAmount} onChange={event => set('maxDiscountAmount', event.target.value)} />
        </label>
        <label className="text-sm font-semibold">Số lượt tối đa <span className="font-normal text-muted">(để trống nếu không giới hạn)</span>
          <input className={inputClass} type="number" min="1" step="1"
            value={form.maxUses} onChange={event => set('maxUses', event.target.value)} />
        </label>
        <label className="text-sm font-semibold">Bắt đầu
          <input className={inputClass} required type="datetime-local" value={form.startsAt}
            onChange={event => set('startsAt', event.target.value)} />
        </label>
        <label className="text-sm font-semibold">Kết thúc
          <input className={inputClass} required type="datetime-local" value={form.expiresAt}
            onChange={event => set('expiresAt', event.target.value)} />
        </label>
      </div>

      <fieldset className="mt-5 border-t border-line pt-4">
        <legend className="pr-3 text-sm font-semibold">Danh mục áp dụng</legend>
        <p className="mb-3 text-xs text-muted">Không chọn danh mục để áp dụng cho toàn bộ catalog.</p>
        <div className="grid max-h-40 gap-2 overflow-y-auto sm:grid-cols-2">
          {categories.map(category => (
            <label key={category.id} className="flex items-center gap-2 text-sm">
              <input type="checkbox" checked={form.categoryIds.includes(category.id)}
                onChange={() => toggleCategory(category.id)} />
              {category.name}{!category.active && <span className="text-xs text-muted">(đã ẩn)</span>}
            </label>
          ))}
        </div>
      </fieldset>

      <label className="mt-5 flex items-center gap-2 text-sm font-semibold">
        <input type="checkbox" checked={form.active} onChange={event => set('active', event.target.checked)} />
        Cho phép sử dụng coupon
      </label>

      {(error || serverError) && <p className="mt-4 border-l-4 border-accent bg-red-50 p-3 text-sm text-red-900" role="alert">{error || serverError}</p>}
      <button className="mt-5 w-full rounded-md bg-primary px-4 py-2.5 font-semibold text-white disabled:opacity-50"
        disabled={busy} type="submit">{busy ? 'Đang lưu…' : coupon ? 'Lưu thay đổi' : 'Tạo coupon'}</button>
    </form>
  )
}
