import type { ReactNode } from 'react'
import { dashboardMoney } from '../utils/dashboardLabels'
import { fullDate } from '../utils/dashboardCharts'

export function ChartLegend({ kind, color, children }: { kind: 'bar' | 'line'; color: string; children: ReactNode }) {
  return <span className="inline-flex items-center gap-2 text-xs font-medium text-muted"><span aria-hidden="true" className="relative inline-flex h-4 w-7 items-center justify-center">{kind === 'bar' ? <span className="h-3 w-3 rounded-sm" style={{ background: color }} /> : <><span className="h-0.5 w-7" style={{ background: color }} /><span className="absolute h-2 w-2 rounded-full border-2 border-white" style={{ background: color, boxShadow: `0 0 0 1px ${color}` }} /></>}</span>{children}</span>
}
type Entry = { name?: string; value?: number | string; dataKey?: string | number; color?: string }
export function ChartTooltip({ active, payload, label }: { active?: boolean; payload?: readonly Entry[]; label?: ReactNode }) {
  if (!active || !payload?.length) return null
  return <div className="min-w-48 rounded-lg border border-line bg-white p-3 text-xs shadow-lg"><p className="mb-2 border-b border-line pb-2 font-semibold text-ink">{typeof label === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(label) ? fullDate(label) : label}</p>{payload.map(entry => <div className="mt-2 flex items-center justify-between gap-5" key={String(entry.dataKey ?? entry.name)}><span className="flex items-center gap-2 text-muted"><span className="h-2 w-2 rounded-full" style={{ background: entry.color }} />{entry.name}</span><strong className="tabular-nums text-ink">{entry.dataKey === 'adjustedRevenue' ? dashboardMoney.format(Number(entry.value)) : `${new Intl.NumberFormat('vi-VN').format(Number(entry.value))} ${entry.dataKey === 'deliveredOrders' ? 'đơn' : 'tài khoản'}`}</strong></div>)}</div>
}
