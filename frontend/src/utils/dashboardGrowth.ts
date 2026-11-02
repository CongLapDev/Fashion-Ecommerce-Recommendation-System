import type { CustomersOverview } from '../types/dashboard'

export function registrationSeries(registrations: CustomersOverview['registrations'], from: string, to: string) {
  const counts = new Map(registrations.map(day => [day.date, day.count]))
  const points: { date: string; count: number; cumulative: number }[] = []
  const end = Date.parse(`${to}T00:00:00Z`)
  let cumulative = 0
  for (let date = Date.parse(`${from}T00:00:00Z`); date <= end && points.length < 366; date += 86400000) {
    const day = new Date(date).toISOString().slice(0, 10), count = counts.get(day) ?? 0
    cumulative += count
    points.push({ date: day, count, cumulative })
  }
  return points
}
