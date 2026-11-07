export function QuantitySelector({ value, onChange, disabled = false, max = 10 }: {
  value: number; onChange: (value: number) => void; disabled?: boolean; max?: number
}) {
  return <div className="quantity-control" aria-label="Số lượng">
    <button type="button" aria-label="Giảm số lượng" disabled={disabled || value <= 1} onClick={() => onChange(value - 1)}>−</button>
    <output aria-label="Số lượng đã chọn" className="quantity-value">{value}</output>
    <button type="button" aria-label="Tăng số lượng" disabled={disabled || value >= max} onClick={() => onChange(value + 1)}>+</button>
  </div>
}
