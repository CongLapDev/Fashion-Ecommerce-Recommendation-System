import { useId, useState } from 'react'
import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { CustomersOverview, ReportWindow } from '../types/dashboard'
import { registrationSeries } from '../utils/dashboardGrowth'
import { ChartLegend, ChartTooltip } from './DashboardChartPrimitives'
import { chartColors, chartTick, shortDate } from '../utils/dashboardCharts'

export function DashboardUserGrowth({ users, window }: { users: CustomersOverview; window: ReportWindow }) {
  const [cumulative, setCumulative] = useState(false), gradient = useId().replace(/:/g, '')
  const data = registrationSeries(users.registrations, window.from, window.to)
  return <div className="my-6 rounded-lg bg-canvas p-3 sm:p-5">
    <div className="flex flex-wrap items-center justify-between gap-3"><div><h3 className="font-semibold">Tăng trưởng khách hàng</h3><p className="mt-1 text-xs text-muted">{cumulative ? 'Lũy kế đăng ký mới tính từ đầu kỳ báo cáo' : 'Số tài khoản đăng ký mới mỗi ngày trong kỳ báo cáo'}</p></div><div className="flex gap-1 rounded-md border border-line bg-white p-1" role="group" aria-label="Cách xem tăng trưởng"><button type="button" aria-pressed={!cumulative} className={`rounded px-3 py-2 text-xs font-semibold ${!cumulative ? 'bg-primary text-white' : 'text-muted'}`} onClick={() => setCumulative(false)}>Mỗi ngày</button><button type="button" aria-pressed={cumulative} className={`rounded px-3 py-2 text-xs font-semibold ${cumulative ? 'bg-primary text-white' : 'text-muted'}`} onClick={() => setCumulative(true)}>Lũy kế trong kỳ</button></div></div>
    <div className="mb-2 mt-4"><ChartLegend kind="line" color={chartColors.growth}>{cumulative ? 'Lũy kế tài khoản mới trong kỳ' : 'Tài khoản mới mỗi ngày'}</ChartLegend></div>
    <div className="h-60 min-w-0" role="img" aria-label="Biểu đồ tăng trưởng đăng ký tài khoản theo ngày, gồm ngày không có đăng ký"><ResponsiveContainer width="100%" height="100%" initialDimension={{ width: 600, height: 240 }} minWidth={0}>
      <AreaChart data={data} margin={{ top: 16, right: 12, bottom: 4, left: -22 }} accessibilityLayer>
        <defs><linearGradient id={gradient} x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor={chartColors.growth} stopOpacity={0.2} /><stop offset="100%" stopColor={chartColors.growth} stopOpacity={0.01} /></linearGradient></defs>
        <CartesianGrid stroke={chartColors.grid} strokeDasharray="4 4" vertical={false} /><XAxis dataKey="date" tickFormatter={shortDate} tick={chartTick} tickLine={false} axisLine={false} minTickGap={30} tickMargin={12} /><YAxis allowDecimals={false} domain={[0, Math.max(1, ...data.map(day => cumulative ? day.cumulative : day.count))]} tick={chartTick} tickLine={false} axisLine={false} />
        <Tooltip content={<ChartTooltip />} /><Area dataKey={cumulative ? 'cumulative' : 'count'} name={cumulative ? 'Lũy kế trong kỳ' : 'Đăng ký mới'} type="linear" stroke={chartColors.growth} strokeWidth={2.5} fill={`url(#${gradient})`} dot={data.length <= 31 ? { r: 2.5, fill: 'white', strokeWidth: 2 } : false} activeDot={{ r: 5, stroke: 'white', strokeWidth: 2 }} isAnimationActive={false} />
      </AreaChart>
    </ResponsiveContainer></div>
    <details className="mt-4 border-t border-line pt-3"><summary className="cursor-pointer text-xs font-semibold text-primary">Xem số đăng ký theo ngày</summary><div className="mt-3 max-h-60 overflow-auto"><table className="w-full text-left text-xs"><thead><tr><th className="p-2">Ngày</th><th className="p-2">Đăng ký mới</th><th className="p-2">Lũy kế trong kỳ</th></tr></thead><tbody>{data.map(day => <tr key={day.date} className="border-t border-line"><td className="p-2">{day.date}</td><td className="p-2">{day.count}</td><td className="p-2">{day.cumulative}</td></tr>)}</tbody></table></div></details>
  </div>
}
