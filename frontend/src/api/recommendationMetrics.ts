import { api } from './client'
import type { ReportWindow } from '../types/dashboard'
export type MetricsFilter = { range: string; from?: string; to?: string; placement?: string; poolSource?: string; minImpressions: number }
export type MetricPoint = { label: string; impressions: number; clickedImpressions: number; ctr: number | null }
export type MetricsOverview = { window: ReportWindow; timezone: string; metricVersion: string; counts: { impressions: number; clickedImpressions: number; ctr: number | null; visibleRenders: number; personalizedRenders: number; personalizedRate: number | null }; measurementStartedAt: string | null; placement: string | null; poolSource: string | null }
export type MetricsReport = {
  minImpressions: number
  overview: MetricsOverview
  series: { daily: MetricPoint[]; placements: MetricPoint[]; pools: MetricPoint[]; fallbacks: MetricPoint[]; origins: MetricPoint[] }
  products: { productId: string; name: string; slug: string | null; impressions: number; clickedImpressions: number; ctr: number | null }[]
  coverage: { asOf: string; eligibleCustomers: number; coveredCustomers: number; coverage: number | null; freshWithin24h: number; oldestComputedAt: string | null; newestComputedAt: string | null; schemaVersion: number }
}
export async function getRecommendationMetrics(filters: MetricsFilter): Promise<MetricsReport> {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(filters)) if (value !== undefined && value !== '') params.set(key, String(value))
  const base = '/v1/admin/recommendation-metrics'
  const overview = await api<MetricsOverview>(`${base}/overview?${params}`)
  params.set('range', 'custom'); params.set('from', overview.window.from); params.set('to', overview.window.to); params.set('asOf', overview.window.asOf)
  const [series, products, coverage] = await Promise.all([api<MetricsReport['series']>(`${base}/series?${params}`), api<MetricsReport['products']>(`${base}/products?${params}`), api<MetricsReport['coverage']>(`${base}/coverage`)])
  return { overview, series, products, coverage, minImpressions: filters.minImpressions }
}
