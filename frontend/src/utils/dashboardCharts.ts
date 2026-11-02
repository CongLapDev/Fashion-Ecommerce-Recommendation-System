export const chartColors = { revenue: '#3f5a3c', orders: '#8a6d3f', returns: '#b54835', grid: '#eee9e0', muted: '#6f675b', growth: '#3f5a3c', payment: '#8a6d3f' }
export const chartTick = { fontSize: 11, fill: chartColors.muted }
export const shortDate = (date: string) => `${date.slice(8, 10)}/${date.slice(5, 7)}`
export const fullDate = (date: string) => `${shortDate(date)}/${date.slice(0, 4)}`
export function compactMoney(value: number) {
  const abs = Math.abs(value), format = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 })
  return abs >= 1e9 ? `${format.format(value / 1e9)} tỷ` : abs >= 1e6 ? `${format.format(value / 1e6)} tr` : abs >= 1e3 ? `${format.format(value / 1e3)}k` : format.format(value)
}
