import { useEffect, useRef, useState, type FormEvent } from 'react'
import { getErrorMessage } from '../utils/errors.js'
import type { InventoryItem, InventoryUpdate } from '../types/inventory'

type Props = {
  item: InventoryItem | null
  busy: boolean
  serverError: string
  onClose: () => void
  onSubmit: (value: InventoryUpdate) => Promise<void>
}

const inputClass = 'mt-1 w-full rounded-md border border-line bg-white px-3 py-2'

export function InventoryEditDialog({ item, busy, serverError, onClose, onSubmit }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const [quantity, setQuantity] = useState('')
  const [reorderThreshold, setReorderThreshold] = useState('')
  const [validationError, setValidationError] = useState('')

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return
    if (item) {
      setQuantity(String(item.quantity))
      setReorderThreshold(String(item.reorderThreshold))
      setValidationError('')
      if (!dialog.open) dialog.showModal()
    } else if (dialog.open) {
      dialog.close()
    }
  }, [item])

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!item) return
    const nextQuantity = Number(quantity)
    const nextThreshold = Number(reorderThreshold)
    if (!Number.isInteger(nextQuantity) || !Number.isInteger(nextThreshold)
      || nextQuantity < 0 || nextThreshold < 0) {
      setValidationError(getErrorMessage({ code: 'INVENTORY_NON_NEGATIVE_INTEGER_REQUIRED' }))
      return
    }
    if (nextQuantity < item.reservedQuantity) {
      setValidationError(getErrorMessage({ code: 'QUANTITY_BELOW_RESERVED' }))
      return
    }
    setValidationError('')
    void onSubmit({
      quantity: nextQuantity,
      reorderThreshold: nextThreshold,
      expectedVersion: item.version,
    })
  }

  return (
    <dialog
      ref={dialogRef}
      className="w-[min(92vw,34rem)] rounded-lg border border-line bg-white p-0 shadow-2xl backdrop:bg-ink/55"
      onCancel={event => {
        if (busy) event.preventDefault()
        else onClose()
      }}
      onClose={() => { if (item && !busy) onClose() }}
      aria-labelledby="inventory-dialog-title"
    >
      {item && (
        <form onSubmit={submit} className="grid gap-5 p-6">
          <div>
            <p className="text-xs font-bold uppercase tracking-[.18em] text-accent">{item.sku}</p>
            <h2 id="inventory-dialog-title" className="mt-1 font-display text-2xl font-bold">Cập nhật tồn kho</h2>
            <p className="mt-1 text-sm text-muted">{item.productName}</p>
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="text-sm font-semibold">
              Tổng tồn
              <input className={inputClass} name="quantity" type="number" min="0" step="1" required
                value={quantity} onChange={event => setQuantity(event.target.value)} disabled={busy} />
            </label>
            <label className="text-sm font-semibold">
              Ngưỡng cảnh báo
              <input className={inputClass} name="reorderThreshold" type="number" min="0" step="1" required
                value={reorderThreshold} onChange={event => setReorderThreshold(event.target.value)} disabled={busy} />
            </label>
          </div>
          <div className="rounded-md bg-panel px-4 py-3 text-sm">
            <span className="text-muted">Đã giữ (chỉ đọc)</span>
            <strong className="float-right">{item.reservedQuantity}</strong>
          </div>
          {(validationError || serverError) && (
            <p role="alert" className="border-l-4 border-accent bg-red-50 p-3 text-sm text-red-900">
              {validationError || serverError}
            </p>
          )}
          <div className="flex justify-end gap-3">
            <button type="button" className="rounded-md border border-line px-4 py-2" onClick={onClose} disabled={busy}>Hủy</button>
            <button type="submit" className="rounded-md bg-primary px-4 py-2 font-semibold text-white disabled:opacity-50" disabled={busy}>
              {busy ? 'Đang lưu…' : 'Lưu thay đổi'}
            </button>
          </div>
        </form>
      )}
    </dialog>
  )
}
